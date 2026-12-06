package com.idastasoft.licencias.model;

import java.util.Arrays;
import java.util.Locale;
import java.util.stream.Collectors;

/**
 * Capa (tier operativo) a la que pertenece un módulo del catálogo (REQ-HUB-CAT-03).
 *
 * <p>Los mismos seis valores que declaran los manifests del core
 * ({@code info.json} → {@code capa}). No es el tier comercial de KUSKA
 * (GRATIS/PLUS/PRO, {@link TipoKuska}): es el nivel de decisión del sistema.
 * Un módulo de OPERACION mueve mercadería; uno de CONTABILIDAD registra.</p>
 *
 * <p>{@code null} en BD = módulo legacy sin clasificar: se muestra así y
 * sigue funcionando (fail-open, sin migración destructiva).</p>
 */
public enum CapaModulo {

    OPERACION("Operación: produce o mueve mercadería (ej. almacén, recepción)"),
    ADMINISTRACION("Administración: decide catálogo, compras y orquesta el sistema"),
    FINANZAS("Finanzas: presupuestos y planeamiento"),
    CAJA("Caja/tesorería: fuente de verdad del efectivo y desembolsos"),
    COMERCIO("Comercio: precio final, promociones y venta"),
    CONTABILIDAD("Contabilidad: registros documentales y legalidad");

    private final String descripcion;

    CapaModulo(String descripcion) {
        this.descripcion = descripcion;
    }

    public String descripcion() {
        return descripcion;
    }

    /** Valores válidos para el mensaje de error y para los `<select>` del panel. */
    public static String opciones() {
        return Arrays.stream(values()).map(Enum::name).collect(Collectors.joining(", "));
    }

    /**
     * Parseo tolerante: mayúsculas, espacios y guiones se normalizan. Vacío
     * (o {@code null}) significa "sin clasificar" en un módulo legacy.
     *
     * @throws IllegalArgumentException con la lista de capas válidas
     */
    public static CapaModulo parse(Object valor) {
        if (valor == null) return null;
        String s = String.valueOf(valor).trim().toUpperCase(Locale.ROOT)
                .replace(' ', '_').replace('-', '_');
        if (s.isEmpty()) return null;
        try {
            return valueOf(s);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Capa invalida: use una de " + opciones() + ".");
        }
    }
}
