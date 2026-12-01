package com.klasifika.config;

import com.klasifika.service.BorradoDatosService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Spec 012, B6 (RF6; D16, D40): dispara el borrado de los datos personales de las competiciones
 * vencidas, cada hora en punto (hora de Madrid) y al arrancar. El cierre siempre es a las 00:00 de
 * Madrid, así que la ejecución de las 00:00 lo borra al momento y la de la 01:00 lo reintenta si
 * falló. Si dos ejecuciones coinciden, el bloqueo de fila de {@code BorradoCompeticion} las hace
 * idempotentes (RF7). Se apaga con {@code klasifika.borrado-datos.programado=false} (los tests).
 */
@Component
@ConditionalOnProperty(name = "klasifika.borrado-datos.programado", havingValue = "true", matchIfMissing = true)
public class TareaBorradoDatos {

    private final BorradoDatosService borrado;

    public TareaBorradoDatos(BorradoDatosService borrado) {
        this.borrado = borrado;
    }

    @Scheduled(cron = "0 0 * * * *", zone = "Europe/Madrid")
    public void cadaHora() {
        borrado.ejecutarPendientes();
    }

    @EventListener(ApplicationReadyEvent.class)
    public void alArrancar() {
        borrado.ejecutarPendientes();
    }
}
