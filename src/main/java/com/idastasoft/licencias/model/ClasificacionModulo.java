package com.idastasoft.licencias.model;

import java.util.Arrays;
import java.util.Locale;
import java.util.stream.Collectors;

/**
 * Clasificación comercial del módulo (REQ-HUB-CAT-03).
 *
 * <p><b>VERTICAL</b>: resuelve una industria (taller, restaurante, ganadería).
 * <b>TRANSVERSAL</b>: sirve a cualquier vertical (caja, contabilidad, stock).
 * <b>SISTEMA</b>: amplía el alcance del ERP, no una industria (KUSKA Plus/Pro).</p>
 *
 * <p>Es dato del catálogo, no un permiso: la habilitación real la decide la
 * licencia en el core. {@code null} = módulo legacy sin clasificar.</p>
 */
public enum ClasificacionModulo {

    VERTICAL("Vertical: una industria concreta"),
    TRANSVERSAL("Transversal: sirve a cualquier industria"),
    SISTEMA("Sistema: amplía el alcance de KUSKA");

    private final String descripcion;

    ClasificacionModulo(String descripcion) {
        this.descripcion = descripcion;
    }

    public String descripcion() {
        return descripcion;
    }

    public static String opciones() {
        return Arrays.stream(values()).map(Enum::name).collect(Collectors.joining(", "));
    }

    public static ClasificacionModulo parse(Object valor) {
        if (valor == null) return null;
        String s = String.valueOf(valor).trim().toUpperCase(Locale.ROOT)
                .replace(' ', '_').replace('-', '_');
        if (s.isEmpty()) return null;
        try {
            return valueOf(s);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Clasificacion invalida: use una de " + opciones() + ".");
        }
    }
}
