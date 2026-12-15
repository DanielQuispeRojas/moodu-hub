package com.idastasoft.licencias.service;

import com.idastasoft.licencias.model.ClienteCodigo;
import com.idastasoft.licencias.model.ClienteUsuario;
import com.idastasoft.licencias.repository.ClienteUsuarioRepo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** REQ-HUB-RECUP-03 / REQ-HUB-BAJA-02..04: cambio de clave y baja anonimizada. */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ClienteCuentaServiceTest {

    @Mock private ClienteCodigoService codigos;
    @Mock private ClienteUsuarioRepo clienteRepo;
    @Mock private ClienteSesionService sesiones;

    private final PasswordEncoder encoder = new BCryptPasswordEncoder();
    private ClienteCuentaService service;

    @BeforeEach
    void setUp() {
        service = new ClienteCuentaService(codigos, clienteRepo, sesiones, encoder);
    }

    private ClienteUsuario usuario() {
        ClienteUsuario u = new ClienteUsuario();
        u.setNombre("Juan Perez");
        u.setCorreo("cliente@ejemplo.com");
        u.setClave(encoder.encode("clave-antigua"));
        return u;
    }

    @Test
    void cambiarClaveCambiaElHashYRevocaTodasLasSesiones() {
        ClienteUsuario u = usuario();
        when(codigos.validar(anyString(), eq(ClienteCodigo.TIPO_RECUPERACION), anyString()))
                .thenReturn(ClienteCodigoService.ResultadoValidacion.correcto());
        when(clienteRepo.findByCorreo("cliente@ejemplo.com")).thenReturn(Optional.of(u));

        service.cambiarClave("cliente@ejemplo.com", "123456", "clave-nueva-segura");

        assertTrue(encoder.matches("clave-nueva-segura", u.getClave()));
        assertFalse(encoder.matches("clave-antigua", u.getClave()));
        verify(clienteRepo).save(u);
        verify(sesiones).revocarTodas("cliente@ejemplo.com");
        verify(codigos).invalidateAll("cliente@ejemplo.com");
    }

    @Test
    void codigoInvalidoNoTocaLaClaveNiLasSesiones() {
        when(codigos.validar(anyString(), eq(ClienteCodigo.TIPO_RECUPERACION), anyString()))
                .thenReturn(ClienteCodigoService.ResultadoValidacion.fallo("Codigo invalido."));

        assertThrows(IllegalStateException.class,
                () -> service.cambiarClave("cliente@ejemplo.com", "000000", "clave-nueva-segura"));
        verify(clienteRepo, never()).save(any());
        verify(sesiones, never()).revocarTodas(anyString());
    }

    @Test
    void bajaAnonimizaPIIYDestruyeLaCredencial() {
        ClienteUsuario u = usuario();
        when(codigos.validar(anyString(), eq(ClienteCodigo.TIPO_BAJA), anyString()))
                .thenReturn(ClienteCodigoService.ResultadoValidacion.correcto());
        when(clienteRepo.findByCorreo("cliente@ejemplo.com")).thenReturn(Optional.of(u));

        service.bajaCuenta("cliente@ejemplo.com", "123456", "");

        assertEquals("Cliente eliminado", u.getNombre());
        assertTrue(u.getCorreo().startsWith("eliminado-"));
        assertTrue(u.getCorreo().endsWith("@invalid.local"));
        assertNotEquals("cliente@ejemplo.com", u.getCorreo());
        assertFalse(encoder.matches("clave-antigua", u.getClave()));
        verify(clienteRepo).save(u);
        verify(sesiones).revocarTodas("cliente@ejemplo.com");
        verify(sesiones).revocarTodas(u.getCorreo());
        verify(codigos).invalidateAll("cliente@ejemplo.com");
    }

    @Test
    void bajaConCodigoDeRecuperacionInvalidoNoSeEjecuta() {
        when(codigos.validar(anyString(), eq(ClienteCodigo.TIPO_BAJA), anyString()))
                .thenReturn(ClienteCodigoService.ResultadoValidacion.correcto());
        when(codigos.validar(anyString(), eq(ClienteCodigo.TIPO_RECUPERACION), anyString()))
                .thenReturn(ClienteCodigoService.ResultadoValidacion.fallo("Codigo vencido."));

        assertThrows(IllegalStateException.class,
                () -> service.bajaCuenta("cliente@ejemplo.com", "123456", "000000"));
        verify(clienteRepo, never()).save(any());
        verify(sesiones, never()).revocarTodas(anyString());
    }

    @Test
    void correoNormalizadoAplicaParaCambioYBaja() {
        ClienteUsuario u = usuario();
        when(codigos.validar(anyString(), eq(ClienteCodigo.TIPO_RECUPERACION), anyString()))
                .thenReturn(ClienteCodigoService.ResultadoValidacion.correcto());
        when(clienteRepo.findByCorreo("cliente@ejemplo.com")).thenReturn(Optional.of(u));

        service.cambiarClave("  Cliente@Ejemplo.COM  ", "123456", "clave-nueva-segura");

        verify(clienteRepo).findByCorreo("cliente@ejemplo.com");
    }
}
