package com.klasifika.dto;

/**
 * Un equipo (en individual, una persona) en la clasificación del participante (spec 010, D5, D15):
 * solo id, nombre, posición, empate y puntos. Sin integrantes ni "sin nadie dentro".
 */
public record FilaParticipanteDto(Long equipoId, String nombre, int posicion, boolean empate, int puntos) {
}
