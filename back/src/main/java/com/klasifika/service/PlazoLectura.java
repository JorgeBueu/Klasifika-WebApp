package com.klasifika.service;

import com.klasifika.entity.Competicion;
import com.klasifika.entity.EstadoCompeticion;
import com.klasifika.error.CodigoError;
import com.klasifika.error.NegocioException;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import org.springframework.http.HttpStatus;

/**
 * Spec 010, P1: el periodo de solo lectura de 15 días tras finalizar (RF17, D34, D57). Es una
 * clase pura, sin Spring ni base de datos y con el reloj como parámetro (como {@link CalendarioMadrid}),
 * así se prueba con instantes concretos. Los días se cuentan en el calendario de Madrid y no como
 * 15 x 24 horas: el cambio de hora y la medianoche en UTC salen solos.
 */
public final class PlazoLectura {

    private PlazoLectura() {
    }

    /**
     * Primer instante en que el acceso YA NO vale: las 00:00 (Europe/Madrid) del día que sigue al
     * día 15, contando desde la fecha local de fecha_fin. Finalizada el 12/06/2027 a las 21:00, el
     * acceso vale hasta el 27/06 a las 23:59:59 y el cierre es el 28/06 a las 00:00 de Madrid.
     */
    public static Instant cierre(Instant fechaFin) {
        LocalDate diaLocal = LocalDate.ofInstant(fechaFin, CalendarioMadrid.ZONA);
        return diaLocal.plusDays(16).atStartOfDay(CalendarioMadrid.ZONA).toInstant();
    }

    /** RF17, D57: FINALIZADA, con fecha_fin y antes del cierre. Sin fecha_fin no hay periodo. */
    public static boolean vigente(EstadoCompeticion estado, Instant fechaFin, Instant ahora) {
        return estado == EstadoCompeticion.FINALIZADA && fechaFin != null && ahora.isBefore(cierre(fechaFin));
    }

    /** SESION_FINALIZADA (401) si la competición está FINALIZADA y el periodo no está vigente. */
    public static void comprobarSesion(Competicion c, Clock reloj) {
        if (c.getEstado() == EstadoCompeticion.FINALIZADA
                && !vigente(c.getEstado(), c.getFechaFin(), reloj.instant())) {
            throw new NegocioException(HttpStatus.UNAUTHORIZED, CodigoError.SESION_FINALIZADA);
        }
    }
}
