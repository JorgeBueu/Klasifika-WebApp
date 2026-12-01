package com.klasifika.dto;

import java.util.List;

/** Clasificación de una competición (spec 009, RF3): su estado y una lista por categoría, en el orden de la configuración. */
public record ClasificacionDto(String estadoCompeticion, List<CategoriaClasificacionDto> categorias) {
}
