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

/** Equipo inscrito en una competición. Sus participantes se consultan con su repositorio. */
@Entity
@Table(name = "equipo")
public class Equipo {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "competicion_id", nullable = false)
    private Competicion competicion;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "categoria_id", nullable = false)
    private Categoria categoria;

    @Column(nullable = false, length = 50)
    private String nombre;

    /** Código vigente, sin guion (K7M4XQ). */
    @Column(nullable = false, length = 6)
    private String codigo;

    @Column(nullable = false)
    private boolean pagado = false;

    @Column(name = "fecha_pago")
    private Instant fechaPago;

    protected Equipo() {
        // requerido por JPA
    }

    public Equipo(Competicion competicion, Categoria categoria, String nombre, String codigo) {
        this.competicion = competicion;
        this.categoria = categoria;
        this.nombre = nombre;
        this.codigo = codigo;
    }

    public Long getId() { return id; }
    public Competicion getCompeticion() { return competicion; }
    public Categoria getCategoria() { return categoria; }
    public void setCategoria(Categoria categoria) { this.categoria = categoria; }
    public String getNombre() { return nombre; }
    public void setNombre(String nombre) { this.nombre = nombre; }
    public String getCodigo() { return codigo; }
    public boolean isPagado() { return pagado; }
    public Instant getFechaPago() { return fechaPago; }

    /** "Cambiar código" (RF41): el anterior deja de valer. No toca sesiones ni PIN. */
    public void cambiarCodigo(String nuevo) { this.codigo = nuevo; }
}
