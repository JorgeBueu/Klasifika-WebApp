package com.klasifika.service;

import com.klasifika.entity.Competicion;

/**
 * Algo de la competición cambió o pasó a otro estado. Los servicios lo publican con
 * ApplicationEventPublisher y los canales en directo (el del organizador y el del participante) lo
 * escuchan después del commit, así que los servicios no saben nada de los canales.
 *
 * <ul>
 *   <li>CAMBIO (spec 009, D33): cambió la clasificación o la ficha de {@code equipoId} (el equipo
 *       afectado; el canal del participante lo usa para decidir qué avisos le tocan a cada uno).</li>
 *   <li>VISIBILIDAD (spec 010, P9): se encendió o apagó "Mostrar clasificación" en EN_CURSO.</li>
 *   <li>PUBLICADA: "Publicar clasificación" en FINALIZADA (D66).</li>
 *   <li>FINALIZADA (spec 009, D31): la competición acaba de finalizar.</li>
 *   <li>ELIMINADA (spec 011, P8): la competición se acaba de borrar; solo el canal público la usa,
 *       para cerrar sus conexiones sin enviar nada (D60).</li>
 * </ul>
 *
 * {@code oculta} es la foto de {@code clasificacion_oculta} dentro de la transacción que publica.
 * Es coherente porque todos los que publican tienen el bloqueo de la fila de COMPETICION.
 */
public record CambioCompeticion(Long competicionId, Long equipoId, boolean oculta, Tipo tipo) {

    public enum Tipo { CAMBIO, VISIBILIDAD, PUBLICADA, FINALIZADA, ELIMINADA }

    /** @param equipoId el equipo afectado por el cambio */
    public static CambioCompeticion cambio(Competicion c, Long equipoId) {
        return new CambioCompeticion(c.getId(), equipoId, c.isClasificacionOculta(), Tipo.CAMBIO);
    }

    public static CambioCompeticion visibilidad(Competicion c) {
        return new CambioCompeticion(c.getId(), null, c.isClasificacionOculta(), Tipo.VISIBILIDAD);
    }

    public static CambioCompeticion publicada(Competicion c) {
        return new CambioCompeticion(c.getId(), null, c.isClasificacionOculta(), Tipo.PUBLICADA);
    }

    public static CambioCompeticion finalizada(Competicion c) {
        return new CambioCompeticion(c.getId(), null, c.isClasificacionOculta(), Tipo.FINALIZADA);
    }

    /** La competición ya no existe: no hay objeto del que leer la visibilidad, así que {@code oculta} es false. */
    public static CambioCompeticion eliminada(Long competicionId) {
        return new CambioCompeticion(competicionId, null, false, Tipo.ELIMINADA);
    }
}
