package com.klasifika.dto;

import java.util.List;

/**
 * Una competición EN_CURSO con las vías que el monitor tiene asignadas en ella (RF24).
 * {@code individual} (personasPorEquipo == 1) permite a la pantalla del monitor hablar de
 * "persoa" y no de "equipo" (spec 004).
 */
public record CompeticionMonitorDto(Long id, String nombre, boolean individual, List<ViaDto> vias) {

    /** Una vía del monitor: su id y su número (V1, V4...). */
    public record ViaDto(Long pruebaId, int numero) {
    }
}
