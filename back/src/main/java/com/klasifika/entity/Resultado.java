package com.klasifika.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;

/**
 * Nivel alcanzado por un participante en una prueba (spec 005). Guarda el NIVEL (una fila de
 * PUNTUACION), nunca los puntos: se calculan siempre desde la puntuación de la competición.
 * Hay como máximo un resultado por participante y prueba (restricción única de la base de datos).
 */
@Entity
@Table(name = "resultado")
public class Resultado {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "participante_id", nullable = false)
    private Participante participante;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "prueba_id", nullable = false)
    private Prueba prueba;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "puntuacion_id", nullable = false)
    private Puntuacion puntuacion;

    /** Quien lo registró (monitor u organizador); null = el propio participante. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "registrado_por_usuario_id")
    private Usuario registradoPor;

    /** Fecha del último cambio. */
    @Column(name = "fecha_registro", nullable = false)
    private Instant fechaRegistro;

    protected Resultado() {
        // requerido por JPA
    }

    public Resultado(Participante participante, Prueba prueba, Puntuacion puntuacion,
                     Usuario registradoPor, Instant fechaRegistro) {
        this.participante = participante;
        this.prueba = prueba;
        this.puntuacion = puntuacion;
        this.registradoPor = registradoPor;
        this.fechaRegistro = fechaRegistro;
    }

    /** Sustituye el nivel (RF13): cambian también el autor y la fecha del último cambio. */
    public void cambiar(Puntuacion puntuacion, Usuario registradoPor, Instant fechaRegistro) {
        this.puntuacion = puntuacion;
        this.registradoPor = registradoPor;
        this.fechaRegistro = fechaRegistro;
    }

    public Long getId() { return id; }
    public Participante getParticipante() { return participante; }
    public Prueba getPrueba() { return prueba; }
    public Puntuacion getPuntuacion() { return puntuacion; }
    public Usuario getRegistradoPor() { return registradoPor; }
    public Instant getFechaRegistro() { return fechaRegistro; }
}
