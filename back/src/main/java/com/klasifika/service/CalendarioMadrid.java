package com.klasifika.service;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;

/**
 * "Hoy" para las reglas de la fecha del evento (RF7, RF8): el día del calendario en
 * Europe/Madrid según el reloj del servidor, no el de UTC ni el del dispositivo del organizador.
 * Se usa el Clock inyectado, así los tests pueden fijar el instante (por ejemplo, las 23:30 UTC
 * del 12/11/2026, que en Madrid ya es el 13/11).
 */
public final class CalendarioMadrid {

    public static final ZoneId ZONA = ZoneId.of("Europe/Madrid");

    private CalendarioMadrid() {
    }

    public static LocalDate hoy(Clock reloj) {
        return LocalDate.ofInstant(reloj.instant(), ZONA);
    }
}
