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

@Entity
@Table(name = "prueba")
public class Prueba {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "competicion_id", nullable = false)
    private Competicion competicion;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private TipoPrueba tipo;

    @Column(nullable = false)
    private int numero;

    // Monitor de la vía (opcional, como máximo uno; los bloques nunca tienen). Lo asigna el organizador (spec 005).
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "monitor_id")
    private Usuario monitor;

    protected Prueba() {
        // requerido por JPA
    }

    public Prueba(Competicion competicion, TipoPrueba tipo, int numero) {
        this.competicion = competicion;
        this.tipo = tipo;
        this.numero = numero;
    }

    public Long getId() { return id; }
    public Competicion getCompeticion() { return competicion; }
    public TipoPrueba getTipo() { return tipo; }
    public int getNumero() { return numero; }
    public Usuario getMonitor() { return monitor; }
    public void setMonitor(Usuario monitor) { this.monitor = monitor; }
}
