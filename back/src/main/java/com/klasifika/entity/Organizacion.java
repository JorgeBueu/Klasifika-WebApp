package com.klasifika.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "organizacion")
public class Organizacion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 100)
    private String nombre;

    // La rellena la base de datos (DEFAULT now()); no se inserta desde Java
    @Column(name = "fecha_creacion", nullable = false, insertable = false, updatable = false)
    private Instant fechaCreacion;

    protected Organizacion() {
        // requerido por JPA
    }

    public Organizacion(String nombre) {
        this.nombre = nombre;
    }

    public Long getId() { return id; }
    public String getNombre() { return nombre; }
    public void setNombre(String nombre) { this.nombre = nombre; }
    public Instant getFechaCreacion() { return fechaCreacion; }
}
