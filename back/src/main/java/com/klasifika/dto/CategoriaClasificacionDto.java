package com.klasifika.dto;

import java.util.List;

/** Una categoría de la clasificación con sus equipos ya ordenados; vacía si no tiene equipos (RF3). */
public record CategoriaClasificacionDto(Long categoriaId, String nombre, List<FilaClasificacionDto> equipos) {
}
