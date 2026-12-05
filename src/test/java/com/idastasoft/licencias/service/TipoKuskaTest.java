package com.idastasoft.licencias.service;

import com.idastasoft.licencias.model.TipoKuska;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Los TRES modos de KUSKA (REQ-HUB-TIER-01).
 *
 * <p>KUSKA no es un modulo: es el sistema. Estos tres modos definen el
 * ALCANCE (que puede hacer el core) y su tipo se deduce de los modulos de la
 * licencia, no de una columna que pueda contradecir a la lista.</p>
 */
class TipoKuskaTest {

    // ─── Deduccion desde los modulos de la licencia ─────────────────

    @Test
    @DisplayName("sin modulos de KUSKA -> GRATIS (lo que todos pueden tener)")
    void sinModulosEsGratis() {
        assertEquals(TipoKuska.GRATIS, TipoKuska.deLicencia(List.of("recepcion", "operador_caja_chica")));
        assertEquals(TipoKuska.GRATIS, TipoKuska.deLicencia(List.of()));
        assertEquals(TipoKuska.GRATIS, TipoKuska.deLicencia(null));
    }

    @Test
    @DisplayName("con kuska_plus -> PLUS")
    void conPlusEsPlus() {
        assertEquals(TipoKuska.PLUS, TipoKuska.deLicencia(List.of("recepcion", "kuska_plus")));
    }

    @Test
    @DisplayName("con kuska_pro -> PRO, aunque tambien traiga kuska_plus (manda el mayor alcance)")
    void conProEsPro() {
        assertEquals(TipoKuska.PRO, TipoKuska.deLicencia(List.of("kuska_plus", "kuska_pro")));
    }

    @Test
    @DisplayName("la clave se compara sin distincion de mayus/espacios")
    void claveToleraMayusYEspacios() {
        assertEquals(TipoKuska.PLUS, TipoKuska.deLicencia(List.of("  KUSKA_PLUS ")));
    }

    // ─── Capacidades (lo que habilita cada modo) ─────────────────────

    @Test
    @DisplayName("GRATIS: maquina unica y NODO, sin maquina central ni dispositivos ilimitados")
    void gratisNoHabilitaCentral() {
        assertTrue(TipoKuska.GRATIS.capacidades().isEmpty());
        assertFalse(TipoKuska.GRATIS.maquinaCentral());
        assertFalse(TipoKuska.GRATIS.maquinasIlimitadas());
    }

    @Test
    @DisplayName("PLUS: habilita maquina central, no los dispositivos ilimitados")
    void plusHabilitaCentral() {
        assertTrue(TipoKuska.PLUS.maquinaCentral());
        assertEquals(Set.of(TipoKuska.CAP_MODO_CENTRAL), TipoKuska.PLUS.capacidades());
        assertFalse(TipoKuska.PLUS.maquinasIlimitadas());
    }

    @Test
    @DisplayName("PRO: central + todos los modulos oficiales + dispositivos ilimitados (acumulativo)")
    void proAcumulaPlus() {
        assertTrue(TipoKuska.PRO.maquinaCentral());
        assertTrue(TipoKuska.PRO.tiene(TipoKuska.CAP_TODOS_MODULOS));
        assertTrue(TipoKuska.PRO.maquinasIlimitadas());
        // Acumulativo: PRO tiene todo lo de PLUS.
        assertTrue(TipoKuska.PRO.capacidades().containsAll(TipoKuska.PLUS.capacidades()));
    }

    // ─── Formas de pago admitidas ────────────────────────────────────

    @Test
    @DisplayName("PLUS es PERMANENTE y PRO es solo MENSUAL o ANUAL (§11.91)")
    void periodicidadesPorTipo() {
        assertTrue(TipoKuska.PLUS.admite("PERMANENTE"));
        assertFalse(TipoKuska.PLUS.admite("MENSUAL"));
        assertFalse(TipoKuska.PLUS.admite("ANUAL"));

        assertTrue(TipoKuska.PRO.admite("MENSUAL"));
        assertTrue(TipoKuska.PRO.admite("ANUAL"));
        assertFalse(TipoKuska.PRO.admite("PERMANENTE"));
    }

    // ─── Lectura defensiva ───────────────────────────────────────────

    @Test
    @DisplayName("un valor desconocido cae a GRATIS (fail-safe: nunca deja al cliente sin KUSKA)")
    void desconocidoEsGratis() {
        assertEquals(TipoKuska.GRATIS, TipoKuska.de(null));
        assertEquals(TipoKuska.GRATIS, TipoKuska.de(""));
        assertEquals(TipoKuska.GRATIS, TipoKuska.de("enterprise-plus"));
        assertEquals("GRATIS", TipoKuska.normalizar("cualquierCosa"));
    }

    @Test
    @DisplayName("deClaveCatalogo distingue los tiers de los modulos normales")
    void claveDeCatalogo() {
        assertEquals(TipoKuska.PLUS, TipoKuska.deClaveCatalogo("kuska_plus"));
        assertEquals(TipoKuska.PRO, TipoKuska.deClaveCatalogo(" KUSKA_PRO "));
        assertNull(TipoKuska.deClaveCatalogo("recepcion"));
        assertNull(TipoKuska.deClaveCatalogo(null));
        assertTrue(TipoKuska.esClaveTier("kuska_plus"));
        assertFalse(TipoKuska.esClaveTier("almacen"));
    }

    @Test
    @DisplayName("H-06: PERMANENTE se lee legacy pero NO se puede crear para PLUS")
    void permanenteSoloLecturaParaPlus() {
        assertTrue(TipoKuska.PLUS.admite("PERMANENTE"));      // legacy
        assertFalse(TipoKuska.PLUS.admiteAlta("PERMANENTE")); // alta prohibida
        assertTrue(TipoKuska.PLUS.admiteAlta("TRIENAL"));
        assertEquals(java.util.Set.of("TRIENAL"), TipoKuska.PLUS.periodicidadesAlta());
    }
}