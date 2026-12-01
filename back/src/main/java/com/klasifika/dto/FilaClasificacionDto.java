package com.klasifika.dto;

import java.util.List;

/**
 * Un equipo (en individual, una inscripción) en la clasificación (RF3, D36). {@code sinNadieDentro}
 * es explícito: el cliente no lo deduce de la lista de integrantes. Los puntos los calcula el
 * servidor desde PUNTUACION, nunca se guardan.
 */
public record FilaClasificacionDto(Long equipoId, String nombre, int posicion, boolean empate,
                                   boolean sinNadieDentro, List<IntegranteDto> integrantes, int puntos) {
}
