package com.klasifika.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.sql.SQLException;
import java.util.concurrent.atomic.AtomicInteger;
import org.hibernate.exception.ConstraintViolationException;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

/** D2: se repite la operación entera solo si el choque es con el índice del código. */
class ReintentoCodigoEquipoTest {

    private final ReintentoCodigoEquipo reintento = new ReintentoCodigoEquipo();

    private static DataIntegrityViolationException choque(String restriccion) {
        return new DataIntegrityViolationException("choque", new ConstraintViolationException(
                "choque", new SQLException("duplicado"), restriccion));
    }

    @Test
    void reintentaAnteElIndiceDelCodigoYDevuelveElSegundoResultado() {
        AtomicInteger llamadas = new AtomicInteger();
        String resultado = reintento.ejecutar(() -> {
            if (llamadas.incrementAndGet() == 1) {
                throw choque("uk_equipo_codigo");
            }
            return "ok";
        });
        assertThat(resultado).isEqualTo("ok");
        assertThat(llamadas).hasValue(2);
    }

    @Test
    void noReintentaAnteOtraRestriccion() {
        AtomicInteger llamadas = new AtomicInteger();
        assertThrows(DataIntegrityViolationException.class, () -> reintento.ejecutar(() -> {
            llamadas.incrementAndGet();
            throw choque("uk_equipo_competicion_nombre");
        }));
        assertThat(llamadas).hasValue(1);
    }

    @Test
    void noReintentaAnteOtraExcepcion() {
        AtomicInteger llamadas = new AtomicInteger();
        assertThrows(IllegalStateException.class, () -> reintento.ejecutar(() -> {
            llamadas.incrementAndGet();
            throw new IllegalStateException("otra cosa");
        }));
        assertThat(llamadas).hasValue(1);
    }

    @Test
    void tras3FallosRelanzaElError() {
        AtomicInteger llamadas = new AtomicInteger();
        assertThrows(DataIntegrityViolationException.class, () -> reintento.ejecutar(() -> {
            llamadas.incrementAndGet();
            throw choque("uk_equipo_codigo");
        }));
        assertThat(llamadas).hasValue(3);
    }
}
