package com.klasifika.service;

import com.klasifika.entity.EstadoCompeticion;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;

/**
 * Spec 012, B1: los plazos del borrado de datos personales. Clase pura, sin Spring ni base de datos
 * y con el reloj como parámetro (como {@link PlazoLectura}). El cierre sale siempre de
 * {@link PlazoLectura#cierre}: el borrado, la sesión de solo lectura y la dirección pública usan el
 * mismo instante (D3, D15).
 */
public final class PlazoBorrado {

    /** D27: pasado este margen desde el cierre sin borrado, está atrasado. */
    public static final Duration MARGEN_ATRASO = Duration.ofHours(1);

    /** Días tras la fecha del evento desde los que se avisa de una competición sin finalizar (D33). */
    private static final int DIAS_SIN_FINALIZAR = 16;

    private PlazoBorrado() {
    }

    /**
     * RF1, RF2, D15, D20: FINALIZADA, sin borrado registrado, y con fecha_fin vacía o con el cierre
     * ya alcanzado (ahora >= cierre).
     */
    public static boolean toca(EstadoCompeticion estado, Instant fechaFin, Instant fechaBorrado, Instant ahora) {
        if (estado != EstadoCompeticion.FINALIZADA || fechaBorrado != null) {
            return false;
        }
        return fechaFin == null || !ahora.isBefore(PlazoLectura.cierre(fechaFin));
    }

    /** D31: último día del plazo en Madrid (el día anterior al cierre); null si fechaFin es null. */
    public static LocalDate ultimoDia(Instant fechaFin) {
        if (fechaFin == null) {
            return null;
        }
        return diaEnMadrid(PlazoLectura.cierre(fechaFin)).minusDays(1);
    }

    /** RF19, D27, D43: FINALIZADA, con fecha_fin, sin borrado y ahora > cierre + 1 h. Sin fecha_fin, nunca. */
    public static boolean atrasado(EstadoCompeticion estado, Instant fechaFin, Instant fechaBorrado, Instant ahora) {
        if (estado != EstadoCompeticion.FINALIZADA || fechaFin == null || fechaBorrado != null) {
            return false;
        }
        return ahora.isAfter(PlazoLectura.cierre(fechaFin).plus(MARGEN_ATRASO));
    }

    /** RF13, D33: INSCRIPCION_ABIERTA o EN_CURSO y ahora >= 00:00 (Madrid) de fechaEvento + 16 días. */
    public static boolean sinFinalizar(EstadoCompeticion estado, LocalDate fechaEvento, Instant ahora) {
        if (estado != EstadoCompeticion.INSCRIPCION_ABIERTA && estado != EstadoCompeticion.EN_CURSO) {
            return false;
        }
        Instant desde = fechaEvento.plusDays(DIAS_SIN_FINALIZAR).atStartOfDay(CalendarioMadrid.ZONA).toInstant();
        return !ahora.isBefore(desde);
    }

    /** Día de Madrid de un instante (para el «Datos persoais eliminados o …», D31). */
    public static LocalDate diaEnMadrid(Instant instante) {
        return LocalDate.ofInstant(instante, CalendarioMadrid.ZONA);
    }
}
