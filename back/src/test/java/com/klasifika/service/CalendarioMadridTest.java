package com.klasifika.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

/** RF7: "hoy" es el día del calendario en Europe/Madrid, no el de UTC. */
class CalendarioMadridTest {

    private static LocalDate hoyA(String instante) {
        return CalendarioMadrid.hoy(Clock.fixed(Instant.parse(instante), ZoneOffset.UTC));
    }

    @Test
    void enInviernoMadridVaUnaHoraPorDelanteDeUtc() {
        // 23:59 en Madrid todavía es el 12/11
        assertThat(hoyA("2026-11-12T22:59:00Z")).isEqualTo(LocalDate.of(2026, 11, 12));
        // 00:30 en Madrid ya es el 13/11 (aunque en UTC sea aún el 12/11)
        assertThat(hoyA("2026-11-12T23:30:00Z")).isEqualTo(LocalDate.of(2026, 11, 13));
    }

    @Test
    void enVeranoMadridVaDosHorasPorDelanteDeUtc() {
        assertThat(hoyA("2027-06-12T22:30:00Z")).isEqualTo(LocalDate.of(2027, 6, 13));
    }
}
