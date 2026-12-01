package com.klasifika;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.klasifika.config.LimpiezaFlywayTest;
import com.klasifika.entity.Categoria;
import com.klasifika.entity.Competicion;
import com.klasifika.entity.Equipo;
import com.klasifika.entity.EstadoCompeticion;
import com.klasifika.entity.Organizacion;
import com.klasifika.entity.Rol;
import com.klasifika.repository.CompeticionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/**
 * RF11 y RF12: el orden de los errores. Un caso por cada par consecutivo del orden
 * NO_AUTENTICADO, NO_AUTORIZADO, PETICION_INVALIDA, COMPETICION_NO_ENCONTRADA,
 * CONFIGURACION_BLOQUEADA, COMPETICION_NO_EN_BORRADOR / TRANSICION_NO_PERMITIDA,
 * COMPETICION_MODIFICADA y códigos de los datos. Cada caso mezcla dos errores y comprueba que
 * sale el primero (solo).
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({LimpiezaFlywayTest.class, DatosPrueba.class})
class OrdenErroresConfiguracionIT {

    private static final String PUNTOS = ClienteApi.PUNTOS_SAN_GRANITO_MAPA;

    @Autowired private MockMvc mvc;
    @Autowired private DatosPrueba datos;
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

    private static String error(String codigo) {
        return "{\"codigos\":[\"" + codigo + "\"]}";
    }

    private ResultActions guardar(ClienteApi cliente, String modo, long competicionId, String cuerpo)
            throws Exception {
        return switch (modo) {
            case "borrador" -> cliente.gardarBorrador(competicionId, cuerpo);
            case "configuracion" -> cliente.gardarEdicion(competicionId, cuerpo);
            default -> cliente.abrirInscripcion(competicionId, cuerpo);
        };
    }

    private void ponerEstado(EstadoCompeticion estado) {
        datos.ponerEstado(competiciones.findById(id).orElseThrow(), estado);
    }

    private String valido(long version) {
        return ClienteApi.config("Proba Bonobo", fecha, 2, 6, 4, PUNTOS, version);
    }

    /** Cuerpo con datos inválidos (nada coherente) y la versión indicada. */
    private String invalido(String version) {
        return "{\"nombre\":\"\",\"numVias\":51,\"version\":" + version + "}";
    }

    @ParameterizedTest
    @ValueSource(strings = {"borrador", "configuracion", "abrir"})
    void sinVersionYCompeticionInexistenteGanaPeticionInvalida(String modo) throws Exception {
        guardar(api, modo, 999_999_999L, "{\"nombre\":\"X\"}")
                .andExpect(status().isBadRequest()).andExpect(content().json(error("PETICION_INVALIDA"), true));
    }

    @ParameterizedTest
    @ValueSource(strings = {"borrador", "configuracion", "abrir"})
    void versionAbcMasDatosInvalidosGanaPeticionInvalidaSola(String modo) throws Exception {
        guardar(api, modo, id, invalido("\"abc\""))
                .andExpect(status().isBadRequest()).andExpect(content().json(error("PETICION_INVALIDA"), true));
    }

    @ParameterizedTest
    @ValueSource(strings = {"borrador", "configuracion", "abrir"})
    void otraOrganizacionMasEnCursoGana404(String modo) throws Exception {
        ponerEstado(EstadoCompeticion.EN_CURSO);
        Organizacion otra = datos.crearOrganizacion("otra");
        ClienteApi ajeno = new ClienteApi(mvc,
                datos.token(datos.crearUsuario(otra, Rol.ORGANIZADOR, true, "clave")));
        guardar(ajeno, modo, id, valido(0))
                .andExpect(status().isNotFound()).andExpect(content().json(error("COMPETICION_NO_ENCONTRADA")));
    }

    @ParameterizedTest
    @ValueSource(strings = {"borrador", "configuracion", "abrir"})
    void enCursoMasVersionViejaGanaConfiguracionBloqueada(String modo) throws Exception {
        api.gardarBorrador(id, valido(0)).andExpect(status().isOk()); // versión 1
        ponerEstado(EstadoCompeticion.EN_CURSO);
        guardar(api, modo, id, valido(0))
                .andExpect(status().isConflict()).andExpect(content().json(error("CONFIGURACION_BLOQUEADA")));
    }

    @Test
    void borradorEnInscripcionAbiertaMasVersionViejaGanaNoEnBorrador() throws Exception {
        api.categoria(id, "Mixta").andExpect(status().isCreated()); // abrir exige una categoría (RF1, spec 004)
        api.abrirInscripcion(id, valido(0)).andExpect(status().isOk()); // versión 1
        api.gardarBorrador(id, valido(0))
                .andExpect(status().isConflict()).andExpect(content().json(error("COMPETICION_NO_EN_BORRADOR")));
    }

    @Test
    void abrirEnInscripcionAbiertaMasVersionViejaGanaTransicionNoPermitida() throws Exception {
        api.categoria(id, "Mixta").andExpect(status().isCreated()); // abrir exige una categoría (RF1, spec 004)
        api.abrirInscripcion(id, valido(0)).andExpect(status().isOk()); // versión 1
        api.abrirInscripcion(id, valido(0))
                .andExpect(status().isConflict()).andExpect(content().json(error("TRANSICION_NO_PERMITIDA")));
    }

    @ParameterizedTest
    @ValueSource(strings = {"borrador", "configuracion", "abrir"})
    void versionViejaMasDatosInvalidosGanaCompeticionModificadaSola(String modo) throws Exception {
        api.gardarBorrador(id, valido(0)).andExpect(status().isOk()); // versión 1
        guardar(api, modo, id, invalido("0"))
                .andExpect(status().isConflict()).andExpect(content().json(error("COMPETICION_MODIFICADA"), true));
    }

    @Test
    void dentroDeUnDatoLaFechaImposibleDaSoloFechaEventoInvalida() throws Exception {
        api.gardarBorrador(id, ClienteApi.config("Proba Bonobo", "2020-02-30", 2, 6, 4, PUNTOS, 0L))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigos.length()").value(1))
                .andExpect(jsonPath("$.campos.fechaEvento").value("FECHA_EVENTO_INVALIDA"));
    }

    @Test
    void dentroDeUnDatoLaModalidadInvalidaGanaAModalidadConEquipos() throws Exception {
        api.categoria(id, "Mixta").andExpect(status().isCreated()); // abrir exige una categoría (RF1, spec 004)
        api.abrirInscripcion(id, valido(0)).andExpect(status().isOk());
        Competicion c = competiciones.findById(id).orElseThrow();
        Categoria mixta = datos.crearCategoria(c, "Feminina");
        Equipo e = datos.crearEquipoDirecto(c, mixta, "Rocainómanas", datos.codigoUnico());
        datos.crearParticipanteDirecto(e, "Lucía", "4827");
        datos.crearParticipanteDirecto(e, "Marta", "8901");

        // 3 no es una modalidad: solo MODALIDAD_INVALIDA
        api.gardarEdicion(id, ClienteApi.config("Proba Bonobo", fecha, 3, 6, 4, PUNTOS, 1L))
                .andExpect(status().isBadRequest())
                .andExpect(content().json(error("MODALIDAD_INVALIDA")))
                .andExpect(jsonPath("$.campos.personasPorEquipo").value("MODALIDAD_INVALIDA"));
        // 1 sí lo es, y entonces sí sale MODALIDAD_CON_EQUIPOS
        api.gardarEdicion(id, ClienteApi.config("Proba Bonobo", fecha, 1, 6, 4, PUNTOS, 1L))
                .andExpect(status().isConflict()).andExpect(content().json(error("MODALIDAD_CON_EQUIPOS")));
        assertThat(competiciones.findById(id).orElseThrow().getPersonasPorEquipo()).isEqualTo((short) 2);
    }
}
