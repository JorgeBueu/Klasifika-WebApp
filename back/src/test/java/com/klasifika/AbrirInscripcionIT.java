package com.klasifika;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.klasifika.config.LimpiezaFlywayTest;
import com.klasifika.entity.Competicion;
import com.klasifika.entity.EstadoCompeticion;
import com.klasifika.entity.Organizacion;
import com.klasifika.entity.Rol;
import com.klasifika.repository.CompeticionRepository;
import java.time.LocalDate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

/** RF12: "Abrir inscricións" guarda todo y pasa a INSCRIPCION_ABIERTA en una sola operación. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({LimpiezaFlywayTest.class, DatosPrueba.class})
class AbrirInscripcionIT {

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

    private String estado() {
        return jdbc.queryForObject("select estado from competicion where id = ?", String.class, id);
    }

    private int contar(String tabla) {
        return jdbc.queryForObject("select count(*) from " + tabla + " where competicion_id = ?",
                Integer.class, id);
    }

    @Test
    void conDatosInvalidosDaTodosLosCodigosNoGuardaNadaYSigueEnBorrador() throws Exception {
        String ayer = LocalDate.now().minusDays(3).toString();
        api.categoria(id, "Mixta").andExpect(status().isCreated());
        String puntos = PUNTOS.replace("\"BLOQUE_INTENTO_1\":10", "\"BLOQUE_INTENTO_1\":-5");
        api.abrirInscripcion(id, ClienteApi.config("Proba Bonobo", ayer, 2, 16, 51, puntos, api.version(id)))
                .andExpect(status().isBadRequest())
                .andExpect(content().json("{\"codigos\":[\"FECHA_EVENTO_PASADA\","
                        + "\"NUMERO_PRUEBAS_EXCEDE_MAXIMO\",\"PUNTOS_INVALIDOS\"]}"))
                .andExpect(jsonPath("$.campos.fechaEvento").value("FECHA_EVENTO_PASADA"));

        assertThat(estado()).isEqualTo("BORRADOR");
        assertThat(contar("prueba")).isZero();
        assertThat(api.version(id)).isZero();
    }

    @Test
    void conTodoValidoGuardaPasaAInscripcionAbiertaYSubeLaVersionEnUnaSolaRespuesta() throws Exception {
        api.categoria(id, "Mixta").andExpect(status().isCreated());
        api.abrirInscripcion(id, ClienteApi.config("Copa Bonobo", fecha, 1, 12, 8, PUNTOS, api.version(id)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("INSCRIPCION_ABIERTA"))
                .andExpect(jsonPath("$.version").value(1))
                .andExpect(jsonPath("$.nombre").value("Copa Bonobo"))
                .andExpect(jsonPath("$.personasPorEquipo").value(1))
                .andExpect(jsonPath("$.numBloques").value(12))
                .andExpect(jsonPath("$.numVias").value(8))
                .andExpect(jsonPath("$.puntuaciones[?(@.etiqueta=='VIA_ZONA_3')].puntos").value(20));

        assertThat(estado()).isEqualTo("INSCRIPCION_ABIERTA");
        assertThat(contar("prueba")).isEqualTo(20);
    }

    @Test
    void yaEnInscripcionAbiertaDaTransicionNoPermitidaSinGuardar() throws Exception {
        api.abrirInscripcionCon(id, 6, 4, PUNTOS).andExpect(status().isOk());

        api.abrirInscripcion(id, ClienteApi.config("Otro nombre", fecha, 2, 12, 8, PUNTOS, api.version(id)))
                .andExpect(status().isConflict())
                .andExpect(content().json("{\"codigos\":[\"TRANSICION_NO_PERMITIDA\"]}", true));
        assertThat(jdbc.queryForObject("select nombre from competicion where id = ?", String.class, id))
                .isEqualTo("Proba Bonobo");
        assertThat(contar("prueba")).isEqualTo(10);
    }

    @ParameterizedTest
    @ValueSource(strings = {"EN_CURSO", "FINALIZADA"})
    void enCursoOFinalizadaDaConfiguracionBloqueada(String estado) throws Exception {
        Competicion c = competiciones.findById(id).orElseThrow();
        datos.ponerEstado(c, EstadoCompeticion.valueOf(estado));

        api.abrirInscripcion(id, ClienteApi.config("Proba Bonobo", fecha, 2, 6, 4, PUNTOS, 0L))
                .andExpect(status().isConflict())
                .andExpect(content().json("{\"codigos\":[\"CONFIGURACION_BLOQUEADA\"]}", true));
        assertThat(estado()).isEqualTo(estado);
    }

    /** RF1 (spec 004): sin categorías no se abre la inscripción, y no se guarda nada. */
    @Test
    void sinCategoriasDaSinCategoriasNoGuardaNadaYSigueEnBorrador() throws Exception {
        api.abrirInscripcion(id, ClienteApi.config("Copa Bonobo", fecha, 1, 12, 8, PUNTOS, api.version(id)))
                .andExpect(status().isConflict())
                .andExpect(content().json("{\"codigos\":[\"SIN_CATEGORIAS\"]}", true));

        assertThat(estado()).isEqualTo("BORRADOR");
        assertThat(jdbc.queryForObject("select nombre from competicion where id = ?", String.class, id))
                .isEqualTo("Proba Bonobo");
        assertThat(contar("prueba")).isZero();
        assertThat(api.version(id)).isZero();
    }

    /** Con una categoría basta: no se exigen pruebas ni puntos (RF12 de la 003 sigue para el resto). */
    @Test
    void conUnaCategoriaNoExigePruebasNiPuntos() throws Exception {
        api.categoria(id, "Mixta").andExpect(status().isCreated());
        api.abrirInscripcionCon(id, 0, 0, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("INSCRIPCION_ABIERTA"))
                .andExpect(jsonPath("$.numBloques").value(0))
                .andExpect(jsonPath("$.numVias").value(0))
                .andExpect(jsonPath("$.categorias.length()").value(1));
    }
}
