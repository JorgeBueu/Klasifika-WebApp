package com.klasifika.dto;

import java.util.Map;

/**
 * Cuerpo de los tres guardados de la configuración (PUT /borrador, PUT /configuracion y
 * POST /abrir-inscripcion). Lo construye LectorConfiguracion a partir del JSON: un campo con un
 * tipo inesperado llega como null y el validador le pone el código de su dato. La fecha va como
 * texto (AAAA-MM-DD) y se interpreta en el servicio. {@code numIntentos} y {@code numZonas} (1 a 5) dicen cuántos niveles de cada tipo
 * hay (spec 004). {@code puntos}: etiqueta del nivel -> puntos
 * (un valor puede ser null si no era un entero). {@code version} es la que el cliente cargó.
 */
public record ConfiguracionRequest(String nombre, String fechaEvento, Integer personasPorEquipo,
                                   Integer numBloques, Integer numVias, Integer numIntentos,
                                   Integer numZonas, Map<String, Integer> puntos, long version) {
}
