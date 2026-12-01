package com.klasifika;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.klasifika.config.LimpiezaFlywayTest;
import com.klasifika.entity.Organizacion;
import com.klasifika.entity.Rol;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpMethod;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

/**
 * RF21: ya no existe ninguna operación que guarde solo una parte de la configuración, y el
 * cambio de estado simple no sirve para abrir la inscripción.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({LimpiezaFlywayTest.class, DatosPrueba.class})
class SinGuardadosPorPartesIT {

    @Autowired private MockMvc mvc;
    @Autowired private DatosPrueba datos;

    private ClienteApi api;
    private long id;

    @BeforeEach
    void preparar() throws Exception {
        Organizacion org = datos.crearOrganizacion("bonobo");
        api = new ClienteApi(mvc, datos.token(datos.crearUsuario(org, Rol.ORGANIZADOR, true, "clave")));
        id = api.crearCompeticion("Proba Bonobo");
    }

    private String instantanea() throws Exception {
        return api.detalle(id).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
    }

    @Test
    void losTresGuardadosAntiguosResponden4xxYNoCambianNada() throws Exception {
        String antes = instantanea();
        String base = "/api/competiciones/" + id;

        api.enviar(HttpMethod.PUT, base,
                "{\"nombre\":\"Otro\",\"fechaEvento\":\"" + DatosPrueba.fechaFutura()
                        + "\",\"personasPorEquipo\":1,\"version\":0}")
                .andExpect(status().is4xxClientError());
        api.enviar(HttpMethod.PUT, base + "/pruebas", "{\"numBloques\":16,\"numVias\":10,\"version\":0}")
                .andExpect(status().is4xxClientError());
        api.enviar(HttpMethod.PUT, base + "/puntuaciones",
                "{\"puntos\":{\"BLOQUE_INTENTO_1\":99},\"version\":0}")
                .andExpect(status().is4xxClientError());

        assertThat(instantanea()).isEqualTo(antes);
    }

    @Test
    void pedirInscripcionAbiertaConElCambioDeEstadoSimpleDaTransicionNoPermitida() throws Exception {
        api.estado(id, "INSCRIPCION_ABIERTA").andExpect(status().isConflict())
                .andExpect(content().json("{\"codigos\":[\"TRANSICION_NO_PERMITIDA\"]}", true));
        api.detalle(id).andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers
                .jsonPath("$.estado").value("BORRADOR"));
    }
}
