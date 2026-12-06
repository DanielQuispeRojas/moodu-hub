package com.idastasoft.licencias.service;

import com.idastasoft.licencias.model.ModuloCatalogo;
import com.idastasoft.licencias.model.ModuloPlan;
import com.idastasoft.licencias.repository.ModuloPlanRepo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

/**
 * Planes por modulo del catalogo (REQ-HUB-PLANES-01).
 *
 * <p>Lo importante aqui es la <b>sintesis legacy</b>: los modulos ya cargados
 * en el Hub no tienen filas en {@code modulo_plan} y no deben romperse: la
 * Tienda tiene que seguir viendo un plan, deducido del precio/vigencia
 * que ya tenia el modulo.</p>
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ModuloPlanServiceTest {

    @Mock
    private ModuloPlanRepo repo;

    @Mock
    private com.idastasoft.licencias.repository.HubParametroRepo parametroRepo;

    private ModuloPlanService service;

    @BeforeEach
    void setUp() {
        // ParametroService es una clase concreta: se instancia real con un repo
        // mockeado (Mockito inline no puede mockearla en este JDK).
        when(parametroRepo.findByClaveIgnoreCase(any())).thenReturn(java.util.Optional.empty());
        ParametroService parametros = new ParametroService(parametroRepo);
        when(repo.save(any(ModuloPlan.class))).thenAnswer(i -> i.getArgument(0));
        service = new ModuloPlanService(repo, parametros);
    }

    private ModuloCatalogo modulo(String clave, ModuloCatalogo.TipoLicencia tipo,
                                  BigDecimal precio, int vigenciaDias) {
        ModuloCatalogo m = new ModuloCatalogo();
        m.setId(1L);
        m.setClave(clave);
        m.setNombre(clave);
        m.setTipo(tipo);
        m.setPrecio(precio);
        m.setVigenciaDias(vigenciaDias);
        return m;
    }

    private void sinPlanesPropios() {
        when(repo.findByModuloIdOrderByOrdenAscIdAsc(1L)).thenReturn(List.of());
    }

    private ModuloPlan mensual(String precio) {
        ModuloPlan p = new ModuloPlan();
        p.setId(7L);
        p.setTipo(ModuloPlan.TipoPlan.MENSUAL);
        p.setPrecio(new BigDecimal(precio));
        p.setPeriodos(1);
        return p;
    }

    // ─── Sintesis desde los campos legacy ─────────────────────────

    @Test
    @DisplayName("modulo GRATIS sin planes -> plan PERMANENTE precio 0")
    void gratisSeSintetizaPermanente() {
        sinPlanesPropios();
        List<Map<String, Object>> out = service.planesPublicos(1L,
                modulo("gratis", ModuloCatalogo.TipoLicencia.GRATIS, BigDecimal.ZERO, 0));
        assertEquals(1, out.size());
        assertEquals("PERMANENTE", out.get(0).get("tipo"));
        assertEquals(Boolean.TRUE, out.get(0).get("gratuito"));
        assertEquals(0, out.get(0).get("vigenciaDias"));
        assertEquals("Gratuito", out.get(0).get("etiqueta"));
    }

    @Test
    @DisplayName("modulo PAGA de 30 dias -> plan MENSUAL x1")
    void pagaSeSintetizaMensual() {
        sinPlanesPropios();
        List<Map<String, Object>> out = service.planesPublicos(1L,
                modulo("caja", ModuloCatalogo.TipoLicencia.PAGA, new BigDecimal("1500"), 30));
        assertEquals(1, out.size());
        assertEquals("MENSUAL", out.get(0).get("tipo"));
        assertEquals(1, out.get(0).get("periodos"));
        assertEquals(30, out.get(0).get("vigenciaDias"));
        assertEquals("Mensual", out.get(0).get("etiqueta"));
    }

    @Test
    @DisplayName("modulo PAGA de 365 dias -> plan ANUAL x1")
    void pagoSeSintetizaAnual() {
        sinPlanesPropios();
        List<Map<String, Object>> out = service.planesPublicos(1L,
                modulo("recepcion", ModuloCatalogo.TipoLicencia.PAGA, new BigDecimal("3500"), 365));
        assertEquals("ANUAL", out.get(0).get("tipo"));
        assertEquals("Anual", out.get(0).get("etiqueta"));
    }

    @Test
    @DisplayName("modulo PAGA sin vigencia (0 dias) -> TRIENAL (HUB-11)")
    void sinVigenciaSeSintetizaTrienal() {
        sinPlanesPropios();
        List<Map<String, Object>> out = service.planesPublicos(1L,
                modulo("legacy", ModuloCatalogo.TipoLicencia.PAGA, new BigDecimal("900"), 0));
        assertEquals("TRIENAL", out.get(0).get("tipo"));
        assertEquals("Plan de 3 años", out.get(0).get("etiqueta"));
        assertEquals(1095, out.get(0).get("vigenciaDias"));
    }

    // ─── Planes propios ────────────────────────────────────────────

    @Test
    @DisplayName("planes propios mandan sobre el legacy (cada plan su precio)")
    void planesPropiosMandan() {
        ModuloPlan m = new ModuloPlan();
        m.setId(10L);
        m.setModulo(modulo("caja", ModuloCatalogo.TipoLicencia.PAGA, new BigDecimal("1500"), 30));
        m.setTipo(ModuloPlan.TipoPlan.MENSUAL);
        m.setPrecio(new BigDecimal("39"));
        m.setPeriodos(1);
        ModuloPlan a = new ModuloPlan();
        a.setId(11L);
        a.setTipo(ModuloPlan.TipoPlan.PERMANENTE);
        a.setPrecio(new BigDecimal("1500"));
        a.setPeriodos(1);
        when(repo.findByModuloIdOrderByOrdenAscIdAsc(1L)).thenReturn(List.of(m, a));

        List<Map<String, Object>> out = service.planesPublicos(1L,
                modulo("caja", ModuloCatalogo.TipoLicencia.PAGA, new BigDecimal("1500"), 30));
        assertEquals(2, out.size());
        assertEquals("MENSUAL", out.get(0).get("tipo"));
        assertEquals(new BigDecimal("39"), out.get(0).get("precio"));
        assertEquals("PERMANENTE", out.get(1).get("tipo"));
    }

    @Test
    @DisplayName("un plan inactivo no se expone en la Tienda")
    void planInactivoNoSeExpone() {
        ModuloPlan p = new ModuloPlan();
        p.setId(12L);
        p.setTipo(ModuloPlan.TipoPlan.MENSUAL);
        p.setPrecio(new BigDecimal("10"));
        p.setPeriodos(1);
        p.setActivo(false);
        when(repo.findByModuloIdOrderByOrdenAscIdAsc(1L)).thenReturn(List.of(p));

        List<Map<String, Object>> out = service.planesPublicos(1L,
                modulo("caja", ModuloCatalogo.TipoLicencia.PAGA, new BigDecimal("1500"), 30));
        assertTrue(out.isEmpty(), "con un unico plan inactivo la lista publica queda vacia");
    }

    // ─── ADMIN ─────────────────────────────────────────────────────

    @Test
    @DisplayName("guardar crea el plan si no existe de ese tipo")
    void guardarCreaSiNoExiste() {
        when(repo.findByModuloIdOrderByOrdenAscIdAsc(1L)).thenReturn(List.of());
        when(repo.save(any(ModuloPlan.class))).thenAnswer(i -> i.getArgument(0));

        Map<String, Object> out = service.guardar(
                modulo("caja", ModuloCatalogo.TipoLicencia.PAGA, new BigDecimal("1500"), 30),
                Map.of("tipo", "MENSUAL", "precio", "39", "periodos", 1));
        assertEquals("MENSUAL", out.get("tipo"));
        assertEquals(new BigDecimal("39"), out.get("precio"));
    }

    @Test
    @DisplayName("guardar con tipo repetido EDITA el existente (no duplica)")
    void guardarEditaElExistente() {
        ModuloPlan p = new ModuloPlan();
        p.setId(13L);
        p.setTipo(ModuloPlan.TipoPlan.MENSUAL);
        p.setPrecio(new BigDecimal("39"));
        p.setPeriodos(1);
        when(repo.findByModuloIdOrderByOrdenAscIdAsc(1L)).thenReturn(List.of(p));
        when(repo.save(any(ModuloPlan.class))).thenAnswer(i -> i.getArgument(0));

        Map<String, Object> out = service.guardar(
                modulo("caja", ModuloCatalogo.TipoLicencia.PAGA, new BigDecimal("1500"), 30),
                Map.of("tipo", "MENSUAL", "precio", "49"));
        assertEquals(13L, out.get("id"), "debe editar el plan existente, no crear otro");
        assertEquals(new BigDecimal("49"), out.get("precio"));
    }

    @Test
    @DisplayName("TRIENAL ignora los periodos que le manden (HUB-11)")
    void trienalIgnoraPeriodos() {
        when(repo.findByModuloIdOrderByOrdenAscIdAsc(1L)).thenReturn(List.of());
        when(repo.save(any(ModuloPlan.class))).thenAnswer(i -> i.getArgument(0));

        Map<String, Object> out = service.guardar(
                modulo("caja", ModuloCatalogo.TipoLicencia.PAGA, new BigDecimal("1500"), 30),
                Map.of("tipo", "TRIENAL", "precio", "1500", "periodos", 12));
        assertEquals(1, out.get("periodos"));
        assertEquals(1095, out.get("vigenciaDias"));
    }

    @Test
    @DisplayName("tipo de plan invalido -> error claro (no un 500)")
    void tipoInvalidoDaErrorClaro() {
        assertThrows(IllegalArgumentException.class, () -> service.guardar(
                modulo("caja", ModuloCatalogo.TipoLicencia.PAGA, BigDecimal.ONE, 30),
                Map.of("tipo", "TRIMESTRAL", "precio", "1")));
    }

    // ─── Modulos que son un TIER de KUSKA (PLUS / PRO) ────────────────

    @Test
    @DisplayName("kuska_plus solo admite TRIENAL (antes PERMANENTE)")
    void plusSoloTrienal() {
        when(repo.findByModuloIdOrderByOrdenAscIdAsc(1L)).thenReturn(List.of());
        when(repo.save(any(ModuloPlan.class))).thenAnswer(i -> i.getArgument(0));

        Map<String, Object> ok = service.guardar(modulo("kuska_plus", ModuloCatalogo.TipoLicencia.PAGA, new BigDecimal("1200"), 0),
                Map.of("tipo", "TRIENAL", "precio", "1200"));
        assertEquals("TRIENAL", ok.get("tipo"));

        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> service.guardar(
                modulo("kuska_plus", ModuloCatalogo.TipoLicencia.PAGA, new BigDecimal("1200"), 0),
                Map.of("tipo", "MENSUAL", "precio", "1200")));
        assertTrue(e.getMessage().contains("TRIENAL"), e.getMessage());
    }

    @Test
    @DisplayName("kuska_pro admite MENSUAL y ANUAL, pero no TRIENAL")
    void proNoAdmiteTrienal() {
        when(repo.findByModuloIdOrderByOrdenAscIdAsc(1L)).thenReturn(List.of(mensual("299")));
        when(repo.save(any(ModuloPlan.class))).thenAnswer(i -> i.getArgument(0));

        for (String tipo : new String[]{"MENSUAL", "ANUAL"}) {
            Map<String, Object> ok = service.guardar(modulo("kuska_pro", ModuloCatalogo.TipoLicencia.PAGA, new BigDecimal("299"), 30),
                    Map.of("tipo", tipo, "precio", "299"));
            assertEquals(tipo, ok.get("tipo"));
        }
        assertThrows(IllegalArgumentException.class, () -> service.guardar(
                modulo("kuska_pro", ModuloCatalogo.TipoLicencia.PAGA, new BigDecimal("299"), 30),
                Map.of("tipo", "TRIENAL", "precio", "299")));
    }

    @Test
    @DisplayName("un modulo normal NO se restringe (trienal, mensual o anual)")
    void moduloNormalSinRestriccion() {
        when(repo.findByModuloIdOrderByOrdenAscIdAsc(1L)).thenReturn(List.of(mensual("3500")));
        when(repo.save(any(ModuloPlan.class))).thenAnswer(i -> i.getArgument(0));

        for (String tipo : new String[]{"TRIENAL", "MENSUAL", "ANUAL"}) {
            Map<String, Object> ok = service.guardar(modulo("recepcion", ModuloCatalogo.TipoLicencia.PAGA, new BigDecimal("3500"), 0),
                    Map.of("tipo", tipo, "precio", "3500"));
            assertEquals(tipo, ok.get("tipo"));
        }
    }

    // ─── SP-1 (REQ-HUBPAQ-01) ─────────────────────────────────────

    @Test
    @DisplayName("guardar MENSUAL genera el ANUAL = mensual × factor del admin")
    void mensualGeneraAnual() {
        sinPlanesPropios();
        service.guardar(modulo("recepcion", ModuloCatalogo.TipoLicencia.PAGA,
                new BigDecimal("3500"), 0), Map.of("tipo", "MENSUAL", "precio", "79"));
        org.mockito.ArgumentCaptor<ModuloPlan> cap = org.mockito.ArgumentCaptor.forClass(ModuloPlan.class);
        org.mockito.Mockito.verify(repo, org.mockito.Mockito.atLeastOnce()).save(cap.capture());
        ModuloPlan anual = cap.getAllValues().stream()
                .filter(p -> p.getTipo() == ModuloPlan.TipoPlan.ANUAL).findFirst().orElseThrow();
        assertEquals(0, new BigDecimal("790.00").compareTo(anual.getPrecio()));
    }

    @Test
    @DisplayName("ANUAL sin MENSUAL se rechaza con motivo (no se inventa precio)")
    void anualSinMensualSeRechaza() {
        sinPlanesPropios();
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () ->
                service.guardar(modulo("caja", ModuloCatalogo.TipoLicencia.PAGA,
                        new BigDecimal("1500"), 30), Map.of("tipo", "ANUAL", "precio", "1")));
        assertTrue(e.getMessage().contains("MENSUAL"));
    }

    @Test
    @DisplayName("descuento vigente se aplica al precio publico; fuera de rango no")
    void descuentoDeTemporada() {
        sinPlanesPropios();
        ModuloCatalogo m = modulo("caja", ModuloCatalogo.TipoLicencia.PAGA, new BigDecimal("1500"), 30);
        m.setDescuentoPct(20);
        m.setDescuentoInicio(java.time.LocalDate.now().minusDays(1));
        m.setDescuentoFin(java.time.LocalDate.now().plusDays(1));
        Map<String, Object> oferta = service.planesPublicos(1L, m).get(0);
        assertEquals(0, new BigDecimal("1200.00").compareTo((BigDecimal) oferta.get("precio")));
        assertEquals(Boolean.TRUE, oferta.get("descuentoVigente"));
        assertEquals(0, new BigDecimal("1500.00").compareTo((BigDecimal) oferta.get("precioLista")));

        m.setDescuentoInicio(java.time.LocalDate.now().plusDays(5));
        m.setDescuentoFin(java.time.LocalDate.now().plusDays(10));
        Map<String, Object> sinOferta = service.planesPublicos(1L, m).get(0);
        assertEquals(Boolean.FALSE, sinOferta.get("descuentoVigente"));
        assertEquals(0, new BigDecimal("1500.00").compareTo((BigDecimal) sinOferta.get("precio")));
    }

    @Test
    @DisplayName("H-04: con planes propios manda el plan de entrada, no el precio legacy")
    void precioDeEntrada_conPlanes_ignoraLegacy() {
        List<Map<String, Object>> planes = List.of(
                Map.of("tipo", "MENSUAL", "precio", new BigDecimal("120"), "precioLista", new BigDecimal("120")),
                Map.of("tipo", "ANUAL", "precio", new BigDecimal("1200"), "precioLista", new BigDecimal("1200")));
        ModuloCatalogo almacen = modulo("almacen", ModuloCatalogo.TipoLicencia.PAGA,
                new BigDecimal("3000"), 30);
        assertEquals(0, new BigDecimal("120").compareTo(
                service.precioDeEntrada(planes, almacen, almacen.getPrecio())));
    }

    @Test
    @DisplayName("H-04: sin planes propios se conserva el precio legacy (compatibilidad)")
    void precioDeEntrada_sinPlanes_usoLegacy() {
        ModuloCatalogo recepcion = modulo("recepcion", ModuloCatalogo.TipoLicencia.PAGA,
                new BigDecimal("3500"), 0);
        assertEquals(0, new BigDecimal("3500").compareTo(
                service.precioDeEntrada(List.of(), recepcion, recepcion.getPrecio())));
    }

    @Test
    @DisplayName("H-04: modulo GRATIS con plan 0 manda 0 aunque haya legacy")
    void precioDeEntrada_gratis() {
        List<Map<String, Object>> planes = List.of(
                Map.of("tipo", "PERMANENTE", "precio", BigDecimal.ZERO, "precioLista", BigDecimal.ZERO));
        ModuloCatalogo votaciones = modulo("votaciones", ModuloCatalogo.TipoLicencia.GRATIS,
                BigDecimal.ZERO, 0);
        assertEquals(0, BigDecimal.ZERO.compareTo(
                service.precioDeEntrada(planes, votaciones, votaciones.getPrecio())));
    }

    // ─── REQ-HUB-CAT-01/02/05 (2026-12-06) ────────────────────────

    private ModuloPlan anual(String precio, boolean manual) {
        ModuloPlan p = new ModuloPlan();
        p.setId(8L);
        p.setTipo(ModuloPlan.TipoPlan.ANUAL);
        p.setPrecio(new BigDecimal(precio));
        p.setPrecioManual(manual);
        p.setPeriodos(1);
        return p;
    }

    @Test
    @DisplayName("REQ-HUB-CAT-02: ANUAL fijado a mano NO se recalcula al guardar MENSUAL")
    void anualManualNoSeRecalcula() {
        ModuloPlan manual = anual("850", true);
        when(repo.findByModuloIdOrderByOrdenAscIdAsc(1L)).thenReturn(List.of(mensual("79"), manual));
        service.guardar(modulo("caja", ModuloCatalogo.TipoLicencia.PAGA, new BigDecimal("1500"), 30),
                Map.of("tipo", "MENSUAL", "precio", "79"));
        assertEquals(0, new BigDecimal("850").compareTo(manual.getPrecio()));
        assertTrue(manual.esPrecioManual());
    }

    @Test
    @DisplayName("REQ-HUB-CAT-02: ANUAL automático sí se deriva del factor")
    void anualAutomaticoSeDeriva() {
        ModuloPlan automatico = anual("790", false);
        when(repo.findByModuloIdOrderByOrdenAscIdAsc(1L)).thenReturn(List.of(mensual("79"), automatico));
        service.guardar(modulo("caja", ModuloCatalogo.TipoLicencia.PAGA, new BigDecimal("1500"), 30),
                Map.of("tipo", "MENSUAL", "precio", "69"));
        assertEquals(0, new BigDecimal("690.00").compareTo(automatico.getPrecio()));
        assertFalse(automatico.esPrecioManual());
    }

    @Test
    @DisplayName("REQ-HUB-CAT-02: guardar ANUAL con precioManual=true respeta el precio")
    void guardarAnualManualRespetaPrecio() {
        sinPlanesPropios();
        Map<String, Object> out = service.guardar(
                modulo("caja", ModuloCatalogo.TipoLicencia.PAGA, new BigDecimal("1500"), 30),
                Map.of("tipo", "ANUAL", "precio", "880", "precioManual", Boolean.TRUE));
        assertEquals(0, new BigDecimal("880").compareTo((BigDecimal) out.get("precio")));
        assertEquals(Boolean.TRUE, out.get("precioManual"));
    }

    @Test
    @DisplayName("REQ-HUB-CAT-01: precio con 3 decimales se rechaza con motivo")
    void precioConTresDecimalesSeRechaza() {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () ->
                service.guardar(modulo("caja", ModuloCatalogo.TipoLicencia.PAGA, BigDecimal.ZERO, 0),
                        Map.of("tipo", "MENSUAL", "precio", "79.001")));
        assertTrue(e.getMessage().contains("2 decimales"));
    }

    @Test
    @DisplayName("REQ-HUB-CAT-01: precio fuera de rango se rechaza sin filtrar SQL")
    void precioFueraDeRangoSeRechaza() {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () ->
                service.guardar(modulo("caja", ModuloCatalogo.TipoLicencia.PAGA, BigDecimal.ZERO, 0),
                        Map.of("tipo", "MENSUAL", "precio", "999999999999")));
        assertTrue(e.getMessage().contains("maximo permitido"));
    }

    @Test
    @DisplayName("REQ-HUB-CAT-05: validar alta con los 3 precios pasa; tier Plus rechaza MENSUAL")
    void validarPlanesDeAltaTier() {
        ModuloCatalogo caja = modulo("caja", ModuloCatalogo.TipoLicencia.PAGA, BigDecimal.ZERO, 0);
        Map<String, BigDecimal> tres = new java.util.LinkedHashMap<>();
        tres.put("MENSUAL", new BigDecimal("79"));
        tres.put("ANUAL", new BigDecimal("790"));
        tres.put("TRIENAL", new BigDecimal("2370"));
        assertDoesNotThrow(() -> service.validarPlanesDeAlta(caja, tres));

        ModuloCatalogo plus = modulo("kuska_plus", ModuloCatalogo.TipoLicencia.PAGA, BigDecimal.ZERO, 0);
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> service.validarPlanesDeAlta(plus, tres));
        assertTrue(e.getMessage().contains("KUSKA PLUS"));

        // Un plan NO ofrecido (precio null) no se valida: Plus con solo TRIENAL pasa.
        Map<String, BigDecimal> soloTrienal = new java.util.LinkedHashMap<>();
        soloTrienal.put("MENSUAL", null);
        soloTrienal.put("ANUAL", null);
        soloTrienal.put("TRIENAL", new BigDecimal("3000"));
        assertDoesNotThrow(() -> service.validarPlanesDeAlta(plus, soloTrienal));
    }

    // ─── HUB-QA-02 (2026-12-04) ───────────────────────────────────

    @Test
    @DisplayName("F-03: plan PAGA sin precio -> 400 con motivo (antes guardaba 0.00)")
    void precioAusenteEnPagaSeRechaza() {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> service.guardar(
                modulo("caja", ModuloCatalogo.TipoLicencia.PAGA, new BigDecimal("1500"), 30),
                Map.of("tipo", "TRIENAL")));
        assertTrue(e.getMessage().contains("mayor a 0"));
        org.mockito.Mockito.verify(repo, org.mockito.Mockito.never()).save(any(ModuloPlan.class));
    }

    @Test
    @DisplayName("F-03: plan PAGA con precio 0 -> se rechaza; GRATIS sigue en 0")
    void precioCeroEnPagaSeRechaza() {
        assertThrows(IllegalArgumentException.class, () -> service.guardar(
                modulo("caja", ModuloCatalogo.TipoLicencia.PAGA, new BigDecimal("1500"), 30),
                Map.of("tipo", "TRIENAL", "precio", 0)));
        when(repo.findByModuloIdOrderByOrdenAscIdAsc(1L)).thenReturn(List.of());
        Map<String, Object> gratis = service.guardar(
                modulo("votaciones", ModuloCatalogo.TipoLicencia.GRATIS, BigDecimal.ZERO, 0),
                Map.of("tipo", "MENSUAL", "precio", 0));
        assertEquals(BigDecimal.ZERO, gratis.get("precio"), "un módulo GRATIS sí puede quedar en 0");
    }

    @Test
    @DisplayName("F-02: conversion colisiona con un TRIENAL previo -> fusiona, no deja PERMANENTE")
    void conversionConColisionFusiona() {
        ModuloCatalogo paga = modulo("kuska_plus", ModuloCatalogo.TipoLicencia.PAGA,
                new BigDecimal("1200"), 0);
        ModuloPlan legacy = new ModuloPlan();
        legacy.setId(1L);
        legacy.setModulo(paga);
        legacy.setTipo(ModuloPlan.TipoPlan.PERMANENTE);
        legacy.setPrecio(new BigDecimal("1200"));
        legacy.setActivo(true);
        ModuloPlan trienal = new ModuloPlan();
        trienal.setId(2L);
        trienal.setModulo(paga);
        trienal.setTipo(ModuloPlan.TipoPlan.TRIENAL);
        trienal.setPrecio(BigDecimal.ZERO);
        trienal.setActivo(false);
        when(repo.findAll()).thenReturn(List.of(legacy, trienal));
        when(repo.findByModuloIdOrderByOrdenAscIdAsc(1L)).thenReturn(List.of(legacy, trienal));

        assertEquals(1, service.convertirPermanentesDePago());
        assertEquals(0, new BigDecimal("1200").compareTo(trienal.getPrecio()));
        assertTrue(trienal.isActivo(), "se conserva el estado del plan de pago vigente");
        org.mockito.Mockito.verify(repo).delete(legacy);
    }
}