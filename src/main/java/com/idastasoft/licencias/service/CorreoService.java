package com.idastasoft.licencias.service;

/**
 * Correo saliente del Hub. Implementacion real por SMTP configurable; los tests
 * usan un stub, asi que ninguna prueba depende de un servidor de correo.
 */
public interface CorreoService {

    /**
     * @param correo destino (ya normalizado)
     * @param codigo codigo en texto plano, solo para el cuerpo del correo
     * @param tipo   {@code RECUPERACION} o {@code BAJA}
     * @return {@code true} si el mensaje se entrego al servidor saliente
     */
    boolean enviarCodigo(String correo, String codigo, String tipo);
}
