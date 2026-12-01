package com.klasifika.dto;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * {@code version}: la que el cliente devuelve al guardar la configuración (RF20).
 * {@code ligazonPublica}: el código y el plazo de la dirección pública (spec 011, RF2); este DTO solo
 * lo recibe el organizador de la competición.
 * {@code borradoDatos}: los plazos del borrado de los datos personales (spec 012, RF11).
 */
public record CompeticionDetalleDto(Long id, String nombre, LocalDate fechaEvento, String estado,
                                    int personasPorEquipo, boolean clasificacionOculta,
                                    Instant fechaInicio, Instant fechaFin,
                                    int numBloques, int numVias,
                                    int numIntentos, int numZonas,
                                    List<CategoriaDto> categorias,
                                    List<PuntuacionDto> puntuaciones,
                                    int version, boolean hayInscripciones,
                                    LigazonPublicaDto ligazonPublica,
                                    BorradoDatosDto borradoDatos) {
}
