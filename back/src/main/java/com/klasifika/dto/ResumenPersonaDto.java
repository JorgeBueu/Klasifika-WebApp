package com.klasifika.dto;

/** Resumen de una persona en la ficha de su equipo (RF10): puntos y pruebas hechas sobre el total. */
public record ResumenPersonaDto(Long participanteId, String nombre, int puntos, int bloquesHechos,
                                int totalBloques, int viasHechas, int totalVias) {
}
