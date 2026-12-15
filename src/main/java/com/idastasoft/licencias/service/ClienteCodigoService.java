package com.idastasoft.licencias.service;

import com.idastasoft.licencias.model.ClienteCodigo;
import com.idastasoft.licencias.repository.ClienteCodigoRepo;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;

/**
 * Codigos de un solo uso del cliente del Hub (REQ-HUB-RECUP-02, REQ-HUB-BAJA-01).
 *
 * <p>El codigo se genera con SecureRandom, se envia por correo y solo entonces
 * se guarda hasheado. Un nuevo codigo invalida los anteriores del mismo correo
 * y proposito. Caduca en 10 minutos, admite 5 intentos y se quema al acertar.</p>
 */
@Service
public class ClienteCodigoService {

    public static final int LONGITUD_CODIGO = 6;
    public static final int MAX_INTENTOS = 5;
    public static final int TTL_MINUTOS = 10;
    public static final int MAX_SOLICITUDES = 3;
    public static final int VENTANA_MINUTOS = 15;

    private static final SecureRandom ALEATORIO = new SecureRandom();

    private final ClienteCodigoRepo repo;
    private final PasswordEncoder encoder;
    private final CorreoService correoService;

    public ClienteCodigoService(ClienteCodigoRepo repo, PasswordEncoder encoder, CorreoService correoService) {
        this.repo = repo;
        this.encoder = encoder;
        this.correoService = correoService;
    }

    public record ResultadoEnvio(boolean ok, boolean limitado, String mensaje) {
        static ResultadoEnvio enviado() {
            return new ResultadoEnvio(true, false, "Codigo enviado.");
        }
        static ResultadoEnvio sinServicio() {
            return new ResultadoEnvio(false, false, "No se pudo enviar el codigo. Intente nuevamente.");
        }
        static ResultadoEnvio conLimite() {
            return new ResultadoEnvio(false, true, "Demasiados codigos. Intente nuevamente en 15 minutos.");
        }
    }

    public record ResultadoValidacion(boolean ok, String mensaje) {
        static ResultadoValidacion correcto() {
            return new ResultadoValidacion(true, "Codigo valido.");
        }
        static ResultadoValidacion fallo(String mensaje) {
            return new ResultadoValidacion(false, mensaje);
        }
    }

    public static String normalizar(String correo) {
        return correo == null ? "" : correo.trim().toLowerCase(Locale.ROOT);
    }

    /** Genera, envia y SOLO si el envio funciona guarda el hash y quema los anteriores. */
    @Transactional
    public ResultadoEnvio enviar(String correo, String tipo) {
        String destino = normalizar(correo);
        if (destino.isBlank()) return ResultadoEnvio.sinServicio();

        LocalDateTime desde = LocalDateTime.now().minusMinutes(VENTANA_MINUTOS);
        long recientes = repo.countByCorreoAndTipoAndFechaCreacionAfter(destino, tipo, desde);
        if (recientes >= MAX_SOLICITUDES) return ResultadoEnvio.conLimite();

        String codigo = generarCodigo();
        if (!correoService.enviarCodigo(destino, codigo, tipo)) {
            // Ningun efecto secundario: no se guarda codigo ni se invalidan los previos.
            return ResultadoEnvio.sinServicio();
        }

        List<ClienteCodigo> anteriores = repo.findByCorreoAndTipoOrderByFechaCreacionDesc(destino, tipo);
        anteriores.forEach(c -> c.setUsado(true));
        if (!anteriores.isEmpty()) repo.saveAll(anteriores);

        ClienteCodigo nuevo = new ClienteCodigo();
        nuevo.setCorreo(destino);
        nuevo.setTipo(tipo);
        nuevo.setHash(encoder.encode(codigo));
        nuevo.setExpira(LocalDateTime.now().plusMinutes(TTL_MINUTOS));
        nuevo.setIntentos(0);
        nuevo.setUsado(false);
        nuevo.setFechaCreacion(LocalDateTime.now());
        repo.save(nuevo);
        return ResultadoEnvio.enviado();
    }

    /**
     * Valida y quema el codigo mas reciente no usado. Sincronizado porque el Hub
     * corre en una sola JVM y asi un reintento concurrente no gana dos intentos.
     */
    public synchronized ResultadoValidacion validar(String correo, String tipo, String codigo) {
        if (codigo == null || codigo.isBlank()) {
            return ResultadoValidacion.fallo("Codigo requerido.");
        }
        List<ClienteCodigo> items = repo.findByCorreoAndTipoOrderByFechaCreacionDesc(normalizar(correo), tipo);
        if (items.isEmpty()) {
            return ResultadoValidacion.fallo("Solicite un codigo primero.");
        }
        ClienteCodigo actual = items.get(0);
        if (actual.isUsado()) {
            return ResultadoValidacion.fallo("El codigo ya fue usado. Solicite uno nuevo.");
        }
        if (actual.getExpira() == null || actual.getExpira().isBefore(LocalDateTime.now())) {
            actual.setUsado(true);
            repo.save(actual);
            return ResultadoValidacion.fallo("Codigo vencido. Solicite uno nuevo.");
        }
        if (actual.getIntentos() >= MAX_INTENTOS) {
            actual.setUsado(true);
            repo.save(actual);
            return ResultadoValidacion.fallo("Demasiados intentos. Solicite un codigo nuevo.");
        }
        if (!encoder.matches(codigo, actual.getHash())) {
            actual.setIntentos(actual.getIntentos() + 1);
            repo.save(actual);
            return ResultadoValidacion.fallo("Codigo invalido.");
        }
        actual.setUsado(true);
        repo.save(actual);
        return ResultadoValidacion.correcto();
    }

    /** Quema cualquier codigo vivo del correo al completar un cambio o una baja. */
    @Transactional
    public void invalidateAll(String correo) {
        List<ClienteCodigo> vivos = repo.findByCorreo(normalizar(correo));
        vivos.forEach(c -> c.setUsado(true));
        if (!vivos.isEmpty()) repo.saveAll(vivos);
    }

    private static String generarCodigo() {
        return String.format(Locale.ROOT, "%0" + LONGITUD_CODIGO + "d", ALEATORIO.nextInt(1_000_000));
    }
}
