package com.klasifika.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.util.Optional;

@Entity
@Table(name = "puntuacion")
public class Puntuacion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "competicion_id", nullable = false)
    private Competicion competicion;

    @Enumerated(EnumType.STRING)
    @Column(name = "tipo_prueba", nullable = false, length = 10)
    private TipoPrueba tipoPrueba;

    // Clave de un NivelPuntuacion (identidad del nivel, D1 de la 004; por ejemplo BLOQUE_INTENTO_1)
    @Column(nullable = false, length = 30)
    private String etiqueta;

    @Column(nullable = false)
    private int puntos;

    @Column(nullable = false)
    private short orden;

    protected Puntuacion() {
        // requerido por JPA
    }

    public Puntuacion(Competicion competicion, NivelPuntuacion nivel, int puntos, int orden) {
        this.competicion = competicion;
        this.tipoPrueba = nivel.getTipo();
        this.etiqueta = nivel.name();
        this.puntos = puntos;
        this.orden = (short) orden;
    }

    public Long getId() { return id; }
    public Competicion getCompeticion() { return competicion; }
    public TipoPrueba getTipoPrueba() { return tipoPrueba; }
    public String getEtiqueta() { return etiqueta; }
    public int getPuntos() { return puntos; }
    public void setPuntos(int puntos) { this.puntos = puntos; }
    public short getOrden() { return orden; }
    public void setOrden(int orden) { this.orden = (short) orden; }

    /** El nivel de esta fila, o vacío si la etiqueta no es ninguna de las 11 claves. */
    public Optional<NivelPuntuacion> getNivel() { return NivelPuntuacion.desde(etiqueta); }
}
