package com.klasifika.service;

import com.klasifika.error.CodigoError;
import com.klasifika.error.NegocioException;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.http.HttpStatus;

/**
 * Acumula los errores de los datos del guardado de la configuración (RF11): como mucho un código
 * por dato (el primero que se anota), y al final los lanza todos juntos en una sola excepción.
 * La excepción lleva la lista de códigos y también "campos" (dato -> código), para que el cliente
 * pinte cada mensaje junto a su campo.
 */
public final class ErroresDatos {

    public static final String NOMBRE = "nombre";
    public static final String FECHA = "fechaEvento";
    public static final String MODALIDAD = "personasPorEquipo";
    public static final String BLOQUES = "numBloques";
    public static final String VIAS = "numVias";
    public static final String INTENTOS = "numIntentos";
    public static final String ZONAS = "numZonas";
    public static final String PUNTOS = "puntos";

    /** Orden fijo de los datos en la respuesta. */
    private static final List<String> ORDEN = List.of(NOMBRE, FECHA, MODALIDAD, BLOQUES, VIAS, INTENTOS, ZONAS,
            PUNTOS);

    /** Códigos que son un conflicto con el estado de los datos (409); el resto son 400. */
    private static final Set<String> CONFLICTOS =
            Set.of(CodigoError.COMPETICION_DUPLICADA, CodigoError.MODALIDAD_CON_EQUIPOS,
                    CodigoError.SIN_CATEGORIAS);

    private final Map<String, String> porCampo = new HashMap<>();
    /** Errores que no son de ningún dato (p. ej. SIN_CATEGORIAS): van en codigos, sin campo. */
    private final Set<String> generales = new LinkedHashSet<>();

    /** Anota el código de un dato; si ese dato ya tenía uno, se ignora (solo cuenta el primero). */
    public void anadir(String campo, String codigo) {
        porCampo.putIfAbsent(campo, codigo);
    }

    /** Anota un error general: sale en "codigos" después de los de campo y no en "campos". */
    public void anadirGeneral(String codigo) {
        generales.add(codigo);
    }

    public boolean tiene(String campo) {
        return porCampo.containsKey(campo);
    }

    /** Si hay algún error, lanza 409 (solo conflictos) o 400 con todos los códigos y campos. */
    public void lanzarSiHay() {
        if (porCampo.isEmpty() && generales.isEmpty()) {
            return;
        }
        Map<String, String> campos = new LinkedHashMap<>();
        Set<String> codigos = new LinkedHashSet<>();
        for (String campo : ORDEN) {
            String codigo = porCampo.get(campo);
            if (codigo != null) {
                campos.put(campo, codigo);
                codigos.add(codigo);
            }
        }
        codigos.addAll(generales);
        HttpStatus estado = CONFLICTOS.containsAll(codigos) ? HttpStatus.CONFLICT : HttpStatus.BAD_REQUEST;
        // sin ningún dato con error (solo errores generales) no hay "campos" en la respuesta
        throw new NegocioException(estado, List.copyOf(codigos), campos.isEmpty() ? null : campos);
    }
}
