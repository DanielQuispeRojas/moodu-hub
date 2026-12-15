package com.idastasoft.licencias.service;

import com.idastasoft.licencias.model.Licencia;
import com.idastasoft.licencias.model.ModuloCatalogo;
import com.idastasoft.licencias.model.ModuloPlan;
import com.idastasoft.licencias.model.TipoKuska;
import com.idastasoft.licencias.repository.LicenciaModuloRepo;
import com.idastasoft.licencias.repository.LicenciaPackRepo;
import com.idastasoft.licencias.repository.LicenciaRepo;
import com.idastasoft.licencias.repository.MaquinaRepo;
import com.idastasoft.licencias.repository.ModuloCatalogoRepo;
import com.idastasoft.licencias.repository.ModuloPlanRepo;
import com.idastasoft.licencias.repository.PackDispositivosRepo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** TC-HUB-LIC-PLAN (2026-12-03): planes de los MODOS en terminos de licencia y semilla. */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class LicenciaPlanTierTest {

    @Mock private LicenciaRepo licenciaRepo;
    @Mock private MaquinaRepo maquinaRepo;
    @Mock private LicenciaModuloRepo terminoRepo;
    @Mock private ModuloCatalogoRepo moduloRepo;
    @Mock private LicenciaPackRepo licenciaPackRepo;
    @Mock private PackDispositivosRepo packRepo;
    @Mock private ModuloPlanRepo planRepo;

    private LicenciaService licencias;

    @BeforeEach
    void setUp() {
        when(terminoRepo.findByLicenciaId(any())).thenReturn(new ArrayList<>());
        when(terminoRepo.save(any())).thenAnswer(i -> i.getArgument(0));
        when(licenciaRepo.save(any())).thenAnswer(i -> i.getArgument(0));
        when(licenciaPackRepo.findByLicencia(any())).thenReturn(java.util.Optional.empty());
        PackDispositivosService packs = new PackDispositivosService(packRepo, licenciaPackRepo);
        licencias = new LicenciaService(licenciaRepo, maquinaRepo, terminoRepo,
                null, moduloRepo, packs, licenciaPackRepo);
    }

    private Licencia licencia() {
        Licencia l = new Licencia();
        l.setId(1L);
        l.setCorreo("qa@test.com");
        l.setMaquinasPermitidas(3);
        l.setVigenciaUnidad(Licencia.UnidadVigencia.INDEFINIDO);
        l.setActiva(true);
        return l;
    }

    private ModuloCatalogo modulo(String clave, ModuloCatalogo.TipoLicencia tipo) {
        ModuloCatalogo m = new ModuloCatalogo();
        m.setClave(clave);
        m.setNombre(clave);
        m.setTipo(tipo);
        m.setPrecio(new BigDecimal("1200"));
        m.setActivo(true);
        return m;
    }

    private Map<String, Object> termino(String clave, String plan, int periodos) {
        return Map.of("clave", clave, "plan", plan, "periodos", periodos, "fechaInicio", "2026-12-03");
    }

    @Test
    @DisplayName("PLUS acepta TRIENAL y guarda el termino")
    void plusTrienalOk() {
        when(moduloRepo.findByClave("kuska_plus")).thenReturn(modulo("kuska_plus", ModuloCatalogo.TipoLicencia.PAGA));
        licencias.guardarTerminos(licencia(), List.of(termino("kuska_plus", "TRIENAL", 1)));
        ArgumentCaptor<com.idastasoft.licencias.model.LicenciaModulo> cap =
                ArgumentCaptor.forClass(com.idastasoft.licencias.model.LicenciaModulo.class);
        verify(terminoRepo).save(cap.capture());
        assertEquals(com.idastasoft.licencias.model.LicenciaModulo.PlanModulo.TRIENAL, cap.getValue().getPlan());
        assertEquals("kuska_plus", cap.getValue().getModuloClave());
    }

    @Test
    @DisplayName("PLUS rechaza MENSUAL con motivo de periodicidad")
    void plusMensualRechazado() {
        when(moduloRepo.findByClave("kuska_plus")).thenReturn(modulo("kuska_plus", ModuloCatalogo.TipoLicencia.PAGA));
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> licencias.guardarTerminos(licencia(), List.of(termino("kuska_plus", "MENSUAL", 12))));
        assertTrue(e.getMessage().contains("KUSKA PLUS"));
        verify(terminoRepo, never()).save(any());
    }

    @Test
    @DisplayName("PRO rechaza TRIENAL; acepta MENSUAL")
    void proTrienalRechazadoYMensualOk() {
        when(moduloRepo.findByClave("kuska_pro")).thenReturn(modulo("kuska_pro", ModuloCatalogo.TipoLicencia.PAGA));
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> licencias.guardarTerminos(licencia(), List.of(termino("kuska_pro", "TRIENAL", 1))));
        assertTrue(e.getMessage().contains("KUSKA PRO"));
        licencias.guardarTerminos(licencia(), List.of(termino("kuska_pro", "MENSUAL", 1)));
    }

    @Test
    @DisplayName("clave escrita con guion se canoniza al modo correspondiente")
    void claveConGuionSeCanoniza() {
        when(moduloRepo.findByClave("kuska_plus")).thenReturn(modulo("kuska_plus", ModuloCatalogo.TipoLicencia.PAGA));
        licencias.guardarTerminos(licencia(), List.of(termino("kuska-plus", "TRIENAL", 1)));
        ArgumentCaptor<com.idastasoft.licencias.model.LicenciaModulo> cap =
                ArgumentCaptor.forClass(com.idastasoft.licencias.model.LicenciaModulo.class);
        verify(terminoRepo).save(cap.capture());
        assertEquals("kuska_plus", cap.getValue().getModuloClave());
    }

    @Test
    @DisplayName("PERMANENTE de pago sigue rechazado; GRATIS lo conserva")
    void permanenteSoloGratis() {
        when(moduloRepo.findByClave("kuska_plus")).thenReturn(modulo("kuska_plus", ModuloCatalogo.TipoLicencia.PAGA));
        when(moduloRepo.findByClave("modulo-gratis")).thenReturn(modulo("modulo-gratis", ModuloCatalogo.TipoLicencia.GRATIS));
        assertThrows(IllegalArgumentException.class,
                () -> licencias.guardarTerminos(licencia(), List.of(termino("kuska_plus", "PERMANENTE", 1))));
        licencias.guardarTerminos(licencia(), List.of(termino("modulo-gratis", "PERMANENTE", 1)));
    }

    @Test
    @DisplayName("la semilla del catalogo crea PLUS con plan TRIENAL (nunca PERMANENTE)")
    void semillaPlusTrienal() {
        TierKuskaSemillaRunner runner = new TierKuskaSemillaRunner(moduloRepo, planRepo);
        when(moduloRepo.findByClave(TipoKuska.CLAVE_PLUS)).thenReturn(null);
        when(moduloRepo.findByClave(TipoKuska.CLAVE_PRO)).thenReturn(null);
        when(moduloRepo.saveAll(any())).thenAnswer(i -> i.getArgument(0));
        when(planRepo.saveAll(any())).thenAnswer(i -> i.getArgument(0));
        runner.sembrarSiNoHay();
        ArgumentCaptor<Iterable<ModuloPlan>> cap = ArgumentCaptor.forClass(Iterable.class);
        verify(planRepo).saveAll(cap.capture());
        List<ModuloPlan> planes = new ArrayList<>();
        cap.getValue().forEach(planes::add);
        assertEquals(3, planes.size());
        ModuloPlan plus = planes.stream()
                .filter(p -> p.getModulo() != null && TipoKuska.CLAVE_PLUS.equals(p.getModulo().getClave()))
                .findFirst().orElseThrow();
        assertEquals(ModuloPlan.TipoPlan.TRIENAL, plus.getTipo());
    }
}
