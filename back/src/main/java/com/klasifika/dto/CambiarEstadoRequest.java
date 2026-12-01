package com.klasifika.dto;

/**
 * Estado al que se quiere pasar (RF18) y, solo con FINALIZADA, la casilla "Ocultar a clasificación
 * ata publicala" (spec 010, RF25). {@code ocultarClasificacion} es null si falta o no es un
 * booleano de verdad: lo lee {@code LectorCambioEstado} a mano.
 */
public record CambiarEstadoRequest(String estado, Boolean ocultarClasificacion) {
}
