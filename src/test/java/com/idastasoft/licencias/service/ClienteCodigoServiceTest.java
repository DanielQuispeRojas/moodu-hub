package com.idastasoft.licencias.service;

import com.idastasoft.licencias.model.ClienteCodigo;
import com.idastasoft.licencias.repository.ClienteCodigoRepo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** REQ-HUB-RECUP-01 / HUB-BAJA-01: codigo hasheado, de un solo uso y con caducidad. */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ClienteCodigoServiceTest {

    @Mock private ClienteCodigoRepo repo;
    @Mock private CorreoService correo;

    private final PasswordEncoder encoder = new BCryptPasswordEncoder();
    private ClienteCodigoService service;

    @BeforeEach
    void setUp() {
        service = new ClienteCodigoService(repo, encoder, correo);
    }

    private ClienteCodigo codigo(String plano, LocalDateTime expira, int intentos, boolean usado) {
        ClienteCodigo c = new ClienteCodigo();
        c.setCorreo("cliente@ejemplo.com");
        c.setTipo(ClienteCodigo.TIPO_RECUPERACION);
        c.setHash(encoder.encode(plano));
        c.setExpira(expira);
        c.setIntentos(intentos);
        c.setUsado(usado);
        return c;
    }

    @Test
    void enviarGuardaElHashDelMismoCodigoQueSeEnvio() {
        when(repo.countByCorreoAndTipoAndFechaCreacionAfter(anyString(), anyString(), any()))
                .thenReturn(0L);
        when(repo.findByCorreoAndTipoOrderByFechaCreacionDesc(anyString(), anyString()))
                .thenReturn(new ArrayList<>());
        when(correo.enviarCodigo(anyString(), anyString(), anyString())).thenReturn(true);

        ClienteCodigoService.ResultadoEnvio r =
                service.enviar(" Cliente@Ejemplo.COM ", ClienteCodigo.TIPO_RECUPERACION);

        assertTrue(r.ok());
        ArgumentCaptor<String> enviado = ArgumentCaptor.forClass(String.class);
        verify(correo).enviarCodigo(eq("cliente@ejemplo.com"), enviado.capture(),
                eq(ClienteCodigo.TIPO_RECUPERACION));
        assertEquals(6, enviado.getValue().length());
        ArgumentCaptor<ClienteCodigo> guardado = ArgumentCaptor.forClass(ClienteCodigo.class);
        verify(repo).save(guardado.capture());
        assertEquals("cliente@ejemplo.com", guardado.getValue().getCorreo());
        assertNotEquals(enviado.getValue(), guardado.getValue().getHash());
        assertTrue(encoder.matches(enviado.getValue(), guardado.getValue().getHash()));
    }

    @Test
    void falloDeSmtpNoGuardaNingunCodigo() {
        when(repo.countByCorreoAndTipoAndFechaCreacionAfter(anyString(), anyString(), any()))
                .thenReturn(0L);
        when(correo.enviarCodigo(anyString(), anyString(), anyString())).thenReturn(false);

        ClienteCodigoService.ResultadoEnvio r = service.enviar("cliente@ejemplo.com", ClienteCodigo.TIPO_RECUPERACION);

        assertFalse(r.ok());
        assertFalse(r.limitado());
        verify(repo, never()).save(any());
    }

    @Test
    void tresSolicitudesEnQuinceMinutosBloqueanLaCuarta() {
        when(repo.countByCorreoAndTipoAndFechaCreacionAfter(anyString(), anyString(), any()))
                .thenReturn((long) ClienteCodigoService.MAX_SOLICITUDES);

        ClienteCodigoService.ResultadoEnvio r = service.enviar("cliente@ejemplo.com", ClienteCodigo.TIPO_BAJA);

        assertFalse(r.ok());
        assertTrue(r.limitado());
        verifyNoInteractions(correo);
        verify(repo, never()).save(any());
    }

    @Test
    void codigoCorrectoSeQuemaYNoSirveDosVeces() {
        ClienteCodigo c = codigo("123456", LocalDateTime.now().plusMinutes(10), 0, false);
        when(repo.findByCorreoAndTipoOrderByFechaCreacionDesc(anyString(), anyString()))
                .thenReturn(new ArrayList<>(List.of(c)));

        assertTrue(service.validar("cliente@ejemplo.com", ClienteCodigo.TIPO_RECUPERACION, "123456").ok());
        assertTrue(c.isUsado());
        assertFalse(service.validar("cliente@ejemplo.com", ClienteCodigo.TIPO_RECUPERACION, "123456").ok());
    }

    @Test
    void codigoErroneoSumaIntentoYSinCambiarLaClave() {
        ClienteCodigo c = codigo("123456", LocalDateTime.now().plusMinutes(10), 0, false);
        when(repo.findByCorreoAndTipoOrderByFechaCreacionDesc(anyString(), anyString()))
                .thenReturn(new ArrayList<>(List.of(c)));

        ClienteCodigoService.ResultadoValidacion r =
                service.validar("cliente@ejemplo.com", ClienteCodigo.TIPO_RECUPERACION, "000000");

        assertFalse(r.ok());
        assertEquals(1, c.getIntentos());
        assertFalse(c.isUsado());
    }

    @Test
    void codigoVencidoYCincoIntentosSeQueman() {
        ClienteCodigo vencido = codigo("123456", LocalDateTime.now().minusMinutes(1), 0, false);
        when(repo.findByCorreoAndTipoOrderByFechaCreacionDesc(anyString(), anyString()))
                .thenReturn(new ArrayList<>(List.of(vencido)));
        assertFalse(service.validar("cliente@ejemplo.com", ClienteCodigo.TIPO_RECUPERACION, "123456").ok());
        assertTrue(vencido.isUsado());

        ClienteCodigo agotado = codigo("123456", LocalDateTime.now().plusMinutes(10),
                ClienteCodigoService.MAX_INTENTOS, false);
        when(repo.findByCorreoAndTipoOrderByFechaCreacionDesc(anyString(), anyString()))
                .thenReturn(new ArrayList<>(List.of(agotado)));
        assertFalse(service.validar("cliente@ejemplo.com", ClienteCodigo.TIPO_RECUPERACION, "123456").ok());
        assertTrue(agotado.isUsado());
    }

    @Test
    void sinCodigoOSinCorreoNoValida() {
        assertFalse(service.validar("cliente@ejemplo.com", ClienteCodigo.TIPO_RECUPERACION, "").ok());
        when(repo.findByCorreoAndTipoOrderByFechaCreacionDesc(anyString(), anyString()))
                .thenReturn(new ArrayList<>());
        assertFalse(service.validar("otro@ejemplo.com", ClienteCodigo.TIPO_RECUPERACION, "123456").ok());
    }

    @Test
    void invalidateAllQuemaTodosLosCodigosVivosDelCorreo() {
        ClienteCodigo a = codigo("111111", LocalDateTime.now().plusMinutes(10), 0, false);
        ClienteCodigo b = codigo("222222", LocalDateTime.now().plusMinutes(10), 0, false);
        when(repo.findByCorreo("cliente@ejemplo.com")).thenReturn(List.of(a, b));

        service.invalidateAll("CLIENTE@ejemplo.com");

        assertTrue(a.isUsado());
        assertTrue(b.isUsado());
        verify(repo).saveAll(anyList());
    }
}
