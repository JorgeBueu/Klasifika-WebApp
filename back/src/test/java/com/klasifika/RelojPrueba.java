package com.klasifika;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

/**
 * Reloj de prueba (D10): el tiempo solo pasa cuando el test llama a avanzar(), así que
 * "pasan 15 minutos" no necesita ningún sleep. Los IT que lo necesitan importan {@link Config}.
 */
public class RelojPrueba extends Clock {

    private Instant ahora = Instant.now().truncatedTo(ChronoUnit.SECONDS);

    public synchronized void avanzar(Duration duracion) {
        ahora = ahora.plus(duracion);
    }

    /** Pone el reloj en un instante concreto (por ejemplo, para probar el cambio de día en Madrid). */
    public synchronized void fijar(Instant instante) {
        ahora = instante;
    }

    @Override
    public synchronized Instant instant() {
        return ahora;
    }

    @Override
    public ZoneId getZone() {
        return ZoneOffset.UTC;
    }

    @Override
    public Clock withZone(ZoneId zone) {
        return this;
    }

    /** Sustituye al reloj real de RelojConfig (por eso @Primary) en los contextos que lo importan. */
    @TestConfiguration
    public static class Config {

        @Bean
        @Primary
        RelojPrueba relojPrueba() {
            return new RelojPrueba();
        }
    }
}
