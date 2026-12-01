package com.klasifika.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;

import com.klasifika.service.BorradoDatosService;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;

/**
 * Spec 012, T2 (RF6; D16, D40): la tarea del borrado se dispara cada hora en punto (hora de Madrid)
 * y al arrancar, y las dos veces hace lo mismo. Se crea a mano, sin Spring: no depende de la
 * propiedad que la apaga en los tests.
 */
class TareaBorradoDatosTest {

    @Test
    void cadaHoraLlamaUnaVezAEjecutarPendientes() {
        BorradoDatosService servicio = mock(BorradoDatosService.class);

        new TareaBorradoDatos(servicio).cadaHora();

        verify(servicio, times(1)).ejecutarPendientes();
        verifyNoMoreInteractions(servicio);
    }

    @Test
    void alArrancarLlamaUnaVezAEjecutarPendientes() {
        BorradoDatosService servicio = mock(BorradoDatosService.class);

        new TareaBorradoDatos(servicio).alArrancar();

        verify(servicio, times(1)).ejecutarPendientes();
        verifyNoMoreInteractions(servicio);
    }

    @Test
    void elCronEsCadaHoraEnPuntoEnHoraDeMadrid() throws Exception {
        Scheduled programada = TareaBorradoDatos.class.getMethod("cadaHora").getAnnotation(Scheduled.class);

        assertThat(programada).isNotNull();
        assertThat(programada.cron()).isEqualTo("0 0 * * * *");
        assertThat(programada.zone()).isEqualTo("Europe/Madrid");
    }

    @Test
    void alArrancarEscuchaElEventoDeAplicacionLista() throws Exception {
        EventListener escucha = TareaBorradoDatos.class.getMethod("alArrancar").getAnnotation(EventListener.class);

        assertThat(escucha).isNotNull();
        assertThat(escucha.value()).containsExactly(ApplicationReadyEvent.class);
    }

    @Test
    void sePuedeApagarConLaPropiedadYPorDefectoEstaEncendida() {
        ConditionalOnProperty condicion = TareaBorradoDatos.class.getAnnotation(ConditionalOnProperty.class);

        assertThat(condicion).isNotNull();
        assertThat(condicion.name()).containsExactly("klasifika.borrado-datos.programado");
        assertThat(condicion.havingValue()).isEqualTo("true");
        assertThat(condicion.matchIfMissing()).isTrue();
    }
}
