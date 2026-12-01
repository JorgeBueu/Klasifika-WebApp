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
import java.time.Duration;
import java.time.Instant;

/**
 * Persona de un equipo. La lógica del PIN (fallos, bloqueos, restablecimiento) vive aquí para
 * poder probarla sin Spring ni base de datos.
 */
@Entity
@Table(name = "participante")
public class Participante {

    /** 5 fallos seguidos bloquean el PIN (RF37). */
    public static final int MAX_FALLOS = 5;
    /** Duración de cada bloqueo temporal (RF37). */
    public static final Duration DURACION_BLOQUEO = Duration.ofMinutes(15);
    /** Al tercer bloqueo seguido, el bloqueo es definitivo (RF37). */
    public static final int MAX_BLOQUEOS = 3;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "equipo_id", nullable = false)
    private Equipo equipo;

    @Column(nullable = false, length = 50)
    private String nombre;

    @Enumerated(EnumType.STRING)
    @Column(name = "talla_camiseta", length = 3)
    private TallaCamiseta tallaCamiseta;

    /** SHA-256 de la sesión vigente; null = sin sesión. */
    @Column(name = "hash_token_sesion", length = 64)
    private String hashTokenSesion;

    /** BCrypt del PIN vigente (propio o temporal); null solo tras el borrado de datos (spec 012, D34). */
    @Column(name = "hash_pin", length = 100)
    private String hashPin;

    @Column(name = "pin_temporal", nullable = false)
    private boolean pinTemporal = false;

    @Column(name = "intentos_pin_fallidos", nullable = false)
    private short intentosPinFallidos = 0;

    @Column(name = "bloqueos_pin_seguidos", nullable = false)
    private short bloqueosPinSeguidos = 0;

    @Column(name = "fecha_bloqueo_pin")
    private Instant fechaBloqueoPin;

    @Column(name = "fecha_alta", nullable = false)
    private Instant fechaAlta;

    protected Participante() {
        // requerido por JPA
    }

    public Participante(Equipo equipo, String nombre, TallaCamiseta talla, String hashPin,
                        Instant fechaAlta) {
        this.equipo = equipo;
        this.nombre = nombre;
        this.tallaCamiseta = talla;
        this.hashPin = hashPin;
        this.fechaAlta = fechaAlta;
    }

    /**
     * Estado del PIN en el instante dado. Si había un bloqueo temporal ya vencido, vacía
     * fechaBloqueoPin (los contadores se conservan: el 3.er bloqueo seguido sigue contando).
     */
    public EstadoPin estadoPin(Instant ahora) {
        if (bloqueosPinSeguidos >= MAX_BLOQUEOS) {
            return EstadoPin.DEFINITIVO;
        }
        if (fechaBloqueoPin != null) {
            if (ahora.isBefore(finBloqueo())) {
                return EstadoPin.BLOQUEADO;
            }
            fechaBloqueoPin = null;
        }
        return EstadoPin.LIBRE;
    }

    /** Instante en que termina el bloqueo vigente (null si no hay). */
    public Instant finBloqueo() {
        return fechaBloqueoPin == null ? null : fechaBloqueoPin.plus(DURACION_BLOQUEO);
    }

    /** Un acierto pone a cero los dos contadores (RF37). */
    public void registrarAcierto() {
        intentosPinFallidos = 0;
        bloqueosPinSeguidos = 0;
        fechaBloqueoPin = null;
    }

    /**
     * Suma un fallo. LIBRE = solo PIN incorrecto; BLOQUEADO = este fallo era el 5.º y empieza
     * un bloqueo de 15 minutos; DEFINITIVO = era el 3.er bloqueo seguido.
     */
    public EstadoPin registrarFallo(Instant ahora) {
        intentosPinFallidos++;
        if (intentosPinFallidos < MAX_FALLOS) {
            return EstadoPin.LIBRE;
        }
        bloqueosPinSeguidos++;
        intentosPinFallidos = 0;
        fechaBloqueoPin = ahora;
        return bloqueosPinSeguidos >= MAX_BLOQUEOS ? EstadoPin.DEFINITIVO : EstadoPin.BLOQUEADO;
    }

    /** Restablecimiento por el organizador (RF40): PIN temporal, sin sesión y sin bloqueos. */
    public void restablecerPin(String hashTemporal) {
        this.hashPin = hashTemporal;
        this.pinTemporal = true;
        this.hashTokenSesion = null;
        this.intentosPinFallidos = 0;
        this.bloqueosPinSeguidos = 0;
        this.fechaBloqueoPin = null;
    }

    /** El participante elige su PIN definitivo (RF38). */
    public void fijarPinPropio(String hash) {
        this.hashPin = hash;
        this.pinTemporal = false;
    }

    /** Spec 012, RF3, D1, D10, D34: deja la fila anónima. Los resultados siguen apuntando a ella. */
    public void anonimizar(String nombreNeutro) {
        this.nombre = nombreNeutro;
        this.tallaCamiseta = null;
        this.hashTokenSesion = null;
        this.hashPin = null;
        this.pinTemporal = false;
        this.intentosPinFallidos = 0;
        this.bloqueosPinSeguidos = 0;
        this.fechaBloqueoPin = null;
    }

    /** Sustituye la sesión anterior: el otro móvil la pierde (RF20). */
    public void abrirSesion(String hashSesion) { this.hashTokenSesion = hashSesion; }

    public Long getId() { return id; }
    public Equipo getEquipo() { return equipo; }
    public String getNombre() { return nombre; }
    public void setNombre(String nombre) { this.nombre = nombre; }
    public TallaCamiseta getTallaCamiseta() { return tallaCamiseta; }
    public void setTallaCamiseta(TallaCamiseta tallaCamiseta) { this.tallaCamiseta = tallaCamiseta; }
    public String getHashTokenSesion() { return hashTokenSesion; }
    public String getHashPin() { return hashPin; }
    public boolean isPinTemporal() { return pinTemporal; }
    public short getIntentosPinFallidos() { return intentosPinFallidos; }
    public short getBloqueosPinSeguidos() { return bloqueosPinSeguidos; }
    public Instant getFechaBloqueoPin() { return fechaBloqueoPin; }
    public Instant getFechaAlta() { return fechaAlta; }
}
