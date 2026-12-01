package com.klasifika;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.klasifika.entity.NivelPuntuacion;
import com.klasifika.entity.TipoPrueba;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** Atajos para llamar a la API de configuración desde los tests de integración (T5). */
class ClienteApi {

    private static final ObjectMapper JSON = new ObjectMapper();

    private final MockMvc mvc;
    private final String token;

    ClienteApi(MockMvc mvc, String token) {
        this.mvc = mvc;
        this.token = token;
    }

    ResultActions enviar(HttpMethod metodo, String ruta, String json)
            throws Exception {
        var peticion = switch (metodo.name()) {
            case "POST" -> post(ruta);
            case "PUT" -> put(ruta);
            case "DELETE" -> delete(ruta);
            default -> get(ruta);
        };
        peticion.header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
        if (json != null) {
            peticion.contentType(MediaType.APPLICATION_JSON).content(json);
        }
        return mvc.perform(peticion);
    }

    /**
     * Crea una competición por la API (así nace con sus 3 + 4 niveles a 0, versión 0) y devuelve su
     * id. La fecha es relativa a hoy (DatosPrueba.fechaFutura), no una fecha fija.
     */
    long crearCompeticion(String nombre) throws Exception {
        String cuerpo = enviar(HttpMethod.POST, "/api/competiciones",
                "{\"nombre\":\"" + nombre + "\",\"fechaEvento\":\"" + DatosPrueba.fechaFutura() + "\"}")
                .andReturn().getResponse().getContentAsString();
        JsonNode nodo = JSON.readTree(cuerpo);
        return nodo.get("id").asLong();
    }

    // --- Guardado único de la configuración (spec 003) ---

    ResultActions gardarBorrador(long id, String json) throws Exception {
        return enviar(HttpMethod.PUT, "/api/competiciones/" + id + "/borrador", json);
    }

    ResultActions gardarEdicion(long id, String json) throws Exception {
        return enviar(HttpMethod.PUT, "/api/competiciones/" + id + "/configuracion", json);
    }

    ResultActions abrirInscripcion(long id, String json) throws Exception {
        return enviar(HttpMethod.POST, "/api/competiciones/" + id + "/abrir-inscripcion", json);
    }

    ResultActions eliminar(long id) throws Exception {
        return enviar(HttpMethod.DELETE, "/api/competiciones/" + id, null);
    }

    /** Versión actual de la competición (la lee con GET /{id}). */
    long version(long id) throws Exception {
        return leer(detalle(id)).get("version").asLong();
    }

    private static JsonNode leer(ResultActions r) throws Exception {
        return JSON.readTree(r.andReturn().getResponse().getContentAsString());
    }

    /**
     * Cuerpo completo de los tres guardados. Un argumento null se omite del JSON (para probar
     * peticiones directas incompletas). {@code puntosJson} es el objeto de los niveles, por
     * ejemplo {@link #PUNTOS_SAN_GRANITO_MAPA}.
     */
    static String config(String nombre, String fecha, Integer personas, Integer bloques, Integer vias,
                         String puntosJson, Long version) {
        return configNiveles(nombre, fecha, personas, bloques, vias, 3, 3, puntosJson, version);
    }

    /**
     * Igual que {@link #config} pero con el número de intentos y de zonas (spec 004). Un argumento
     * null se omite del JSON.
     */
    static String configNiveles(String nombre, String fecha, Integer personas, Integer bloques,
                                Integer vias, Integer intentos, Integer zonas, String puntosJson,
                                Long version) {
        List<String> campos = new ArrayList<>();
        if (nombre != null) {
            campos.add("\"nombre\":\"" + nombre + "\"");
        }
        if (fecha != null) {
            campos.add("\"fechaEvento\":\"" + fecha + "\"");
        }
        if (personas != null) {
            campos.add("\"personasPorEquipo\":" + personas);
        }
        if (bloques != null) {
            campos.add("\"numBloques\":" + bloques);
        }
        if (vias != null) {
            campos.add("\"numVias\":" + vias);
        }
        if (intentos != null) {
            campos.add("\"numIntentos\":" + intentos);
        }
        if (zonas != null) {
            campos.add("\"numZonas\":" + zonas);
        }
        if (puntosJson != null) {
            campos.add("\"puntos\":" + puntosJson);
        }
        if (version != null) {
            campos.add("\"version\":" + version);
        }
        return "{" + String.join(",", campos) + "}";
    }

