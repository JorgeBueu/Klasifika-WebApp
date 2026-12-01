package com.klasifika;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.klasifika.config.LimpiezaFlywayTest;
import com.klasifika.entity.Competicion;
import com.klasifika.entity.EstadoCompeticion;
import com.klasifika.entity.Organizacion;
import com.klasifika.entity.Rol;
import com.klasifika.repository.CompeticionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpMethod;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/**
 * Spec 004, RF1, RF2 y RF4 en el servidor: sin categorías no se abren las inscripciones (en
 * borrador y edición sí se guarda) y con la inscripción abierta siempre queda una categoría.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({LimpiezaFlywayTest.class, DatosPrueba.class})
class CategoriasObligatoriasIT {

    private static final ObjectMapper JSON = new ObjectMapper();
    private static final String PUNTOS = ClienteApi.PUNTOS_SAN_GRANITO_MAPA;

    @Autowired private MockMvc mvc;
    @Autowired private DatosPrueba datos;
    @Autowired private JdbcTemplate jdbc;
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
    }

    private static String error(String... codigos) {
        return "{\"codigos\":[\"" + String.join("\",\"", codigos) + "\"]}";
    }

    private String estado() {
        return jdbc.queryForObject("select estado from competicion where id = ?", String.class, id);
    }

    private int contar(String tabla) {
        return jdbc.queryForObject("select count(*) from " + tabla + " where competicion_id = ?",
                Integer.class, id);
    }

    private long crearCategoria(String nombre) throws Exception {
        String cuerpo = api.categoria(id, nombre).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JSON.readTree(cuerpo).get("id").asLong();
    }

    private ResultActions eliminar(long categoriaId) throws Exception {
        return api.enviar(HttpMethod.DELETE, "/api/competiciones/" + id + "/categorias/" + categoriaId, null);
    }

    private String cuerpo(int vias, long version) {
        return ClienteApi.config("Proba Bonobo", fecha, 2, 6, vias, PUNTOS, version);
    }

    // --- abrir ---

    @Test
    void abrirSinCategoriasDaSinCategoriasNoGuardaNadaYNoSubeLaVersion() throws Exception {
        api.abrirInscripcion(id, cuerpo(4, 0))
                .andExpect(status().isConflict())
                .andExpect(content().json(error("SIN_CATEGORIAS"), true))
                .andExpect(jsonPath("$.campos").doesNotExist());

        assertThat(estado()).isEqualTo("BORRADOR");
        assertThat(contar("prueba")).isZero();
        assertThat(api.version(id)).isZero();
    }

    @Test
    void sinCategoriasYConCincuentaYUnaViasSalenLosDosCodigosALaVez() throws Exception {
        api.abrirInscripcion(id, cuerpo(51, 0))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigos.length()").value(2))
                .andExpect(jsonPath("$.codigos[0]").value("NUMERO_PRUEBAS_EXCEDE_MAXIMO"))
                .andExpect(jsonPath("$.codigos[1]").value("SIN_CATEGORIAS"))
                .andExpect(jsonPath("$.campos.numVias").value("NUMERO_PRUEBAS_EXCEDE_MAXIMO"))
                .andExpect(jsonPath("$.campos.length()").value(1));

        assertThat(estado()).isEqualTo("BORRADOR");
        assertThat(api.version(id)).isZero();
    }

    @Test
    void sinCategoriasYConVersionViejaSoloSaleCompeticionModificada() throws Exception {
        api.abrirInscripcion(id, cuerpo(51, 7))
                .andExpect(status().isConflict())
                .andExpect(content().json(error("COMPETICION_MODIFICADA"), true));
    }

    @Test
    void borradorYConfiguracionSinCategoriasSeGuardan() throws Exception {
        api.gardarBorrador(id, cuerpo(4, 0)).andExpect(status().isOk())
                .andExpect(jsonPath("$.categorias.length()").value(0));
        // por la API no se puede llegar a INSCRIPCION_ABIERTA sin categorías: se prepara por repositorio
        Competicion c = competiciones.findById(id).orElseThrow();
        datos.ponerEstado(c, EstadoCompeticion.INSCRIPCION_ABIERTA);
        api.gardarEdicion(id, cuerpo(5, api.version(id))).andExpect(status().isOk())
                .andExpect(jsonPath("$.numVias").value(5));
    }

    @Test
    void conMixtaSeAbre() throws Exception {
        crearCategoria("Mixta");
        api.abrirInscripcion(id, cuerpo(4, 0)).andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("INSCRIPCION_ABIERTA"));
    }

    // --- eliminar la última categoría ---

    @Test
    void conLaInscripcionAbiertaLaUltimaCategoriaNoSeElimina() throws Exception {
        long mixta = crearCategoria("Mixta");
        long feminina = crearCategoria("Feminina");
        api.abrirInscripcion(id, cuerpo(4, 0)).andExpect(status().isOk());

        eliminar(feminina).andExpect(status().isNoContent());
        eliminar(mixta).andExpect(status().isConflict()).andExpect(content().json(error("ULTIMA_CATEGORIA"), true));

        assertThat(contar("categoria")).isEqualTo(1);
    }

    @Test
    void unaUnicaCategoriaConEquiposDaCategoriaConEquiposAntesQueUltimaCategoria() throws Exception {
        long mixta = crearCategoria("Mixta");
        api.abrirInscripcion(id, cuerpo(4, 0)).andExpect(status().isOk());
        api.crearEquipo(id, "Rocainómanas", mixta).andExpect(status().isCreated());

        eliminar(mixta).andExpect(status().isConflict())
                .andExpect(content().json(error("CATEGORIA_CON_EQUIPOS"), true));
    }

    @Test
    void enBorradorSePuedeEliminarLaUnicaCategoria() throws Exception {
        long mixta = crearCategoria("Mixta");
        eliminar(mixta).andExpect(status().isNoContent());
        assertThat(contar("categoria")).isZero();
    }

    @Test
    void enCursoLaEliminacionDaConfiguracionBloqueada() throws Exception {
        long mixta = crearCategoria("Mixta");
        crearCategoria("Feminina");
        Competicion c = competiciones.findById(id).orElseThrow();
        datos.ponerEstado(c, EstadoCompeticion.EN_CURSO);

        eliminar(mixta).andExpect(status().isConflict())
                .andExpect(content().json(error("CONFIGURACION_BLOQUEADA"), true));
        assertThat(contar("categoria")).isEqualTo(2);
    }

    @Test
    void laCategoriaDeOtraOrganizacionDa404() throws Exception {
        long mixta = crearCategoria("Mixta");
        Organizacion otra = datos.crearOrganizacion("otra");
        ClienteApi ajeno = new ClienteApi(mvc, datos.token(datos.crearUsuario(otra, Rol.ORGANIZADOR, true, "clave")));

        ajeno.enviar(HttpMethod.DELETE, "/api/competiciones/" + id + "/categorias/" + mixta, null)
                .andExpect(status().isNotFound());
        assertThat(contar("categoria")).isEqualTo(1);
    }
}
