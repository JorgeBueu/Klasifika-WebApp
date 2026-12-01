package com.klasifika.dto;

/** Respuesta del interruptor y de "Publicar clasificación" (spec 010, RF22): estado y visibilidad actuales. */
public record VisibilidadDto(String estadoCompeticion, boolean clasificacionOculta) {
}
