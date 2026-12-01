package com.klasifika;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.klasifika.CoordinadorBloqueo.Resultado;
import com.klasifika.config.LimpiezaFlywayTest;
import com.klasifika.config.ParticipanteSesion;
import com.klasifika.dto.CambiarEstadoRequest;
import com.klasifika.dto.ConfiguracionRequest;
import com.klasifika.dto.EntradaDto;
import com.klasifika.dto.EquipoRequest;
import com.klasifika.dto.ParticipanteRequest;
import com.klasifika.dto.ResultadosRequest;
import com.klasifika.dto.ResultadosRequest.ResultadoItem;
import com.klasifika.dto.UnirseRequest;
import com.klasifika.entity.Categoria;
import com.klasifika.entity.Competicion;
import com.klasifika.entity.Organizacion;
import com.klasifika.entity.Participante;
import com.klasifika.entity.Rol;
import com.klasifika.entity.TipoPrueba;
import com.klasifika.entity.Usuario;
import com.klasifika.repository.CategoriaRepository;
import com.klasifika.repository.CompeticionRepository;
import com.klasifika.repository.ParticipanteRepository;
import com.klasifika.repository.PruebaRepository;
import com.klasifika.service.CompeticionService;
import com.klasifika.service.ConfiguracionService;
import com.klasifika.service.EntradaService;
import com.klasifika.service.InscripcionService;
import com.klasifika.service.ModoGuardado;
import com.klasifika.service.ParticipanteService;
import com.klasifika.service.ResultadosMonitorService;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.PlatformTransactionManager;

