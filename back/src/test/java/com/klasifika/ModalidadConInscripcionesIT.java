package com.klasifika;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.klasifika.config.LimpiezaFlywayTest;
import com.klasifika.entity.Categoria;
import com.klasifika.entity.Competicion;
import com.klasifika.entity.Organizacion;
import com.klasifika.entity.Rol;
import com.klasifika.repository.CompeticionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/**
 * Spec 004, RF14 en el servidor: con cualquier inscripción (aunque esté vacía) la modalidad no se
 * cambia, en los dos sentidos; sin inscripciones sí.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({LimpiezaFlywayTest.class, DatosPrueba.class})
class ModalidadConInscripcionesIT {

    private static final ObjectMapper JSON = new ObjectMapper();

    @Autowired private MockMvc mvc;
    @Autowired private DatosPrueba datos;
    @Autowired private CompeticionRepository competiciones;

    private ClienteApi api;
    private long id;
    private String fecha;

    @BeforeEach
    void preparar() throws Exception {
        Organizacion org = datos.crearOrganizacion("bonobo");
        api = new ClienteApi(mvc, datos.token(datos.crearUsuario(org, Rol.ORGANIZADOR, true, "clave")));
        id = api.crearCompeticion("Proba Bonobo");
        fecha = DatosPrueba.fechaFutura().toString();
        // abrirInscripcionCon crea "Mixta" si no hay categorías
        api.abrirInscripcionCon(id, 6, 4, ClienteApi.PUNTOS_SAN_GRANITO_MAPA).andExpect(status().isOk());
    }

    private static String error(String... codigos) {
        return "{\"codigos\":[\"" + String.join("\",\"", codigos) + "\"]}";
    }

    private ResultActions cambiarModalidad(int personas, int vias) throws Exception {
        return api.gardarEdicion(id, ClienteApi.config("Proba Bonobo", fecha, personas, 6, vias,
                ClienteApi.PUNTOS_SAN_GRANITO_MAPA, api.version(id)));
    }

    private short modalidadGuardada() {
        return competiciones.findById(id).orElseThrow().getPersonasPorEquipo();
    }

    /** Alta de una inscripción por la API en la primera categoría; devuelve el id del equipo. */
    private long altaPorApi(String nombre) throws Exception {
        long categoria = JSON.readTree(api.detalle(id).andReturn().getResponse().getContentAsString())
                .get("categorias").get(0).get("id").asLong();
        String cuerpo = api.crearEquipo(id, nombre, categoria).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JSON.readTree(cuerpo).get("id").asLong();
    }

    @Test
    void deParejasAIndividualConUnEquipoVacioDaModalidadConEquipos() throws Exception {
        altaPorApi("Rocainómanas");

        cambiarModalidad(1, 4).andExpect(status().isConflict())
                .andExpect(content().json(error("MODALIDAD_CON_EQUIPOS")))
                .andExpect(jsonPath("$.campos.personasPorEquipo").value("MODALIDAD_CON_EQUIPOS"));
        assertThat(modalidadGuardada()).isEqualTo((short) 2);
    }

    @Test
    void deIndividualAParejasConUnaInscripcionDaModalidadConEquipos() throws Exception {
        cambiarModalidad(1, 4).andExpect(status().isOk());
        altaPorApi("Lucía");

        cambiarModalidad(2, 4).andExpect(status().isConflict())
                .andExpect(content().json(error("MODALIDAD_CON_EQUIPOS")));
        assertThat(modalidadGuardada()).isEqualTo((short) 1);
    }

    @Test
    void juntoACincuentaYUnaViasSalenLosDosCodigosYNoSeGuardaNada() throws Exception {
        altaPorApi("Rocainómanas");

        cambiarModalidad(1, 51).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigos.length()").value(2))
                .andExpect(jsonPath("$.codigos[0]").value("MODALIDAD_CON_EQUIPOS"))
                .andExpect(jsonPath("$.codigos[1]").value("NUMERO_PRUEBAS_EXCEDE_MAXIMO"));
        assertThat(modalidadGuardada()).isEqualTo((short) 2);
        api.detalle(id).andExpect(jsonPath("$.numVias").value(4));
    }

    @Test
    void conLaMismaModalidadSePuedeGuardarAunqueHayaTreintaEquipos() throws Exception {
        Competicion c = competiciones.findById(id).orElseThrow();
        Categoria open = datos.crearCategoria(c, "Open");
        for (int i = 1; i <= 30; i++) {
            datos.crearEquipoDirecto(c, open, "Equipo " + i, datos.codigoUnico());
        }

        cambiarModalidad(2, 5).andExpect(status().isOk()).andExpect(jsonPath("$.numVias").value(5));
    }

    @Test
    void sinEquiposSePuedeCambiarEnLosDosSentidos() throws Exception {
        cambiarModalidad(1, 4).andExpect(status().isOk()).andExpect(jsonPath("$.personasPorEquipo").value(1));
        cambiarModalidad(2, 4).andExpect(status().isOk()).andExpect(jsonPath("$.personasPorEquipo").value(2));
    }

    @Test
    void trasEliminarElUnicoEquipoSePuedeCambiar() throws Exception {
        long equipo = altaPorApi("Rocainómanas");
        cambiarModalidad(1, 4).andExpect(status().isConflict());

        api.eliminarEquipo(id, equipo).andExpect(status().isNoContent());

        cambiarModalidad(1, 4).andExpect(status().isOk()).andExpect(jsonPath("$.personasPorEquipo").value(1));
    }

    @Test
    void hayInscripcionesDependeDeQueHayaEquipos() throws Exception {
        api.detalle(id).andExpect(jsonPath("$.hayInscripciones").value(false));

        long equipo = altaPorApi("Rocainómanas");
        api.detalle(id).andExpect(jsonPath("$.hayInscripciones").value(true));

        api.eliminarEquipo(id, equipo).andExpect(status().isNoContent());
        api.detalle(id).andExpect(jsonPath("$.hayInscripciones").value(false));
    }
}
