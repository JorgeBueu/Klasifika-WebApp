package com.klasifika.error;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * Forma única de todas las respuestas de error: {"codigos": [...]}, siempre como lista.
 * Solo PIN_BLOQUEADO y DEMASIADOS_INTENTOS_CODIGO añaden "reintentarDesde" (D11), y solo los
 * errores de los datos del guardado de la configuración añaden "campos" (dato -> código, spec 003).
 */
public record ErrorRespuesta(List<String> codigos,
                             @JsonInclude(JsonInclude.Include.NON_NULL) Instant reintentarDesde,
                             @JsonInclude(JsonInclude.Include.NON_NULL) Map<String, String> campos) {

    public ErrorRespuesta(List<String> codigos) {
        this(codigos, null, null);
    }

    public ErrorRespuesta(List<String> codigos, Instant reintentarDesde) {
        this(codigos, reintentarDesde, null);
    }
}
