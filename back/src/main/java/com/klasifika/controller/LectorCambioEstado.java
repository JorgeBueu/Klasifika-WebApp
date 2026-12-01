package com.klasifika.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.klasifika.dto.CambiarEstadoRequest;
import com.klasifika.error.CodigoError;
import com.klasifika.error.NegocioException;
import org.springframework.http.HttpStatus;

/**
 * Lee a mano el cuerpo de "cambiar de estado" (spec 010, P8, D65), como {@link LectorConfiguracion}.
 * Con un record con {@code Boolean}, Jackson aceptaría "true" o 1 como verdadero y, con "si",
 * fallaría antes del servicio (PETICION_INVALIDA antes que TRANSICION_NO_PERMITIDA, en contra del
 * orden de la spec). Aquí solo un booleano JSON de verdad vale; cualquier otra cosa queda en null y
 * es el servicio quien la rechaza, después de comprobar la transición. Un cuerpo que no es un
 * objeto sigue siendo PETICION_INVALIDA.
 */
public final class LectorCambioEstado {

    private LectorCambioEstado() {
    }

    public static CambiarEstadoRequest leer(JsonNode cuerpo) {
        if (cuerpo == null || !cuerpo.isObject()) {
            throw new NegocioException(HttpStatus.BAD_REQUEST, CodigoError.PETICION_INVALIDA);
        }
        JsonNode estado = cuerpo.get("estado");
        JsonNode ocultar = cuerpo.get("ocultarClasificacion");
        return new CambiarEstadoRequest(
                estado != null && estado.isTextual() ? estado.textValue() : null,
                ocultar != null && ocultar.isBoolean() ? ocultar.booleanValue() : null);
    }
}
