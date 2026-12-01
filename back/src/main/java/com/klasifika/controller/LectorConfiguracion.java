package com.klasifika.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.klasifika.dto.ConfiguracionRequest;
import com.klasifika.error.CodigoError;
import com.klasifika.error.NegocioException;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.http.HttpStatus;

/**
 * Lee el cuerpo de los tres guardados de la configuración a mano (D3). Con un record tipado,
 * Jackson falla en el primer campo con un tipo malo y se perdería el resto de los errores; aquí
 * un campo con un tipo inesperado se lee como "ausente" (null) y el validador le pone el código
 * de su dato. Solo se rechaza la petición entera (PETICION_INVALIDA, sin tocar la base de datos)
 * si el cuerpo no es un objeto o la versión falta o no es un número entero.
 */
public final class LectorConfiguracion {

    private LectorConfiguracion() {
    }

    public static ConfiguracionRequest leer(JsonNode cuerpo) {
        if (cuerpo == null || !cuerpo.isObject()) {
            throw peticionInvalida();
        }
        JsonNode version = cuerpo.get("version");
        // "3", 3.5, true, null o ausente no son una versión: isIntegralNumber solo acepta 3
        if (version == null || !version.isIntegralNumber() || !version.canConvertToLong()) {
            throw peticionInvalida();
        }
        return new ConfiguracionRequest(
                texto(cuerpo.get("nombre")),
                texto(cuerpo.get("fechaEvento")),
                entero(cuerpo.get("personasPorEquipo")),
                entero(cuerpo.get("numBloques")),
                entero(cuerpo.get("numVias")),
                entero(cuerpo.get("numIntentos")),
                entero(cuerpo.get("numZonas")),
                puntos(cuerpo.get("puntos")),
                version.longValue());
    }

    private static NegocioException peticionInvalida() {
        return new NegocioException(HttpStatus.BAD_REQUEST, CodigoError.PETICION_INVALIDA);
    }

    private static String texto(JsonNode nodo) {
        return nodo != null && nodo.isTextual() ? nodo.textValue() : null;
    }

    /** Solo un número entero JSON que quepa en un int; 2.5, "abc" o null dan null. */
    private static Integer entero(JsonNode nodo) {
        return nodo != null && nodo.isIntegralNumber() && nodo.canConvertToInt() ? nodo.intValue() : null;
    }

    private static Map<String, Integer> puntos(JsonNode nodo) {
        if (nodo == null || !nodo.isObject()) {
            return null;
        }
        Map<String, Integer> mapa = new LinkedHashMap<>();
        nodo.fields().forEachRemaining(e -> mapa.put(e.getKey(), entero(e.getValue())));
        return mapa;
    }
}
