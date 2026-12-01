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

@Entity
@Table(name = "categoria")
public class Categoria {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "competicion_id", nullable = false)
    private Competicion competicion;

    @Column(nullable = false, length = 50)
    private String nombre;

    protected Categoria() {
        // requerido por JPA
    }

    public Categoria(Competicion competicion, String nombre) {
        this.competicion = competicion;
        this.nombre = nombre;
    }

    public Long getId() { return id; }
    public Competicion getCompeticion() { return competicion; }
    public String getNombre() { return nombre; }
    public void setNombre(String nombre) { this.nombre = nombre; }
}