/**
 * RF1, RF2 y RF5 con dos hilos reales contra PostgreSQL (mecánica en {@link CoordinadorBloqueo}):
 * A tiene la fila de la competición bloqueada y hace su cambio; B llega mientras tanto, espera y ve
 * lo que A dejó confirmado. Cada par se prueba en los dos órdenes, y al final no puede quedar
 * ninguna fila huérfana de la competición.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({LimpiezaFlywayTest.class, DatosPrueba.class})
class EliminacionConcurrenciaIT {

    private static final ObjectMapper JSON = new ObjectMapper();
    private static final String ORIGEN = "10.9.9.9";

    @Autowired private MockMvc mvc;
    @Autowired private DatosPrueba datos;
    @Autowired private CompeticionService competicionService;
    @Autowired private ConfiguracionService configuracion;
    @Autowired private InscripcionService inscripcionService;
    @Autowired private EntradaService entradaService;
    @Autowired private ParticipanteService participanteService;
    @Autowired private ResultadosMonitorService resultadosMonitor;
    @Autowired private PruebaRepository pruebas;
    @Autowired private CompeticionRepository competiciones;
    @Autowired private CategoriaRepository categorias;
    @Autowired private ParticipanteRepository participantes;
    @Autowired private PlatformTransactionManager txManager;
    @Autowired private JdbcTemplate jdbc;

    private ExecutorService hilos;
    private CoordinadorBloqueo coordinador;
    private Organizacion org;
    private ClienteApi api;
    private ClienteParticipante cliente;
    private long id;
    private Categoria mixta;
    private String codigo;
    private String tokenLucia;
    private long idLucia;
    private long monitorId;

    @BeforeEach
    void preparar() throws Exception {
        hilos = Executors.newFixedThreadPool(2);
        coordinador = new CoordinadorBloqueo(hilos, txManager, competiciones, jdbc);
        org = datos.crearOrganizacion("bonobo");
        api = new ClienteApi(mvc, datos.token(datos.crearUsuario(org, Rol.ORGANIZADOR, true, "clave")));
        cliente = new ClienteParticipante(mvc);
        id = api.crearCompeticion("Proba Bonobo");
        api.abrirInscripcionCon(id, 6, 4, ClienteApi.PUNTOS_SAN_GRANITO_MAPA).andExpect(status().isOk());
        Competicion comp = competiciones.findById(id).orElseThrow();
        mixta = categorias.findByCompeticionIdOrderByIdAsc(id).get(0);
        codigo = datos.codigoUnico();
        datos.crearEquipoDirecto(comp, mixta, "Croquis", codigo);
        JsonNode lucia = JSON.readTree(cliente.unirse(codigo, "Lucía", "M", "4827")
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString());
        tokenLucia = lucia.get("tokenSesion").asText();
        idLucia = lucia.get("participante").get("participanteId").asLong();
    }

    @AfterEach
    void cerrar() {
        hilos.shutdownNow();
    }

    // --- utilidades ---

    private static String error(String codigo) {
        return "{\"codigos\":[\"" + codigo + "\"]}";
    }

    private <T> Resultado<T> coordinar(Runnable cambioDeA, Callable<T> operacionB) throws Exception {
        return coordinador.coordinar(id, cambioDeA, operacionB);
    }

    private Runnable eliminarDirecto() {
        return () -> competicionService.eliminar(org.getId(), id);
    }

    private Callable<ResultActions> eliminarHttp() {
        return () -> api.eliminar(id);
    }

    private Runnable empezar() {
        return () -> competicionService.cambiarEstado(org.getId(), id, new CambiarEstadoRequest("EN_CURSO", null));
    }

    private Runnable finalizar() {
        return () -> competicionService.cambiarEstado(org.getId(), id, new CambiarEstadoRequest("FINALIZADA", false));
    }

    private int contar(String tabla, String columna, long valor) {
        return jdbc.queryForObject("select count(*) from " + tabla + " where " + columna + " = ?",
                Integer.class, valor);
    }

    private int participantesDe(long competicionId) {
        return jdbc.queryForObject("select count(*) from participante where equipo_id in "
                + "(select id from equipo where competicion_id = ?)", Integer.class, competicionId);
    }

    /** No queda ninguna fila de la competición, ni participantes sueltos en toda la base. */
    private void assertBorrada(long competicionId) {
        assertThat(contar("competicion", "id", competicionId)).isZero();
        assertThat(contar("categoria", "competicion_id", competicionId)).isZero();
        assertThat(contar("prueba", "competicion_id", competicionId)).isZero();
        assertThat(contar("puntuacion", "competicion_id", competicionId)).isZero();
        assertThat(contar("equipo", "competicion_id", competicionId)).isZero();
        assertThat(participantesDe(competicionId)).isZero();
        assertThat(jdbc.queryForObject("select count(*) from participante p where not exists "
                + "(select 1 from equipo e where e.id = p.equipo_id)", Integer.class)).isZero();
    }

    private void assertTodoBorrado() {
        assertBorrada(id);
    }

    private void assertTodoIntacto() {
        assertThat(contar("competicion", "id", id)).isEqualTo(1);
        assertThat(contar("categoria", "competicion_id", id)).isEqualTo(1);
        assertThat(contar("prueba", "competicion_id", id)).isEqualTo(10);
        assertThat(contar("puntuacion", "competicion_id", id)).isEqualTo(7);
        assertThat(contar("equipo", "competicion_id", id)).isEqualTo(1);
        assertThat(participantesDe(id)).isEqualTo(1);
    }

    // --- Empezar ---

    @Test
    void empezarPrimeroYEliminarDespuesDaNoEliminableYSigueTodo() throws Exception {
        Resultado<ResultActions> b = coordinar(empezar(), eliminarHttp());

        assertThat(b.error()).isNull();
        b.valor().andExpect(status().isConflict()).andExpect(content().json(error("COMPETICION_NO_ELIMINABLE")));
        assertTodoIntacto();
    }

    @Test
    void eliminarPrimeroYEmpezarDespuesDaNoEncontrada() throws Exception {
        Resultado<ResultActions> b = coordinar(eliminarDirecto(), () -> api.estado(id, "EN_CURSO"));

        assertThat(b.error()).isNull();
        b.valor().andExpect(status().isNotFound()).andExpect(content().json(error("COMPETICION_NO_ENCONTRADA")));
        assertTodoBorrado();
    }

    // --- Finalizar ---

    @Test
    void finalizarPrimeroYEliminarDespuesBorraTodo() throws Exception {
        empezar().run();

        Resultado<ResultActions> b = coordinar(finalizar(), eliminarHttp());

        assertThat(b.error()).isNull();
        b.valor().andExpect(status().isNoContent());
        assertTodoBorrado();
    }

    // --- Abrir inscripción (competición en BORRADOR) ---

    private long competicionEnBorrador() throws Exception {
        long borrador = api.crearCompeticion("Copa de invierno");
        api.categoria(borrador, "Mixta").andExpect(status().isCreated());
        return borrador;
    }

    private static Map<String, Integer> puntos() {
        return Map.of("BLOQUE_INTENTO_1", 10, "BLOQUE_INTENTO_2", 8, "BLOQUE_INTENTO_3", 5,
                "VIA_ZONA_1", 5, "VIA_ZONA_2", 10, "VIA_ZONA_3", 20, "VIA_SIN_ZONA", 0);
    }

    @Test
    void abrirInscripcionPrimeroYEliminarDespuesBorraTodo() throws Exception {
        long borrador = competicionEnBorrador();
        ConfiguracionRequest datosAbrir = new ConfiguracionRequest("Copa de invierno",
                DatosPrueba.fechaFutura().toString(), 2, 6, 4, 3, 3, puntos(), 0);

        Resultado<ResultActions> b = coordinador.coordinar(borrador,
                () -> configuracion.guardar(org.getId(), borrador, ModoGuardado.ABRIR_INSCRIPCION, datosAbrir),
                () -> api.eliminar(borrador));

        assertThat(b.error()).isNull();
        b.valor().andExpect(status().isNoContent());
        assertBorrada(borrador);
    }

    @Test
    void eliminarPrimeroYAbrirInscripcionDespuesDaNoEncontrada() throws Exception {
        long borrador = competicionEnBorrador();
        String cuerpo = ClienteApi.config("Copa de invierno", DatosPrueba.fechaFutura().toString(), 2, 6, 4,
                ClienteApi.PUNTOS_SAN_GRANITO_MAPA, 0L);

        Resultado<ResultActions> b = coordinador.coordinar(borrador,
                () -> competicionService.eliminar(org.getId(), borrador),
                () -> api.abrirInscripcion(borrador, cuerpo));

        assertThat(b.error()).isNull();
        b.valor().andExpect(status().isNotFound()).andExpect(content().json(error("COMPETICION_NO_ENCONTRADA")));
        assertBorrada(borrador);
    }

    // --- Alta de equipo ---

    @Test
    void altaDeEquipoPrimeroYEliminarDespuesBorraTambienEseEquipo() throws Exception {
        Resultado<ResultActions> b = coordinar(
                () -> inscripcionService.crearEquipo(org.getId(), id, new EquipoRequest("Rocainómanas", mixta.getId(), null)),
                eliminarHttp());

        assertThat(b.error()).isNull();
        b.valor().andExpect(status().isNoContent());
        assertTodoBorrado();
    }

    @Test
    void eliminarPrimeroYAltaDeEquipoDespuesDaNoEncontrada() throws Exception {
        Resultado<ResultActions> b = coordinar(eliminarDirecto(),
                () -> api.crearEquipo(id, "Rocainómanas", mixta.getId()));

        assertThat(b.error()).isNull();
        b.valor().andExpect(status().isNotFound()).andExpect(content().json(error("COMPETICION_NO_ENCONTRADA")));
        assertTodoBorrado();
    }

    // --- "Unirme ao equipo" ---

    @Test
    void unirsePrimeroYEliminarDespuesBorraAlNuevoYSuSesionYaNoVale() throws Exception {
        EntradaDto[] entrada = new EntradaDto[1];

        Resultado<ResultActions> b = coordinar(
                () -> entrada[0] = entradaService.unirse(new UnirseRequest(codigo, "Marta", null, "8901"), ORIGEN),
                eliminarHttp());

        assertThat(b.error()).isNull();
        b.valor().andExpect(status().isNoContent());
        assertTodoBorrado();
        cliente.yo(entrada[0].tokenSesion()).andExpect(status().isUnauthorized())
                .andExpect(content().json(error("SESION_NO_VALIDA")));
    }

    @Test
    void eliminarPrimeroYUnirseDespuesDaCodigoNoValido() throws Exception {
        Resultado<ResultActions> b = coordinar(eliminarDirecto(),
                () -> new ClienteParticipante(mvc).unirse(codigo, "Marta", null, "8901"));

        assertThat(b.error()).isNull();
        b.valor().andExpect(status().isNotFound()).andExpect(content().json(error("CODIGO_NO_VALIDO")));
        assertTodoBorrado();
    }

    // --- Corregir la talla ---

    @Test
    void corregirTallaPrimeroYEliminarDespuesSeGuardaYSeBorra() throws Exception {
        Participante lucia = participantes.findById(idLucia).orElseThrow();
        ParticipanteSesion sesion = new ParticipanteSesion(idLucia, lucia.getEquipo().getId(), id,
                lucia.getHashTokenSesion());

        Resultado<ResultActions> b = coordinar(
                () -> participanteService.corregirDatos(sesion, new ParticipanteRequest("Lucía", "S")),
                eliminarHttp());

        assertThat(b.error()).isNull();
        b.valor().andExpect(status().isNoContent());
        assertTodoBorrado();
    }

    @Test
    void eliminarPrimeroYCorregirTallaDespuesDaSesionNoValida() throws Exception {
        Resultado<ResultActions> b = coordinar(eliminarDirecto(),
                () -> new ClienteParticipante(mvc).corregirYo(tokenLucia,
                        "{\"nombre\":\"Lucía\",\"tallaCamiseta\":\"S\"}"));

        assertThat(b.error()).isNull();
        b.valor().andExpect(status().isUnauthorized()).andExpect(content().json(error("SESION_NO_VALIDA")));
        assertTodoBorrado();
    }

    // --- Dos eliminaciones ---

    @Test
    void dosEliminacionesUnaBorraYLaOtraDaNoEncontrada() throws Exception {
        Resultado<ResultActions> b = coordinar(eliminarDirecto(), eliminarHttp());

        assertThat(b.error()).isNull();
        b.valor().andExpect(status().isNotFound()).andExpect(content().json(error("COMPETICION_NO_ENCONTRADA")));
        assertTodoBorrado();
    }

    // --- Resultados de un monitor y eliminar al participante (spec 005, RF35) ---

    private int resultados(long participanteId) {
        return contar("resultado", "participante_id", participanteId);
    }

    private int resultadosHuerfanos() {
        return jdbc.queryForObject("select count(*) from resultado r where not exists "
                + "(select 1 from participante p where p.id = r.participante_id)", Integer.class);
    }

    /** Competición EN_CURSO con la vía 1 de Uxía; devuelve el cliente de Uxía y deja a Lucía sin resultados. */
    private ClienteApi conMonitorEnCurso() throws Exception {
        empezar().run();
        Usuario uxia = datos.crearMonitor(org, "uxia" + UUID.randomUUID().toString().substring(0, 8));
        datos.asignarVia(pruebas.findByCompeticionIdAndTipoOrderByNumeroAsc(id, TipoPrueba.VIA).get(0), uxia);
        monitorId = uxia.getId();
        return new ClienteApi(mvc, datos.token(uxia));
    }

    private long viaDeUxia() {
        return pruebas.findByCompeticionIdAndTipoOrderByNumeroAsc(id, TipoPrueba.VIA).get(0).getId();
    }

    @Test
    void elMonitorRegistraPrimeroYEliminarDespuesBorraElResultadoConElParticipante() throws Exception {
        ClienteApi uxia = conMonitorEnCurso();
        long equipoId = participantes.findById(idLucia).orElseThrow().getEquipo().getId();

        Resultado<ResultActions> b = coordinar(
                () -> resultadosMonitor.registrar(org.getId(), monitorId, id, viaDeUxia(),
                        new ResultadosRequest(List.of(new ResultadoItem(idLucia, "VIA_ZONA_2")))),
                () -> api.eliminarParticipante(id, equipoId, idLucia));

        assertThat(b.error()).isNull();
        b.valor().andExpect(status().isNoContent());
        assertThat(resultados(idLucia)).as("se borra con ella").isZero();
        assertThat(resultadosHuerfanos()).isZero();
        assertThat(uxia).isNotNull();
    }

    @Test
    void eliminarPrimeroYElMonitorRegistraDespuesDaParticipanteNoEncontradoSinFilasHuerfanas() throws Exception {
        ClienteApi uxia = conMonitorEnCurso();
        long equipoId = participantes.findById(idLucia).orElseThrow().getEquipo().getId();

        Resultado<ResultActions> b = coordinar(
                () -> inscripcionService.eliminarParticipante(org.getId(), id, equipoId, idLucia),
                () -> uxia.monitorRegistrar(id, viaDeUxia(), ClienteApi.items(idLucia, "VIA_ZONA_2")));

        assertThat(b.error()).isNull();
        b.valor().andExpect(status().isNotFound()).andExpect(content().json(error("PARTICIPANTE_NO_ENCONTRADO")));
        assertThat(resultados(idLucia)).isZero();
        assertThat(resultadosHuerfanos()).isZero();
    }
}