    /**
     * Cuerpo válido a partir de lo que hay guardado (nombre, fecha y modalidad actuales) con las
     * pruebas y los puntos indicados y la versión actual. {@code puntosParciales} es un objeto con
     * solo algunos niveles (el resto va a 0) o null (todos a 0).
     */
    String configActual(long id, int bloques, int vias, String puntosParciales) throws Exception {
        JsonNode d = leer(detalle(id));
        return config(d.get("nombre").asText(), d.get("fechaEvento").asText(),
                d.get("personasPorEquipo").asInt(), bloques, vias, puntosCompletos(puntosParciales),
                d.get("version").asLong());
    }

    /**
     * Abre la inscripción con las pruebas y puntos dados (nombre, fecha y modalidad actuales).
     * Como sin categorías no se puede abrir (RF1, spec 004), si la competición no tiene ninguna
     * crea antes la categoría "Mixta".
     */
    ResultActions abrirInscripcionCon(long id, int bloques, int vias, String puntosParciales)
            throws Exception {
        if (leer(detalle(id)).get("categorias").isEmpty()) {
            categoria(id, "Mixta").andExpect(status().isCreated());
        }
        return abrirInscripcion(id, configActual(id, bloques, vias, puntosParciales));
    }

    /** Completa con ceros los niveles que faltan (3 intentos y 3 zonas + "Sen zona"). */
    static String puntosCompletos(String parcialJson) throws Exception {
        return puntosCompletos(parcialJson, 3, 3);
    }

    /**
     * Completa con ceros los niveles que faltan de {@code intentos} intentos y {@code zonas}
     * zonas + "Sen zona" (solo salen esos niveles, en orden de pantalla).
     */
    static String puntosCompletos(String parcialJson, int intentos, int zonas) throws Exception {
        JsonNode parcial = parcialJson == null ? JSON.createObjectNode() : JSON.readTree(parcialJson);
        List<String> niveles = new ArrayList<>();
        for (NivelPuntuacion n : NivelPuntuacion.activos(TipoPrueba.BLOQUE, intentos)) {
            niveles.add(n.name());
        }
        for (NivelPuntuacion n : NivelPuntuacion.activos(TipoPrueba.VIA, zonas)) {
            niveles.add(n.name());
        }
        StringBuilder sb = new StringBuilder("{");
        for (int i = 0; i < niveles.size(); i++) {
            String nivel = niveles.get(i);
            sb.append(i == 0 ? "" : ",").append('"').append(nivel).append("\":")
                    .append(parcial.has(nivel) ? parcial.get(nivel).asInt() : 0);
        }
        return sb.append('}').toString();
    }

    /** Mapa de puntos a cero de {@code intentos} intentos y {@code zonas} zonas + "Sen zona". */
    static Map<String, Integer> puntosACero(int intentos, int zonas) {
        Map<String, Integer> mapa = new LinkedHashMap<>();
        for (NivelPuntuacion n : NivelPuntuacion.activos(TipoPrueba.BLOQUE, intentos)) {
            mapa.put(n.name(), 0);
        }
        for (NivelPuntuacion n : NivelPuntuacion.activos(TipoPrueba.VIA, zonas)) {
            mapa.put(n.name(), 0);
        }
        return mapa;
    }

    /**
     * Cambia de estado. Con FINALIZADA añade la casilla "Ocultar a clasificación ata publicala"
     * a falso (la competición queda publicada, como antes de la spec 010); con EN_CURSO no la envía.
     */
    ResultActions estado(long id, String destino) throws Exception {
        return "FINALIZADA".equals(destino) ? estado(id, destino, false)
                : enviar(HttpMethod.POST, "/api/competiciones/" + id + "/estado",
                        "{\"estado\":\"" + destino + "\"}");
    }

    /** Spec 010, RF25: "Finalizar" con el valor de la casilla (true = ocultar hasta publicar). */
    ResultActions estado(long id, String destino, boolean ocultarClasificacion) throws Exception {
        return estado(id, destino, "{\"estado\":\"" + destino + "\",\"ocultarClasificacion\":"
                + ocultarClasificacion + "}");
    }

    /** El cuerpo tal cual, para probar casillas ausentes o con un tipo malo (D65). */
    ResultActions estado(long id, String destino, String cuerpoCrudo) throws Exception {
        return enviar(HttpMethod.POST, "/api/competiciones/" + id + "/estado", cuerpoCrudo);
    }

    /** Spec 010, RF22: el interruptor "Mostrar clasificación" con el cuerpo tal cual (puede ser null). */
    ResultActions visibilidad(Object id, String cuerpoCrudo) throws Exception {
        return enviar(HttpMethod.PUT, "/api/competiciones/" + id + "/visibilidad-clasificacion", cuerpoCrudo);
    }

    ResultActions ocultar(Object id, boolean oculta) throws Exception {
        return visibilidad(id, "{\"oculta\":" + oculta + "}");
    }

