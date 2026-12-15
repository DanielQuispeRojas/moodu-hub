package com.idastasoft.licencias.service;

import com.idastasoft.licencias.model.CapaModulo;
import com.idastasoft.licencias.model.ClasificacionModulo;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** REQ-HUB-CAT-03: clasificación del catálogo con parseo tolerante y fail-open. */
class ClasificacionCatalogoTest {

    @Test
    void capasAceptanMayusculasMinusculasGuionesYEspacios() {
        assertEquals(CapaModulo.ADMINISTRACION, CapaModulo.parse("administracion"));
        assertEquals(CapaModulo.ADMINISTRACION, CapaModulo.parse(" ADMINISTRACIÓN ".replace("Ó", "O")));
        assertEquals(CapaModulo.OPERACION, CapaModulo.parse("operacion"));
        assertEquals(CapaModulo.CONTABILIDAD, CapaModulo.parse("CONTABILIDAD"));
    }

    @Test
    void capaInvalidaDaMotivoConLista() {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> CapaModulo.parse("FINANZAS_ASSISTANT"));
        assertTrue(e.getMessage().contains("FINANZAS"));
        assertTrue(e.getMessage().contains("CONTABILIDAD"));
    }

    @Test
    void capaVaciaEsLegacySinClasificar() {
        assertNull(CapaModulo.parse(null));
        assertNull(CapaModulo.parse(""));
        assertNull(CapaModulo.parse("   "));
        assertNull(ClasificacionModulo.parse(null));
        assertNull(ClasificacionModulo.parse(""));
    }

    @Test
    void clasificacionAceptaLasTresYRechazaOtras() {
        assertEquals(ClasificacionModulo.VERTICAL, ClasificacionModulo.parse("vertical"));
        assertEquals(ClasificacionModulo.TRANSVERSAL, ClasificacionModulo.parse("TRANSVERSAL"));
        assertEquals(ClasificacionModulo.SISTEMA, ClasificacionModulo.parse("sistema"));
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> ClasificacionModulo.parse("HORIZONTAL"));
        assertTrue(e.getMessage().contains("VERTICAL"));
        assertTrue(e.getMessage().contains("TRANSVERSAL"));
    }

    @Test
    void descripcionesAyudanAlPanel() {
        assertTrue(CapaModulo.OPERACION.descripcion().contains("mercadería"));
        assertTrue(ClasificacionModulo.TRANSVERSAL.descripcion().contains("cualquier industria"));
        assertTrue(CapaModulo.opciones().contains("CAJA"));
    }
}
