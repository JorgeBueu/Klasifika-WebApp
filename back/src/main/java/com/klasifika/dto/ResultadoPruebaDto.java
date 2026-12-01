package com.klasifika.dto;

/** Resultado de una persona en una prueba: el nivel (su clave) y los puntos calculados de ese nivel. */
public record ResultadoPruebaDto(Long pruebaId, String etiqueta, int puntos) {
}