    /** Spec 010, RF22: "Publicar clasificación" (sin cuerpo). */
    ResultActions publicar(Object id) throws Exception {
        return enviar(HttpMethod.POST, "/api/competiciones/" + id + "/publicar-clasificacion", null);
    }

    ResultActions categoria(long id, String nombre) throws Exception {
        return enviar(HttpMethod.POST, "/api/competiciones/" + id + "/categorias",
                "{\"nombre\":\"" + nombre + "\"}");
    }

    ResultActions equipos(long id) throws Exception {
        return enviar(HttpMethod.GET, "/api/competiciones/" + id + "/equipos", null);
    }

    ResultActions crearEquipo(long id, String nombre, long categoriaId) throws Exception {
        return crearEquipo(id, "{\"nombre\":\"" + nombre + "\",\"categoriaId\":" + categoriaId + "}");
    }

    ResultActions crearEquipo(long id, String json) throws Exception {
        return enviar(HttpMethod.POST, "/api/competiciones/" + id + "/equipos", json);
    }

    ResultActions editarEquipo(long id, Object equipoId, String json) throws Exception {
        return enviar(HttpMethod.PUT, "/api/competiciones/" + id + "/equipos/" + equipoId, json);
    }

    /** "Editar" de la inscripción con talla (spec 004, RF8); talla null se envía como null. */
    ResultActions editarEquipo(long id, Object equipoId, String nombre, long categoriaId, String talla)
            throws Exception {
        return editarEquipo(id, equipoId, JSON.createObjectNode().put("nombre", nombre)
                .put("categoriaId", categoriaId).put("tallaCamiseta", talla).toString());
    }

    ResultActions eliminarEquipo(long id, Object equipoId) throws Exception {
        return enviar(HttpMethod.DELETE, "/api/competiciones/" + id + "/equipos/" + equipoId, null);
    }

    ResultActions cambiarCodigo(long id, Object equipoId) throws Exception {
        return enviar(HttpMethod.POST, "/api/competiciones/" + id + "/equipos/" + equipoId + "/codigo", null);
    }

    ResultActions editarParticipante(long id, Object equipoId, Object participanteId, String json)
            throws Exception {
        return enviar(HttpMethod.PUT, rutaParticipante(id, equipoId, participanteId), json);
    }

    ResultActions eliminarParticipante(long id, Object equipoId, Object participanteId)
            throws Exception {
        return enviar(HttpMethod.DELETE, rutaParticipante(id, equipoId, participanteId), null);
    }

    ResultActions restablecerPin(long id, Object equipoId, Object participanteId) throws Exception {
        return enviar(HttpMethod.POST,
                rutaParticipante(id, equipoId, participanteId) + "/restablecer-pin", null);
    }

    private static String rutaParticipante(long id, Object equipoId, Object participanteId) {
        return "/api/competiciones/" + id + "/equipos/" + equipoId + "/participantes/" + participanteId;
    }

    // --- Monitores y asignación de vías (spec 005) ---

    ResultActions monitores() throws Exception {
        return enviar(HttpMethod.GET, "/api/monitores", null);
    }

    ResultActions crearMonitor(String usuario, String nombre, String contrasena) throws Exception {
        return enviar(HttpMethod.POST, "/api/monitores", JSON.createObjectNode().put("nombreUsuario", usuario)
                .put("nombreCompleto", nombre).put("contrasena", contrasena).toString());
    }

    ResultActions cambiarContrasena(Object monitorId, String contrasena) throws Exception {
        return enviar(HttpMethod.PUT, "/api/monitores/" + monitorId + "/contrasena",
                JSON.createObjectNode().put("contrasena", contrasena).toString());
    }

    ResultActions eliminarMonitor(Object monitorId) throws Exception {
        return enviar(HttpMethod.DELETE, "/api/monitores/" + monitorId, null);
    }

    ResultActions vias(long id) throws Exception {
        return enviar(HttpMethod.GET, "/api/competiciones/" + id + "/vias", null);
    }

    /** Asigna la vía al monitor; monitorId null la deja sin monitor. */
    ResultActions asignarVia(long id, Object pruebaId, Long monitorId) throws Exception {
        return enviar(HttpMethod.PUT, "/api/competiciones/" + id + "/vias/" + pruebaId + "/monitor",
                JSON.createObjectNode().put("monitorId", monitorId).toString());
    }

    // --- Resultados del monitor (spec 005, T3) ---

    ResultActions monitorCompeticiones() throws Exception {
        return enviar(HttpMethod.GET, "/api/monitor/competiciones", null);
    }

