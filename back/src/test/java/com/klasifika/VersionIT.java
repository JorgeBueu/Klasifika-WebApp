package com.klasifika;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.klasifika.config.LimpiezaFlywayTest;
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
import org.springframework.http.HttpMethod;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

/** RF20: qué operaciones suben la versión de la competición y cuáles no. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({LimpiezaFlywayTest.class, DatosPrueba.class})
class VersionIT {

    private static final String PUNTOS = ClienteApi.PUNTOS_SAN_GRANITO_MAPA;
    private static final ObjectMapper JSON = new ObjectMapper();

    @Autowired private MockMvc mvc;
    @Autowired private DatosPrueba datos;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private CompeticionRepository competiciones;

    private Organizacion org;
    private ClienteApi api;
    private long id;
    private String fecha;

    @BeforeEach
    void preparar() throws Exception {
        org = datos.crearOrganizacion("bonobo");
        api = new ClienteApi(mvc, datos.token(datos.crearUsuario(org, Rol.ORGANIZADOR, true, "clave")));
        id = api.crearCompeticion("Proba Bonobo");
        fecha = DatosPrueba.fechaFutura().toString();
    }

    private String cuerpo(int bloques, int vias, String puntos, long version) {
        return ClienteApi.config("Proba Bonobo", fecha, 2, bloques, vias, puntos, version);
    }

    private int versionEnBase() {
        return jdbc.queryForObject("select version from competicion where id = ?", Integer.class, id);
    }

    @Test
    void crearDevuelveVersionCeroYElGetLaDevuelve() throws Exception {
        api.detalle(id).andExpect(status().isOk()).andExpect(jsonPath("$.version").value(0));
        assertThat(versionEnBase()).isZero();
    }

    @Test
    void laRespuestaDeCrearLlevaVersionCero() throws Exception {
        api.enviar(HttpMethod.POST, "/api/competiciones",
                        "{\"nombre\":\"Otra\",\"fechaEvento\":\"" + fecha + "\"}")
                .andExpect(status().isCreated()).andExpect(jsonPath("$.version").value(0));
    }

    @Test
    void borradorSubeUnoTambienSinCambiarNadaYCambiandoSoloLosPuntos() throws Exception {
        api.gardarBorrador(id, cuerpo(0, 0, ClienteApi.puntosCompletos(null), 0))
                .andExpect(status().isOk()).andExpect(jsonPath("$.version").value(1));
        // sin cambiar ningún valor
        api.gardarBorrador(id, cuerpo(0, 0, ClienteApi.puntosCompletos(null), 1))
                .andExpect(status().isOk()).andExpect(jsonPath("$.version").value(2));
        // solo los puntos (están en otra tabla, no en la fila de la competición)
        api.gardarBorrador(id, cuerpo(0, 0, PUNTOS, 2))
                .andExpect(status().isOk()).andExpect(jsonPath("$.version").value(3));
        assertThat(versionEnBase()).isEqualTo(3);
    }

    @Test
    void configuracionYAbrirInscripcionYLosCambiosDeEstadoSuben1CadaUno() throws Exception {
        api.categoria(id, "Base").andExpect(status().isCreated()); // abrir exige una categoría (RF1, spec 004)
        api.abrirInscripcion(id, cuerpo(6, 4, PUNTOS, 0))
                .andExpect(status().isOk()).andExpect(jsonPath("$.version").value(1));
        api.gardarEdicion(id, cuerpo(6, 4, PUNTOS, 1))
                .andExpect(status().isOk()).andExpect(jsonPath("$.version").value(2));

        api.estado(id, "EN_CURSO").andExpect(status().isOk()).andExpect(jsonPath("$.version").value(3));
        api.estado(id, "FINALIZADA").andExpect(status().isOk()).andExpect(jsonPath("$.version").value(4));
        assertThat(versionEnBase()).isEqualTo(4);
    }

    @Test
    void lasCategoriasNiLaInscripcionCambianLaVersion() throws Exception {
        api.categoria(id, "Base").andExpect(status().isCreated()); // abrir exige una categoría (RF1, spec 004)
        api.abrirInscripcion(id, cuerpo(6, 4, PUNTOS, 0)).andExpect(status().isOk());
        assertThat(versionEnBase()).isEqualTo(1);

        String cuerpo = api.categoria(id, "Mixta").andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        JsonNode categoria = JSON.readTree(cuerpo);
        long categoriaId = categoria.get("id").asLong();
        assertThat(versionEnBase()).isEqualTo(1);

        api.enviar(HttpMethod.PUT,
                "/api/competiciones/" + id + "/categorias/" + categoriaId, "{\"nombre\":\"Open\"}")
                .andExpect(status().isOk());
        assertThat(versionEnBase()).isEqualTo(1);

        api.categoria(id, "Femenina").andExpect(status().isCreated());
        long otraId = JSON.readTree(api.enviar(HttpMethod.GET,
                "/api/competiciones/" + id, null).andReturn().getResponse().getContentAsString())
                .get("categorias").get(2).get("id").asLong();
        api.enviar(HttpMethod.DELETE,
                "/api/competiciones/" + id + "/categorias/" + otraId, null)
                .andExpect(status().isNoContent());
        assertThat(versionEnBase()).isEqualTo(1);

        // alta de equipo, cambio de código y restablecer PIN
        String equipo = api.crearEquipo(id, "Rocainómanas", categoriaId).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long equipoId = JSON.readTree(equipo).get("id").asLong();
        assertThat(versionEnBase()).isEqualTo(1);
        api.cambiarCodigo(id, equipoId).andExpect(status().isOk());
        assertThat(versionEnBase()).isEqualTo(1);

        Competicion c = competiciones.findById(id).orElseThrow();
        var e = datos.crearEquipoDirecto(c, datos.crearCategoria(c, "Masculina"), "Croquis",
                datos.codigoUnico());
        var p = datos.crearParticipanteDirecto(e, "Lucía", "4827");
        api.restablecerPin(id, e.getId(), p.getId()).andExpect(status().isOk());
        assertThat(versionEnBase()).isEqualTo(1);
    }

    @Test
    void conUnaVersionViejaLosTresGuardadosDanCompeticionModificadaSinGuardarNada() throws Exception {
        api.gardarBorrador(id, cuerpo(1, 1, PUNTOS, 0)).andExpect(status().isOk()); // version 1
        String modificada = "{\"codigos\":[\"COMPETICION_MODIFICADA\"]}";
        String viejo = ClienteApi.config("Cambiado", fecha, 1, 9, 9, PUNTOS, 0L);

        api.gardarBorrador(id, viejo).andExpect(status().isConflict())
                .andExpect(content().json(modificada, true));
        api.gardarEdicion(id, viejo).andExpect(status().isConflict())
                .andExpect(content().json(modificada, true));
        api.abrirInscripcion(id, viejo).andExpect(status().isConflict())
                .andExpect(content().json(modificada, true));

        api.detalle(id).andExpect(jsonPath("$.nombre").value("Proba Bonobo"))
                .andExpect(jsonPath("$.estado").value("BORRADOR"))
                .andExpect(jsonPath("$.numBloques").value(1))
                .andExpect(jsonPath("$.version").value(1));
    }

    @Test
    void abrirInscripcionTrasElBorradorDeOtroDesdeLaMismaVersionDaModificadaYSigueEnBorrador()
            throws Exception {
        // los dos organizadores cargaron la versión 0
        api.gardarBorrador(id, cuerpo(6, 4, PUNTOS, 0))
                .andExpect(status().isOk());

        api.abrirInscripcion(id, cuerpo(6, 4, PUNTOS.replace("\"BLOQUE_INTENTO_1\":10",
                        "\"BLOQUE_INTENTO_1\":12"), 0))
                .andExpect(status().isConflict())
                .andExpect(content().json("{\"codigos\":[\"COMPETICION_MODIFICADA\"]}", true));

        api.detalle(id).andExpect(jsonPath("$.estado").value("BORRADOR"))
                .andExpect(jsonPath("$.puntuaciones[?(@.etiqueta=='BLOQUE_INTENTO_1')].puntos").value(10));
    }
}
