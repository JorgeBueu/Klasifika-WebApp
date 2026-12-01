package com.klasifika;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.klasifika.config.LimpiezaFlywayTest;
import com.klasifika.entity.Organizacion;
import com.klasifika.entity.Rol;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpMethod;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

/** RF34: en EN_CURSO y FINALIZADA ninguna operación de configuración se acepta. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({LimpiezaFlywayTest.class, DatosPrueba.class})
class BloqueoIT {

    private static final String BLOQUEADA = "{\"codigos\":[\"CONFIGURACION_BLOQUEADA\"]}";

    @Autowired private MockMvc mvc;
    @Autowired private DatosPrueba datos;
    @Autowired private JdbcTemplate jdbc;

    private ClienteApi api;
    private long id;
    private long categoriaId;

    @BeforeEach
    void preparar() throws Exception {
        Organizacion org = datos.crearOrganizacion("bonobo");
        api = new ClienteApi(mvc, datos.token(datos.crearUsuario(org, Rol.ORGANIZADOR, true, "clave")));
        id = api.crearCompeticion("San Granito 2027");
        String cuerpo = api.categoria(id, "Mixta").andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        categoriaId = new ObjectMapper().readTree(cuerpo).get("id").asLong();
        // 16 bloques, 10 vías y los puntos del San Granito, y la inscripción abierta, de una vez
        api.abrirInscripcionCon(id, 16, 10, ClienteApi.PUNTOS_SAN_GRANITO_MAPA).andExpect(status().isOk());
    }

    private void llevarA(String estado) throws Exception {
        api.estado(id, "EN_CURSO").andExpect(status().isOk());
        if (estado.equals("FINALIZADA")) {
            api.estado(id, "FINALIZADA").andExpect(status().isOk());
        }
    }

    /** Cuerpo válido con la versión actual (el bloqueo se comprueba antes que la versión). */
    private String cuerpoValido(String nombre, int bloques, int vias, String puntos) throws Exception {
        return ClienteApi.config(nombre, DatosPrueba.fechaFutura().toString(), 1, bloques, vias, puntos,
                api.version(id));
    }

    @ParameterizedTest
    @ValueSource(strings = {"EN_CURSO", "FINALIZADA"})
    void todasLasOperacionesDeConfiguracionDan409(String estado) throws Exception {
        llevarA(estado);
        String base = "/api/competiciones/" + id;
        String cuerpo = cuerpoValido("Otro nombre", 12, 8, ClienteApi.PUNTOS_SAN_GRANITO_MAPA);

        api.gardarBorrador(id, cuerpo)
                .andExpect(status().isConflict()).andExpect(content().json(BLOQUEADA));
        api.gardarEdicion(id, cuerpo)
                .andExpect(status().isConflict()).andExpect(content().json(BLOQUEADA));
        api.abrirInscripcion(id, cuerpo)
                .andExpect(status().isConflict()).andExpect(content().json(BLOQUEADA));
        api.categoria(id, "Femenina")
                .andExpect(status().isConflict()).andExpect(content().json(BLOQUEADA));
        api.enviar(HttpMethod.PUT, base + "/categorias/" + categoriaId, "{\"nombre\":\"Otra\"}")
                .andExpect(status().isConflict()).andExpect(content().json(BLOQUEADA));
        api.enviar(HttpMethod.DELETE, base + "/categorias/" + categoriaId, null)
                .andExpect(status().isConflict()).andExpect(content().json(BLOQUEADA));
    }

    @ParameterizedTest
    @ValueSource(strings = {"EN_CURSO", "FINALIZADA"})
    void elBloqueoGanaAUnaEntradaInvalidaOUnaVersionVieja(String estado) throws Exception {
        llevarA(estado);
        // Aunque los puntos sean negativos, las vías pasen de 50 o la versión sea vieja, la
        // respuesta es el bloqueo
        String puntosMalos = ClienteApi.PUNTOS_SAN_GRANITO_MAPA.replace("\"BLOQUE_INTENTO_1\":10",
                "\"BLOQUE_INTENTO_1\":-5");
        api.gardarEdicion(id, cuerpoValido("San Granito 2027", 51, 51, puntosMalos))
                .andExpect(status().isConflict()).andExpect(content().json(BLOQUEADA));
        api.gardarBorrador(id, ClienteApi.config("X", "2020-01-01", 1, 1, 1,
                ClienteApi.PUNTOS_SAN_GRANITO_MAPA, 0L))
                .andExpect(status().isConflict()).andExpect(content().json(BLOQUEADA));
        api.abrirInscripcion(id, "{\"version\":0}")
                .andExpect(status().isConflict()).andExpect(content().json(BLOQUEADA));
    }

    @ParameterizedTest
    @ValueSource(strings = {"EN_CURSO", "FINALIZADA"})
    void nadaCambiaEnLaBaseDeDatos(String estado) throws Exception {
        llevarA(estado);
        api.gardarEdicion(id, cuerpoValido("Otro nombre", 1, 1,
                ClienteApi.PUNTOS_SAN_GRANITO_MAPA.replace("\"BLOQUE_INTENTO_1\":10", "\"BLOQUE_INTENTO_1\":99")))
                .andExpect(status().isConflict());
        api.categoria(id, "Femenina").andExpect(status().isConflict());

        api.detalle(id).andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").value(startsWith("San Granito 2027")))
                .andExpect(jsonPath("$.numBloques").value(16))
                .andExpect(jsonPath("$.numVias").value(10))
                .andExpect(jsonPath("$.categorias.length()").value(1))
                .andExpect(jsonPath("$.puntuaciones[?(@.etiqueta=='BLOQUE_INTENTO_1')].puntos").value(10));
        assertThat(jdbc.queryForObject(
                "select count(*) from categoria where id = ?", Integer.class, categoriaId)).isEqualTo(1);
    }

    @Test
    void deEnCursoAFinalizadaSigueFuncionandoConLaConfiguracionBloqueada() throws Exception {
        api.estado(id, "EN_CURSO").andExpect(status().isOk());
        api.gardarEdicion(id, cuerpoValido("San Granito 2027", 16, 10,
                ClienteApi.PUNTOS_SAN_GRANITO_MAPA)).andExpect(status().isConflict());
        api.estado(id, "FINALIZADA").andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("FINALIZADA"));
    }

    @Test
    void enInscripcionAbiertaLaConfiguracionSigueEditable() throws Exception {
        api.detalle(id).andExpect(jsonPath("$.nombre").value(startsWith("San Granito 2027")));
        String nombre = new ObjectMapper().readTree(api.detalle(id).andReturn().getResponse()
                .getContentAsString()).get("nombre").asText();
        api.gardarEdicion(id, cuerpoValido(nombre, 12, 8,
                ClienteApi.PUNTOS_SAN_GRANITO_MAPA.replace("\"BLOQUE_INTENTO_1\":10", "\"BLOQUE_INTENTO_1\":11")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.numBloques").value(12));
        api.categoria(id, "Femenina").andExpect(status().isCreated());
    }
}
