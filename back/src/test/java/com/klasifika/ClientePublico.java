package com.klasifika;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** Atajos para la API pública (spec 011): sin credencial, o con la cabecera Authorization que se diga. */
class ClientePublico {

    private final MockMvc mvc;

    ClientePublico(MockMvc mvc) {
        this.mvc = mvc;
    }

    /** GET /api/publica/{codigo}/clasificacion sin ninguna cabecera Authorization. */
    ResultActions clasificacion(String codigo) throws Exception {
        return clasificacion(codigo, null);
    }

    /** Igual, con la cabecera Authorization tal cual (por ejemplo "Bearer basura"); null = sin cabecera. */
    ResultActions clasificacion(String codigo, String authorization) throws Exception {
        MockHttpServletRequestBuilder peticion = get("/api/publica/" + codigo + "/clasificacion");
        if (authorization != null) {
            peticion.header(HttpHeaders.AUTHORIZATION, authorization);
        }
        return mvc.perform(peticion);
    }

    /**
     * Spec 011, T2: GET /api/publica/{codigo}/directo sin cabecera Authorization. La respuesta es
     * asíncrona y no termina: el test mira lo que va llegando.
     */
    ResultActions directo(String codigo) throws Exception {
        return directo(codigo, null);
    }

    /** Igual, con la cabecera Authorization tal cual; null = sin cabecera. */
    ResultActions directo(String codigo, String authorization) throws Exception {
        MockHttpServletRequestBuilder peticion = get("/api/publica/" + codigo + "/directo")
                .header(HttpHeaders.ACCEPT, "text/event-stream, application/json");
        if (authorization != null) {
            peticion.header(HttpHeaders.AUTHORIZATION, authorization);
        }
        return mvc.perform(peticion);
    }
}
