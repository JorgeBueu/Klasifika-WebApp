package com.klasifika;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.util.concurrent.ThreadLocalRandom;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * Atajos para las rutas públicas de entrada y las del participante. Cada instancia usa un
 * origen (IP) aleatorio para que el límite de códigos fallidos (RF39) de un test no afecte a
 * otro: el bean LimiteIntentosCodigo es único en todo el contexto de Spring.
 */
class ClienteParticipante {

    private static final ObjectMapper JSON = new ObjectMapper();

    private final MockMvc mvc;
    private final String origen;

    ClienteParticipante(MockMvc mvc) {
        this(mvc, "10." + ThreadLocalRandom.current().nextInt(256) + "."
                + ThreadLocalRandom.current().nextInt(256) + "."
                + ThreadLocalRandom.current().nextInt(1, 255));
    }

    ClienteParticipante(MockMvc mvc, String origen) {
        this.mvc = mvc;
        this.origen = origen;
    }

    String origen() {
        return origen;
    }

    ResultActions consultar(String codigo) throws Exception {
        ObjectNode cuerpo = JSON.createObjectNode().put("codigo", codigo);
        return mvc.perform(desdeMiOrigen(post("/api/entrada/consulta"))
                .contentType(MediaType.APPLICATION_JSON).content(cuerpo.toString()));
    }

    ResultActions unirse(String codigo, String nombre, String talla, String pin) throws Exception {
        ObjectNode cuerpo = JSON.createObjectNode().put("codigo", codigo).put("nombre", nombre)
                .put("tallaCamiseta", talla).put("pin", pin);
        return mvc.perform(desdeMiOrigen(post("/api/entrada/unirse"))
                .contentType(MediaType.APPLICATION_JSON).content(cuerpo.toString()));
    }

    /** "Xa estou no equipo": el id del participante elegido y su PIN (null y "" se envían tal cual). */
    ResultActions xaEstou(String codigo, Object participanteId, String pin) throws Exception {
        ObjectNode cuerpo = JSON.createObjectNode().put("codigo", codigo).put("pin", pin);
        cuerpo.putPOJO("participanteId", participanteId);
        return mvc.perform(desdeMiOrigen(post("/api/entrada/xa-estou"))
                .contentType(MediaType.APPLICATION_JSON).content(cuerpo.toString()));
    }

    /** Paso 2 de RF38: el PIN temporal y el PIN nuevo. */
    ResultActions pinNovo(String codigo, Object participanteId, String pinActual, String pinNovo)
            throws Exception {
        ObjectNode cuerpo = JSON.createObjectNode().put("codigo", codigo)
                .put("pinActual", pinActual).put("pinNovo", pinNovo);
        cuerpo.putPOJO("participanteId", participanteId);
        return mvc.perform(desdeMiOrigen(post("/api/entrada/pin-novo"))
                .contentType(MediaType.APPLICATION_JSON).content(cuerpo.toString()));
    }

    ResultActions yo(String tokenSesion) throws Exception {
        return mvc.perform(desdeMiOrigen(conToken(get("/api/participante/yo"), tokenSesion)));
    }

    ResultActions corregirYo(String tokenSesion, String json) throws Exception {
        return mvc.perform(desdeMiOrigen(conToken(put("/api/participante/yo"), tokenSesion))
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    /** Spec 010, RF4: la clasificación de todas las categorías. */
    ResultActions clasificacion(String tokenSesion) throws Exception {
        return mvc.perform(desdeMiOrigen(conToken(get("/api/participante/clasificacion"), tokenSesion)));
    }

    /**
     * Spec 010, RF13: abre el canal en directo. La respuesta es asíncrona y no termina: el test mira
     * lo que va llegando. Con {@code tokenSesion} null no se envía la cabecera.
     */
    ResultActions directo(String tokenSesion) throws Exception {
        return mvc.perform(desdeMiOrigen(conToken(get("/api/participante/directo"), tokenSesion)));
    }

    // --- Resultados del participante (spec 005) ---

    ResultActions resultados(String tokenSesion) throws Exception {
        return mvc.perform(desdeMiOrigen(conToken(get("/api/participante/resultados"), tokenSesion)));
    }

    /** Registra el nivel de un bloque; el cuerpo es {"etiqueta": ...}. */
    ResultActions registrarBloque(String tokenSesion, Object pruebaId, String etiqueta) throws Exception {
        return registrarBloqueJson(tokenSesion, pruebaId,
                JSON.createObjectNode().put("etiqueta", etiqueta).toString());
    }

    /** Igual, con el cuerpo tal cual (para probar campos de más o ausentes). */
    ResultActions registrarBloqueJson(String tokenSesion, Object pruebaId, String json) throws Exception {
        return mvc.perform(desdeMiOrigen(conToken(put("/api/participante/resultados/" + pruebaId),
                tokenSesion)).contentType(MediaType.APPLICATION_JSON).content(json));
    }

    ResultActions borrarBloque(String tokenSesion, Object pruebaId) throws Exception {
        return mvc.perform(desdeMiOrigen(conToken(delete("/api/participante/resultados/" + pruebaId),
                tokenSesion)));
    }

    private static MockHttpServletRequestBuilder conToken(MockHttpServletRequestBuilder peticion,
                                                          String token) {
        return token == null ? peticion : peticion.header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
    }

    private MockHttpServletRequestBuilder desdeMiOrigen(MockHttpServletRequestBuilder peticion) {
        return peticion.with(r -> {
            r.setRemoteAddr(origen);
            return r;
        });
    }
}
