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
import com.klasifika.service.CodigoPublico;
import java.time.Instant;
import java.time.LocalDate;

/**
 * Sin colecciones @OneToMany: categorías, pruebas y puntuaciones se consultan con sus
 * repositorios (más explícito y sin cargas perezosas sorpresa).
 */
@Entity
@Table(name = "competicion")
public class Competicion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "organizacion_id", nullable = false)
    private Organizacion organizacion;

    @Column(nullable = false, length = 100)
    private String nombre;

    @Column(name = "fecha_evento", nullable = false)
    private LocalDate fechaEvento;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private EstadoCompeticion estado = EstadoCompeticion.BORRADOR;

    @Column(name = "personas_por_equipo", nullable = false)
    private short personasPorEquipo = 2;

    @Column(name = "clasificacion_oculta", nullable = false)
    private boolean clasificacionOculta = false;

    @Column(name = "fecha_inicio")
    private Instant fechaInicio;

    @Column(name = "fecha_fin")
    private Instant fechaFin;

    // Versión de la configuración (RF20). Columna normal, no @Version de JPA: se sube a mano con
    // incrementarVersion() en cada guardado y cambio de estado (D1), también cuando lo único que
    // cambia está en otras tablas (puntos, pruebas) o no cambia nada.
    @Column(nullable = false)
    private int version;

    // Spec 011, RF1 (D35, D38): código de la dirección pública. Se asigna al crear la entidad y no
    // cambia nunca (sin setter, y updatable = false por si alguien lo intentara con reflexión).
    @Column(name = "codigo_publico", nullable = false, updatable = false, length = CodigoPublico.LONGITUD)
    private String codigoPublico;

    // Spec 012, D23: cuándo se borraron los datos personales; vacío = sin borrar. Solo en FINALIZADA.
    @Column(name = "fecha_borrado_datos")
    private Instant fechaBorradoDatos;

    protected Competicion() {
        // requerido por JPA
    }

    public Competicion(Organizacion organizacion, String nombre, LocalDate fechaEvento) {
        this.organizacion = organizacion;
        this.nombre = nombre;
        this.fechaEvento = fechaEvento;
        this.codigoPublico = CodigoPublico.nuevo();
    }

    public Long getId() { return id; }
    public Organizacion getOrganizacion() { return organizacion; }
    public String getNombre() { return nombre; }
    public void setNombre(String nombre) { this.nombre = nombre; }
    public LocalDate getFechaEvento() { return fechaEvento; }
    public void setFechaEvento(LocalDate fechaEvento) { this.fechaEvento = fechaEvento; }
    public EstadoCompeticion getEstado() { return estado; }
    public void setEstado(EstadoCompeticion estado) { this.estado = estado; }
    public short getPersonasPorEquipo() { return personasPorEquipo; }
    public void setPersonasPorEquipo(short personasPorEquipo) { this.personasPorEquipo = personasPorEquipo; }
    public boolean isClasificacionOculta() { return clasificacionOculta; }
    public void setClasificacionOculta(boolean clasificacionOculta) { this.clasificacionOculta = clasificacionOculta; }
    public Instant getFechaInicio() { return fechaInicio; }
    public void setFechaInicio(Instant fechaInicio) { this.fechaInicio = fechaInicio; }
    public Instant getFechaFin() { return fechaFin; }
    public void setFechaFin(Instant fechaFin) { this.fechaFin = fechaFin; }
    public String getCodigoPublico() { return codigoPublico; }
    public Instant getFechaBorradoDatos() { return fechaBorradoDatos; }
    public int getVersion() { return version; }

    /**
     * Spec 012, RF8: anota el borrado de los datos personales. No sube la versión: no es
     * configuración y en FINALIZADA la versión ya no se usa.
     */
    public void registrarBorradoDatos(Instant cuando) { this.fechaBorradoDatos = cuando; }
    public void incrementarVersion() { version++; }
}
