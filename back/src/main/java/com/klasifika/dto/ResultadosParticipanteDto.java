package com.klasifika.dto;

import java.util.List;

/**
 * Todo lo que necesitan las pantallas "Bloques", "Vías" y "Puntos" del participante (RF19, RF21,
 * RF22): niveles de la competición con sus puntos, pruebas, resultados y puntos de cada integrante
 * y total del equipo. Los puntos los calcula siempre el servidor. {@code estadoCompeticion} (spec
 * 010, RF16) deja al cliente saber en cualquier lectura si la competición pasó a FINALIZADA.
 */
public record ResultadosParticipanteDto(int numIntentos, List<PuntuacionDto> niveles,
                                        List<PruebaCortaDto> bloques, List<PruebaCortaDto> vias,
                                        List<PuntosIntegranteDto> integrantes, int totalEquipo,
                                        String estadoCompeticion) {
}