    ResultActions monitorBuscar(Object compId, Object pruebaId, String texto) throws Exception {
        return enviar(HttpMethod.GET, "/api/monitor/competiciones/" + compId + "/vias/" + pruebaId
                + "/busqueda?texto=" + texto, null);
    }

    ResultActions monitorPrueba(Object compId, Object pruebaId, Object equipoId) throws Exception {
        return enviar(HttpMethod.GET, "/api/monitor/competiciones/" + compId + "/vias/" + pruebaId
                + "/equipos/" + equipoId, null);
    }

    /** El cuerpo son pares (participanteId, etiqueta); ver {@link #items}. */
    ResultActions monitorRegistrar(Object compId, Object pruebaId, String json) throws Exception {
        return enviar(HttpMethod.PUT, "/api/monitor/competiciones/" + compId + "/vias/" + pruebaId
                + "/resultados", json);
    }

    ResultActions monitorBorrar(Object compId, Object pruebaId, Object participanteId) throws Exception {
        return enviar(HttpMethod.DELETE, "/api/monitor/competiciones/" + compId + "/vias/" + pruebaId
                + "/participantes/" + participanteId, null);
    }

    // --- Resultados del organizador (spec 005, T3) ---

    ResultActions resultadosBuscar(Object compId, String texto) throws Exception {
        return enviar(HttpMethod.GET, "/api/competiciones/" + compId + "/resultados/busqueda?texto=" + texto,
                null);
    }

    /** Clasificación por categoría de toda la competición (spec 009, RF1 a RF5). */
    ResultActions resultadosClasificacion(Object compId) throws Exception {
        return enviar(HttpMethod.GET, "/api/competiciones/" + compId + "/resultados/clasificacion", null);
    }

    /** Canal en directo (SSE) del organizador (spec 009, T2; aquí solo para las comprobaciones de errores). */
    ResultActions resultadosDirecto(Object compId) throws Exception {
        return enviar(HttpMethod.GET, "/api/competiciones/" + compId + "/resultados/directo", null);
    }

    ResultActions resultadosFicha(Object compId, Object equipoId) throws Exception {
        return enviar(HttpMethod.GET, "/api/competiciones/" + compId + "/resultados/equipos/" + equipoId, null);
    }

    ResultActions resultadosPrueba(Object compId, Object pruebaId, Object equipoId) throws Exception {
        return enviar(HttpMethod.GET, "/api/competiciones/" + compId + "/resultados/pruebas/" + pruebaId
                + "/equipos/" + equipoId, null);
    }

    ResultActions resultadosRegistrar(Object compId, Object pruebaId, String json) throws Exception {
        return enviar(HttpMethod.PUT, "/api/competiciones/" + compId + "/resultados/pruebas/" + pruebaId, json);
    }

    ResultActions resultadosBorrar(Object compId, Object pruebaId, Object participanteId) throws Exception {
        return enviar(HttpMethod.DELETE, "/api/competiciones/" + compId + "/resultados/pruebas/" + pruebaId
                + "/participantes/" + participanteId, null);
    }

    ResultActions recuentoEquipo(Object compId, Object equipoId) throws Exception {
        return enviar(HttpMethod.GET, "/api/competiciones/" + compId + "/equipos/" + equipoId
                + "/recuento-resultados", null);
    }

    ResultActions recuentoParticipante(Object compId, Object equipoId, Object participanteId) throws Exception {
        return enviar(HttpMethod.GET, rutaParticipante(Long.parseLong(compId.toString()), equipoId,
                participanteId) + "/recuento-resultados", null);
    }

    /** Cuerpo {"resultados":[{"participanteId":..,"etiqueta":..}]} a partir de pares (id, etiqueta). */
    static String items(Object... pares) {
        var lista = JSON.createArrayNode();
        for (int i = 0; i < pares.length; i += 2) {
            var item = JSON.createObjectNode();
            item.putPOJO("participanteId", pares[i]);
            item.put("etiqueta", (String) pares[i + 1]);
            lista.add(item);
        }
        return JSON.createObjectNode().set("resultados", lista).toString();
    }

    ResultActions detalle(long id) throws Exception {
        return enviar(HttpMethod.GET, "/api/competiciones/" + id, null);
    }

    /** Puntos típicos del San Granito (bloques 10/8/5 y vías 5/10/20/0) como objeto "puntos". */
    static final String PUNTOS_SAN_GRANITO_MAPA = """
            {"BLOQUE_INTENTO_1":10,"BLOQUE_INTENTO_2":8,"BLOQUE_INTENTO_3":5,
             "VIA_ZONA_1":5,"VIA_ZONA_2":10,"VIA_ZONA_3":20,"VIA_SIN_ZONA":0}""";
}
