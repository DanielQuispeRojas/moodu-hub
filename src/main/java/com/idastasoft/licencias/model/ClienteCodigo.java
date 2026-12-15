package com.idastasoft.licencias.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/**
 * Codigo de un solo uso para la cuenta cliente del Hub.
 *
 * <p>Dos propositos: {@link #TIPO_RECUPERACION} (reset de clave) y
 * {@link #TIPO_BAJA} (confirmacion de baja de cuenta). El codigo en texto plano
 * SOLO viaja por correo: aqui se guarda el hash BCrypt, con caducidad y
 * contador de intentos (REQ-HUB-RECUP-02, REQ-HUB-BAJA-01).</p>
 */
@Entity
@Table(name = "cliente_codigo")
public class ClienteCodigo {

    public static final String TIPO_RECUPERACION = "RECUPERACION";
    public static final String TIPO_BAJA = "BAJA";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String correo;

    @Column(nullable = false)
    private String tipo;

    @Column(nullable = false)
    private String hash;

    @Column(nullable = false)
    private LocalDateTime expira;

    @Column(nullable = false)
    private int intentos;

    @Column(nullable = false)
    private boolean usado;

    @Column(nullable = false)
    private LocalDateTime fechaCreacion = LocalDateTime.now();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getCorreo() { return correo; }
    public void setCorreo(String correo) { this.correo = correo; }
    public String getTipo() { return tipo; }
    public void setTipo(String tipo) { this.tipo = tipo; }
    public String getHash() { return hash; }
    public void setHash(String hash) { this.hash = hash; }
    public LocalDateTime getExpira() { return expira; }
    public void setExpira(LocalDateTime expira) { this.expira = expira; }
    public int getIntentos() { return intentos; }
    public void setIntentos(int intentos) { this.intentos = intentos; }
    public boolean isUsado() { return usado; }
    public void setUsado(boolean usado) { this.usado = usado; }
    public LocalDateTime getFechaCreacion() { return fechaCreacion; }
    public void setFechaCreacion(LocalDateTime fechaCreacion) { this.fechaCreacion = fechaCreacion; }
}
