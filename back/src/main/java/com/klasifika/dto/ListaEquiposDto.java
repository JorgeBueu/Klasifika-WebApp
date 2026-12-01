package com.klasifika.dto;

import java.util.List;

public record ListaEquiposDto(Long competicionId, String competicionNombre, String estado,
                              int personasPorEquipo, int totalEquipos,
                              List<CategoriaDto> categorias, List<EquipoDto> equipos) {
}
