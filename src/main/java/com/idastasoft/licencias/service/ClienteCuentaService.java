package com.idastasoft.licencias.service;

import com.idastasoft.licencias.model.ClienteCodigo;
import com.idastasoft.licencias.model.ClienteUsuario;
import com.idastasoft.licencias.repository.ClienteUsuarioRepo;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/**
 * Operaciones sensibles de la cuenta cliente del Hub (REQ-HUB-RECUP-03,
 * REQ-HUB-BAJA-02/03). Ambas exigen un codigo de correo y revocan las sesiones.
 */
@Service
public class ClienteCuentaService {

    private final ClienteCodigoService codigos;
    private final ClienteUsuarioRepo clienteRepo;
    private final ClienteSesionService sesiones;
    private final PasswordEncoder encoder;

    public ClienteCuentaService(ClienteCodigoService codigos, ClienteUsuarioRepo clienteRepo,
                                ClienteSesionService sesiones, PasswordEncoder encoder) {
        this.codigos = codigos;
        this.clienteRepo = clienteRepo;
        this.sesiones = sesiones;
        this.encoder = encoder;
    }

    /** Cambia la clave y desloguea al cliente en todas sus pestañas. */
    @Transactional
    public void cambiarClave(String correo, String codigo, String claveNueva) {
        ClienteCodigoService.ResultadoValidacion v =
                codigos.validar(correo, ClienteCodigo.TIPO_RECUPERACION, codigo);
        if (!v.ok()) throw new IllegalStateException(v.mensaje());

        String destino = ClienteCodigoService.normalizar(correo);
        ClienteUsuario usuario = clienteRepo.findByCorreo(destino)
                .orElseThrow(() -> new IllegalStateException("No hay una cuenta para ese correo."));
        usuario.setClave(encoder.encode(claveNueva));
        clienteRepo.save(usuario);
        sesiones.revocarTodas(destino);
        codigos.invalidateAll(destino);
    }

    /**
     * Baja de cuenta por autoservicio: anonimiza PII y destruye la credencial.
     * Licencia, cupo y maquinas NO se tocan (REQ-HUB-BAJA-03).
     *
     * @param codigoRecuperacion opcional: segundo factor cuando olvido su clave
     */
    @Transactional
    public void bajaCuenta(String correo, String codigoBaja, String codigoRecuperacion) {
        ClienteCodigoService.ResultadoValidacion v =
                codigos.validar(correo, ClienteCodigo.TIPO_BAJA, codigoBaja);
        if (!v.ok()) throw new IllegalStateException(v.mensaje());
        if (codigoRecuperacion != null && !codigoRecuperacion.isBlank()) {
            ClienteCodigoService.ResultadoValidacion r =
                    codigos.validar(correo, ClienteCodigo.TIPO_RECUPERACION, codigoRecuperacion);
            if (!r.ok()) throw new IllegalStateException(r.mensaje());
        }

        String destino = ClienteCodigoService.normalizar(correo);
        ClienteUsuario usuario = clienteRepo.findByCorreo(destino)
                .orElseThrow(() -> new IllegalStateException("No hay una cuenta para ese correo."));
        String anonimo = "eliminado-" + UUID.randomUUID() + "@invalid.local";
        usuario.setNombre("Cliente eliminado");
        usuario.setCorreo(anonimo);
        // La columna es NOT NULL: se sustituye por un hash de un valor aleatorio
        // que nadie conoce, de modo que la credencial queda inutilizable.
        usuario.setClave(encoder.encode(UUID.randomUUID().toString()));
        clienteRepo.save(usuario);
        sesiones.revocarTodas(destino);
        sesiones.revocarTodas(anonimo);
        codigos.invalidateAll(destino);
    }
}
