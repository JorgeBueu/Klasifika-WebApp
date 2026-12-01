package com.klasifika.dto;

/**
 * El resultado de un integrante en una prueba: la clave de su nivel y sus puntos, o los dos null
 * si está "Sen rexistrar". Los puntos los pone el servidor desde PUNTUACION (RF12).
 */
public record IntegranteResultadoDto(Long participanteId, String nombre, String etiqueta, Integer puntos) {
}
