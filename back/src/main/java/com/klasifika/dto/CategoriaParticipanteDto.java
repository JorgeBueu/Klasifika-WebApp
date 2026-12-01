package com.klasifika.dto;

import java.util.List;

/** Una categoría de la clasificación del participante, con sus equipos ya ordenados (spec 010, RF4). */
public record CategoriaParticipanteDto(Long categoriaId, String nombre, List<FilaParticipanteDto> equipos) {
}
