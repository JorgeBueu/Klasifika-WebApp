package com.klasifika;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assumptions.assumeThat;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.klasifika.CoordinadorBloqueo.Resultado;
import com.klasifika.config.LimpiezaFlywayTest;

import com.klasifika.dto.CambiarEstadoRequest;
import com.klasifika.dto.ConfiguracionRequest;
import com.klasifika.dto.EquipoDto;
import com.klasifika.dto.EquipoRequest;
import com.klasifika.dto.PinNovoRequest;
import com.klasifika.dto.UnirseRequest;
import com.klasifika.dto.XaEstouRequest;
import com.klasifika.entity.Categoria;
import com.klasifika.entity.Competicion;
import com.klasifika.entity.Equipo;
import com.klasifika.entity.EstadoCompeticion;
import com.klasifika.entity.Organizacion;
import com.klasifika.entity.Participante;
import com.klasifika.entity.Rol;
import com.klasifika.error.NegocioException;
import com.klasifika.repository.CompeticionRepository;
import com.klasifika.repository.EquipoRepository;
import com.klasifika.repository.ParticipanteRepository;
import com.klasifika.service.CategoriaService;
import com.klasifika.service.CompeticionService;
import com.klasifika.service.ConfiguracionService;
import com.klasifika.service.ModoGuardado;
import com.klasifika.service.EntradaService;
import com.klasifika.service.GeneradorCodigoEquipo;
import com.klasifika.service.InscripcionService;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.PlatformTransactionManager;

/**
 * RF15 y RF33 con hilos reales contra PostgreSQL. Dos tipos de prueba:
 * <ul>
 *   <li>"Coordinadas" (CoordinadorBloqueo): A tiene la fila de la competición bloqueada y hace su
 *       cambio; B llega mientras tanto, espera y debe ver el resultado ya confirmado de A. Cada par
 *       de operaciones se prueba en los dos órdenes.</li>
 *   <li>"A lo bruto": muchos hilos a la vez contra la misma operación, con un latch de salida.</li>
 * </ul>
 * El generador de códigos es un mock (por defecto, códigos aleatorios) para poder forzar la
 * colisión de códigos de la última prueba.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({LimpiezaFlywayTest.class, DatosPrueba.class})
class InscripcionConcurrenciaIT {

    private static final ObjectMapper JSON = new ObjectMapper();
    private static final String ORIGEN = "10.9.9.9";
    private static final String PIN_MARTA = "8901";
    private static final String PIN_MALO = "0852";

    @Autowired private MockMvc mvc;
    @Autowired private DatosPrueba datos;
    @Autowired private EntradaService entradaService;
    @Autowired private InscripcionService inscripcionService;
    @Autowired private CompeticionService competicionService;
    @Autowired private ConfiguracionService configuracionService;
    @Autowired private CategoriaService categoriaService;
    @Autowired private CompeticionRepository competiciones;
    @Autowired private EquipoRepository equipos;
    @Autowired private ParticipanteRepository participantes;
    @Autowired private PlatformTransactionManager txManager;
    @Autowired private JdbcTemplate jdbc;
    @MockitoBean private GeneradorCodigoEquipo generador;

    private ExecutorService hilos;
    private CoordinadorBloqueo coordinador;
    private Organizacion org;
    private ClienteApi api;
    private Competicion comp;
    private Categoria mixta;
    private Equipo equipo;
    private String codigo;
    private ClienteParticipante cliente;
    private long idLucia;
    private String tokenLucia;

    @BeforeEach
    void preparar() throws Exception {
        when(generador.nuevo()).thenAnswer(inv -> datos.codigoUnico());
        hilos = Executors.newFixedThreadPool(2);
        coordinador = new CoordinadorBloqueo(hilos, txManager, competiciones, jdbc);
        org = datos.crearOrganizacion("bonobo");
        api = new ClienteApi(mvc, datos.token(datos.crearUsuario(org, Rol.ORGANIZADOR, true, "clave")));
        comp = datos.crearCompeticion(org, "San Granito 2027", LocalDate.of(2027, 6, 19));
        mixta = datos.crearCategoria(comp, "Mixta");
        datos.ponerEstado(comp, EstadoCompeticion.INSCRIPCION_ABIERTA);
        codigo = datos.codigoUnico();
        equipo = datos.crearEquipoDirecto(comp, mixta, "Rocainómanas", codigo);
        cliente = new ClienteParticipante(mvc);
        JsonNode lucia = leer(cliente.unirse(codigo, "Lucía", "M", "4827").andExpect(status().isCreated()));
        idLucia = lucia.get("participante").get("participanteId").asLong();
        tokenLucia = lucia.get("tokenSesion").asText();
    }

    @AfterEach
    void cerrar() {
        hilos.shutdownNow();
    }

    // --- utilidades ---

    private static String error(String codigo) {
        return "{\"codigos\":[\"" + codigo + "\"]}";
    }

    private static JsonNode leer(ResultActions r) throws Exception {
        return JSON.readTree(r.andReturn().getResponse().getContentAsString());
    }

    private static long idDe(ResultActions entrada) throws Exception {
        return leer(entrada).get("participante").get("participanteId").asLong();
    }

    private <T> Resultado<T> coordinar(Runnable cambioDeA, Callable<T> operacionB) throws Exception {
        return coordinador.coordinar(comp.getId(), cambioDeA, operacionB);
    }

    private Participante participante(long id) {
        return participantes.findById(id).orElseThrow();
    }

    private long contarParticipantes() {
        return participantes.countByEquipoId(equipo.getId());
    }

    private String estadoCompeticion() {
        return jdbc.queryForObject("select estado from competicion where id = ?", String.class, comp.getId());
    }

    private static void assertError(Throwable t, String codigoEsperado) {
        assertThat(t).isInstanceOf(NegocioException.class);
        assertThat(((NegocioException) t).getCodigos()).containsExactly(codigoEsperado);
    }

    private static String cuerpoDe(ResultActions r) throws Exception {
        return r.andReturn().getResponse().getContentAsString();
    }

    private Callable<ResultActions> unirseHttp(String codigoEquipo, String nombre, String pin) {
        return () -> new ClienteParticipante(mvc).unirse(codigoEquipo, nombre, null, pin);
    }

    private Runnable unirseDirecto(String codigoEquipo, String nombre, String pin) {
        return () -> entradaService.unirse(new UnirseRequest(codigoEquipo, nombre, null, pin), ORIGEN);
    }

    private Runnable finalizar() {
        return () -> competicionService.cambiarEstado(org.getId(), comp.getId(), new CambiarEstadoRequest("FINALIZADA", false));
    }

    // --- última plaza ---

    @Test
    void ultimaPlazaCoordinadaElSegundoEnLlegarVeElEquipoCompleto() throws Exception {
        Resultado<ResultActions> b = coordinar(unirseDirecto(codigo, "Marta", PIN_MARTA),
                unirseHttp(codigo, "Noa", "3718"));

        assertThat(b.error()).isNull();
        b.valor().andExpect(status().isConflict()).andExpect(content().json(error("EQUIPO_COMPLETO")));
        assertThat(contarParticipantes()).isEqualTo(2);
    }

    @Test
    void ultimaPlazaALoBrutoOchoEntradasAlaVezDejanExactamenteDosParticipantes() throws Exception {
        int intentos = 8;
        ExecutorService pool = Executors.newFixedThreadPool(intentos);
        CountDownLatch salida = new CountDownLatch(1);
        List<Future<Integer>> resultados = new ArrayList<>();
        for (int i = 0; i < intentos; i++) {
            String nombre = "Persona " + i;
            resultados.add(pool.submit(() -> {
                salida.await();
                return new ClienteParticipante(mvc).unirse(codigo, nombre, null, "3718")
                        .andReturn().getResponse().getStatus();
            }));
        }
        salida.countDown();
        int creados = 0;
        int completos = 0;
        for (Future<Integer> f : resultados) {
            int estado = f.get(CoordinadorBloqueo.TIMEOUT_SEGUNDOS, TimeUnit.SECONDS);
            if (estado == 201) {
                creados++;
            } else if (estado == 409) {
                completos++;
            }
        }
        pool.shutdownNow();

        assertThat(creados).isEqualTo(1);
        assertThat(completos).isEqualTo(intentos - 1);
        assertThat(contarParticipantes()).isEqualTo(2);
    }

    // --- entrada y paso a FINALIZADA ---

    @Test
    void entradaPrimeroYFinalizadaDespuesLaEntradaQuedaYSuSesionYaEsFinalizada() throws Exception {
        datos.ponerEstado(comp, EstadoCompeticion.EN_CURSO);

        Resultado<?> b = coordinar(unirseDirecto(codigo, "Marta", PIN_MARTA), () -> {
            finalizar().run();
            return null;
        });

        assertThat(b.error()).isNull();
        assertThat(estadoCompeticion()).isEqualTo("FINALIZADA");
        assertThat(contarParticipantes()).isEqualTo(2);
        // la sesión de Marta existe pero la competición ya terminó (D8)
        assertThat(participantes.findByEquipoIdOrderByFechaAltaAscIdAsc(equipo.getId()).get(1)
                .getHashTokenSesion()).isNotNull();
    }

    @Test
    void finalizadaPrimeroYEntradaDespuesLaEntradaEsCerradaYNoCreaNada() throws Exception {
        datos.ponerEstado(comp, EstadoCompeticion.EN_CURSO);

        Resultado<ResultActions> b = coordinar(finalizar(), unirseHttp(codigo, "Marta", PIN_MARTA));

        assertThat(b.error()).isNull();
        b.valor().andExpect(status().isConflict()).andExpect(content().json(error("ENTRADA_CERRADA")));
        assertThat(contarParticipantes()).isEqualTo(1);
    }

    @Test
    void altaDeEquipoYFinalizadaEnLosDosOrdenes() throws Exception {
        datos.ponerEstado(comp, EstadoCompeticion.EN_CURSO);

        // A finaliza, B da de alta: INSCRIPCION_CERRADA y ningún equipo nuevo
        Resultado<ResultActions> b = coordinar(finalizar(), () -> api.crearEquipo(comp.getId(), "Croquis", mixta.getId()));
        b.valor().andExpect(status().isConflict()).andExpect(content().json(error("INSCRIPCION_CERRADA")));
        assertThat(equipos.listarConCategoria(comp.getId())).hasSize(1);
    }

    @Test
    void altaDeEquipoPrimeroYFinalizadaDespuesElEquipoQuedaCreado() throws Exception {
        datos.ponerEstado(comp, EstadoCompeticion.EN_CURSO);

        Resultado<?> b = coordinar(
                () -> inscripcionService.crearEquipo(org.getId(), comp.getId(), new EquipoRequest("Croquis", mixta.getId(), null)),
                () -> {
                    finalizar().run();
                    return null;
                });

        assertThat(b.error()).isNull();
        assertThat(estadoCompeticion()).isEqualTo("FINALIZADA");
        assertThat(equipos.listarConCategoria(comp.getId())).hasSize(2);
    }

    // --- cambio de modalidad y altas ---

    /**
     * Pasa la competición a individual con el guardado único (RF11): los mismos datos de la
     * competición, la modalidad en 1 y la versión que hay guardada en ese momento.
     */
    private Runnable pasarAIndividual() {
        return () -> {
            long version = jdbc.queryForObject("select version from competicion where id = ?",
                    Long.class, comp.getId());
            configuracionService.guardar(org.getId(), comp.getId(), ModoGuardado.EDICION,
                    new ConfiguracionRequest(comp.getNombre(), comp.getFechaEvento().toString(), 1, 0, 0, 3, 3,
                            Map.of("BLOQUE_INTENTO_1", 0, "BLOQUE_INTENTO_2", 0, "BLOQUE_INTENTO_3", 0,
                                    "VIA_ZONA_1", 0, "VIA_ZONA_2", 0, "VIA_ZONA_3", 0, "VIA_SIN_ZONA", 0),
                            version));
        };
    }

    /** RF14 (spec 004): sin equipos, el cambio de modalidad entra y el alta posterior usa la nueva. */
    @Test
    void cambioDeModalidadSinEquiposPrimeroYAltaDespuesCreaLaInscripcionConLaModalidadNueva()
            throws Exception {
        // la base de datos se limpia al crear cada contexto, no entre clases: pueden quedar resultados de otra clase
        jdbc.update("delete from resultado");
        participantes.deleteAll();
        equipos.deleteAll();

        Resultado<ResultActions> b = coordinar(pasarAIndividual(),
                () -> api.crearEquipo(comp.getId(), "Pés de Gato", mixta.getId()));

        assertThat(b.error()).isNull();
        b.valor().andExpect(status().isCreated());
        assertThat(competiciones.findById(comp.getId()).orElseThrow().getPersonasPorEquipo()).isEqualTo((short) 1);
        assertThat(equipos.listarConCategoria(comp.getId())).hasSize(1);
    }

    /** RF14: con el alta ya confirmada (aunque no tenga personas) la modalidad no se cambia. */
    @Test
    void altaPrimeroYCambioDeModalidadDespuesEsModalidadConEquipos() throws Exception {
        // la base de datos se limpia al crear cada contexto, no entre clases: pueden quedar resultados de otra clase
        jdbc.update("delete from resultado");
        participantes.deleteAll();
        equipos.deleteAll();

        Resultado<?> b = coordinar(
                () -> inscripcionService.crearEquipo(org.getId(), comp.getId(),
                        new EquipoRequest("Pés de Gato", mixta.getId(), null)),
                () -> {
                    pasarAIndividual().run();
                    return null;
                });

        assertError(b.error(), "MODALIDAD_CON_EQUIPOS");
        assertThat(equipos.listarConCategoria(comp.getId())).hasSize(1);
        assertThat(competiciones.findById(comp.getId()).orElseThrow().getPersonasPorEquipo()).isEqualTo((short) 2);
    }

    // --- eliminar la categoría y dar de alta un equipo en ella ---

    @Test
    void eliminarMixtaPrimeroYAltaDespuesEsCategoriaNoEncontrada() throws Exception {
        // Mixta sin equipos y con una segunda categoría (con la inscripción abierta no puede ser la
        // última, RF4 de la 004): así se puede eliminar (primero los participantes, luego los equipos)
        datos.crearCategoria(comp, "Feminina");
        // la base de datos se limpia al crear cada contexto, no entre clases: pueden quedar resultados de otra clase
        jdbc.update("delete from resultado");
        participantes.deleteAll();
        equipos.deleteAll();

        Resultado<ResultActions> b = coordinar(
                () -> categoriaService.eliminar(org.getId(), comp.getId(), mixta.getId()),
                () -> api.crearEquipo(comp.getId(), "Pés de Gato", mixta.getId()));

        assertThat(b.error()).isNull();
        b.valor().andExpect(status().isNotFound()).andExpect(content().json(error("CATEGORIA_NO_ENCONTRADA")));
        assertThat(equipos.listarConCategoria(comp.getId())).isEmpty();
    }

    @Test
    void altaDePesDeGatoPrimeroYEliminarMixtaDespuesEsCategoriaConEquipos() throws Exception {
        Resultado<?> b = coordinar(
                () -> inscripcionService.crearEquipo(org.getId(), comp.getId(),
                        new EquipoRequest("Pés de Gato", mixta.getId(), null)),
                () -> {
                    categoriaService.eliminar(org.getId(), comp.getId(), mixta.getId());
                    return null;
                });

        assertError(b.error(), "CATEGORIA_CON_EQUIPOS");
        assertThat(equipos.listarConCategoria(comp.getId())).hasSize(2);
        assertThat(jdbc.queryForObject("select count(*) from categoria where id = ?", Integer.class, mixta.getId()))
                .isEqualTo(1);
    }

    // --- Cambiar código y entrada con el código anterior ---

    @Test
    void cambiarCodigoPrimeroYEntradaConElAnteriorDespuesEsCodigoNoValido() throws Exception {
        Resultado<ResultActions> b = coordinar(
                () -> inscripcionService.cambiarCodigo(org.getId(), comp.getId(), equipo.getId()),
                unirseHttp(codigo, "Marta", PIN_MARTA));

        assertThat(b.error()).isNull();
        b.valor().andExpect(status().isNotFound()).andExpect(content().json(error("CODIGO_NO_VALIDO")));
        assertThat(contarParticipantes()).isEqualTo(1);
        assertThat(equipos.existsByCodigo(codigo)).isFalse();
    }

    @Test
    void entradaPrimeroYCambiarCodigoDespuesLaSesionSigueValiendo() throws Exception {
        Resultado<?> b = coordinar(unirseDirecto(codigo, "Marta", PIN_MARTA), () -> inscripcionService
                .cambiarCodigo(org.getId(), comp.getId(), equipo.getId()));

        assertThat(b.error()).isNull();
        assertThat(contarParticipantes()).isEqualTo(2);
        Participante marta = participantes.findByEquipoIdOrderByFechaAltaAscIdAsc(equipo.getId()).get(1);
        assertThat(marta.getHashTokenSesion()).isNotNull();
        assertThat(equipos.existsByCodigo(codigo)).isFalse();
    }

    @Test
    void dosCambiosDeCodigoSimultaneosGanaElUltimoYElPrimeroYaNoDaAcceso() throws Exception {
        String[] primero = new String[1];

        Resultado<EquipoDto> b = coordinar(
                () -> primero[0] = inscripcionService
                        .cambiarCodigo(org.getId(), comp.getId(), equipo.getId()).codigo(),
                () -> inscripcionService.cambiarCodigo(org.getId(), comp.getId(), equipo.getId()));

        assertThat(b.error()).isNull();
        String segundo = b.valor().codigo();
        assertThat(segundo).isNotEqualTo(primero[0]);
        // el código vigente es el de la segunda operación; el original y el de la primera ya no existen
        assertThat(equipos.findById(equipo.getId()).orElseThrow().getCodigo()).isEqualTo(segundo);
        assertThat(equipos.existsByCodigo(primero[0])).isFalse();
        assertThat(equipos.existsByCodigo(codigo)).isFalse();
        new ClienteParticipante(mvc).unirse(primero[0], "Marta", null, PIN_MARTA)
                .andExpect(status().isNotFound()).andExpect(content().json(error("CODIGO_NO_VALIDO")));
        new ClienteParticipante(mvc).unirse(segundo, "Marta", null, PIN_MARTA).andExpect(status().isCreated());
    }

    // --- eliminar una categoría y mover un equipo a ella ---

    @Test
    void moverEquipoAlaCategoriaPrimeroYEliminarlaDespuesEsCategoriaConEquipos() throws Exception {
        Categoria senior = datos.crearCategoria(comp, "Sénior");

        Resultado<?> b = coordinar(
                () -> inscripcionService.editarEquipo(org.getId(), comp.getId(), equipo.getId(),
                        new EquipoRequest("Rocainómanas", senior.getId(), null)),
                () -> {
                    categoriaService.eliminar(org.getId(), comp.getId(), senior.getId());
                    return null;
                });

        assertError(b.error(), "CATEGORIA_CON_EQUIPOS");
        assertThat(jdbc.queryForObject("select count(*) from categoria where id = ?", Integer.class, senior.getId()))
                .isEqualTo(1);
        assertThat(equipos.findById(equipo.getId()).orElseThrow().getCategoria().getId()).isEqualTo(senior.getId());
    }

    @Test
    void eliminarLaCategoriaPrimeroYMoverElEquipoDespuesEsCategoriaNoEncontrada() throws Exception {
        Categoria senior = datos.crearCategoria(comp, "Sénior");

        Resultado<?> b = coordinar(
                () -> categoriaService.eliminar(org.getId(), comp.getId(), senior.getId()),
                () -> inscripcionService.editarEquipo(org.getId(), comp.getId(), equipo.getId(),
                        new EquipoRequest("Rocainómanas", senior.getId(), null)));

        assertError(b.error(), "CATEGORIA_NO_ENCONTRADA");
        assertThat(jdbc.queryForObject("select count(*) from categoria where id = ?", Integer.class, senior.getId()))
                .isZero();
        // el equipo sigue en su categoría de siempre, nunca en una borrada
        assertThat(equipos.findById(equipo.getId()).orElseThrow().getCategoria().getId()).isEqualTo(mixta.getId());
    }

    // --- Restablecer PIN y entrada con el PIN propio ---

    @Test
    void restablecerPrimeroYEntradaConElPinPropioDespuesNoDejaSesionAbierta() throws Exception {
        long idMarta = idDe(cliente.unirse(codigo, "Marta", null, PIN_MARTA).andExpect(status().isCreated()));

        Resultado<ResultActions> b = coordinar(
                () -> inscripcionService.restablecerPin(org.getId(), comp.getId(), equipo.getId(), idMarta),
                () -> new ClienteParticipante(mvc).xaEstou(codigo, idMarta, PIN_MARTA));

        assertThat(b.error()).isNull();
        b.valor().andExpect(status().isUnauthorized()).andExpect(content().json(error("PIN_INCORRECTO")));
        Participante marta = participante(idMarta);
        assertThat(marta.getHashTokenSesion()).isNull();
        assertThat(marta.isPinTemporal()).isTrue();
    }

    @Test
    void entradaConElPinPropioPrimeroYRestablecerDespuesNoDejaSesionAbierta() throws Exception {
        long idMarta = idDe(cliente.unirse(codigo, "Marta", null, PIN_MARTA).andExpect(status().isCreated()));

        Resultado<?> b = coordinar(
                () -> entradaService.xaEstou(new XaEstouRequest(codigo, idMarta, PIN_MARTA), ORIGEN),
                () -> inscripcionService.restablecerPin(org.getId(), comp.getId(), equipo.getId(), idMarta));

        assertThat(b.error()).isNull();
        Participante marta = participante(idMarta);
        assertThat(marta.getHashTokenSesion()).isNull();
        assertThat(marta.isPinTemporal()).isTrue();
    }

    @Test
    void dosRestablecimientosSimultaneosSoloValeElUltimo() throws Exception {
        long idMarta = idDe(cliente.unirse(codigo, "Marta", null, PIN_MARTA).andExpect(status().isCreated()));
        String[] primero = new String[1];

        Resultado<String> b = coordinar(
                () -> primero[0] = inscripcionService
                        .restablecerPin(org.getId(), comp.getId(), equipo.getId(), idMarta).pinTemporal(),
                () -> inscripcionService.restablecerPin(org.getId(), comp.getId(), equipo.getId(), idMarta)
                        .pinTemporal());

        assertThat(b.error()).isNull();
        String segundo = b.valor();
        assumeThat(segundo).as("los dos PIN temporales coinciden una de cada ~10.000 veces").isNotEqualTo(primero[0]);
        new ClienteParticipante(mvc).xaEstou(codigo, idMarta, primero[0])
                .andExpect(status().isUnauthorized()).andExpect(content().json(error("PIN_INCORRECTO")));
        new ClienteParticipante(mvc).xaEstou(codigo, idMarta, segundo)
                .andExpect(status().isOk()).andExpect(jsonPath("$.debeElegirPin").value(true));
    }

    // --- dos elecciones de PIN nuevo ---

    @Test
    void dosEleccionesDePinNuevoLaSegundaEsPinIncorrecto() throws Exception {
        long idMarta = idDe(cliente.unirse(codigo, "Marta", null, PIN_MARTA).andExpect(status().isCreated()));
        String temporal = inscripcionService.restablecerPin(org.getId(), comp.getId(), equipo.getId(), idMarta)
                .pinTemporal();

        Resultado<ResultActions> b = coordinar(
                () -> entradaService.elegirPinNovo(new PinNovoRequest(codigo, idMarta, temporal, "3718"), ORIGEN),
                () -> new ClienteParticipante(mvc).pinNovo(codigo, idMarta, temporal, "5926"));

        assertThat(b.error()).isNull();
        b.valor().andExpect(status().isUnauthorized()).andExpect(content().json(error("PIN_INCORRECTO")));
        // el PIN que vale es el de la primera elección
        new ClienteParticipante(mvc).xaEstou(codigo, idMarta, "3718").andExpect(status().isOk())
                .andExpect(jsonPath("$.debeElegirPin").value(false));
        new ClienteParticipante(mvc).xaEstou(codigo, idMarta, "5926").andExpect(status().isUnauthorized());
    }

    // --- el "recheck" de la sesión en corregirDatos (D6) ---

    @Test
    void siLaSesionSeSustituyeMientrasSeCorrigenLosDatosLaCorreccionSeRechaza() throws Exception {
        // B (Lucía, con su token) pasa el filtro de seguridad y espera el bloqueo; A (otro móvil
        // de Lucía, "Xa estou no equipo" real) lo tiene y cambia el resumen de la sesión.
        Resultado<ResultActions> b = coordinar(
                () -> entradaService.xaEstou(new XaEstouRequest(codigo, idLucia, "4827"), ORIGEN),
                () -> cliente.corregirYo(tokenLucia, "{\"nombre\":\"Lucía R.\",\"tallaCamiseta\":\"S\"}"));

        assertThat(b.error()).isNull();
        b.valor().andExpect(status().isUnauthorized()).andExpect(content().json(error("SESION_NO_VALIDA")));
        Participante lucia = participante(idLucia);
        assertThat(lucia.getNombre()).isEqualTo("Lucía");
        assertThat(lucia.getTallaCamiseta().name()).isEqualTo("M");
    }

    @Test
    void siLaCompeticionFinalizaMientrasSeCorrigenLosDatosLaCorreccionEsEdicionCerrada() throws Exception {
        datos.ponerEstado(comp, EstadoCompeticion.EN_CURSO);

        Resultado<ResultActions> b = coordinar(finalizar(),
                () -> cliente.corregirYo(tokenLucia, "{\"nombre\":\"Lucía R.\",\"tallaCamiseta\":\"S\"}"));

        assertThat(b.error()).isNull();
        // spec 010: recién finalizada hay periodo de solo lectura, no SESION_FINALIZADA
        b.valor().andExpect(status().isConflict()).andExpect(content().json(error("EDICION_PARTICIPANTE_CERRADA")));
        assertThat(participante(idLucia).getNombre()).isEqualTo("Lucía");
    }

    // --- 20 PIN erróneos a la vez ---

    @Test
    void veintePinErroneosAlaVezDanCuatroIncorrectosYDieciseisBloqueados() throws Exception {
        long idMarta = idDe(cliente.unirse(codigo, "Marta", null, PIN_MARTA).andExpect(status().isCreated()));
        int intentos = 20;
        ExecutorService pool = Executors.newFixedThreadPool(intentos);
        CountDownLatch salida = new CountDownLatch(1);
        List<Future<Integer>> resultados = new ArrayList<>();
        for (int i = 0; i < intentos; i++) {
            resultados.add(pool.submit(() -> {
                salida.await();
                return new ClienteParticipante(mvc).xaEstou(codigo, idMarta, PIN_MALO)
                        .andReturn().getResponse().getStatus();
            }));
        }
        salida.countDown();
        int incorrectos = 0;
        int bloqueados = 0;
        for (Future<Integer> f : resultados) {
            int estado = f.get(CoordinadorBloqueo.TIMEOUT_SEGUNDOS, TimeUnit.SECONDS);
            if (estado == 401) {
                incorrectos++;
            } else if (estado == 423) {
                bloqueados++;
            }
        }
        pool.shutdownNow();

        assertThat(incorrectos).isEqualTo(4);
        assertThat(bloqueados).isEqualTo(16);
        Participante marta = participante(idMarta);
        assertThat(marta.getBloqueosPinSeguidos()).isEqualTo((short) 1);
        assertThat(marta.getIntentosPinFallidos()).isZero();
    }

    // --- colisión de códigos entre dos altas simultáneas (D2) ---

    @Test
    void dosAltasSimultaneasConElMismoCodigoDelGeneradorSeCreanConCodigosDistintosYSinError() throws Exception {
        Competicion copa = datos.crearCompeticion(org, "Copa", LocalDate.of(2027, 7, 1));
        Categoria catCopa = datos.crearCategoria(copa, "Mixta");
        datos.ponerEstado(copa, EstadoCompeticion.INSCRIPCION_ABIERTA);
        String repetido = datos.codigoUnico();
        String segundoCodigo = datos.codigoUnico();
        String tercerCodigo = datos.codigoUnico();
        // Las dos primeras llamadas esperan una a la otra y devuelven el mismo código: así las dos
        // pasan la comprobación previa (existsByCodigo) antes de que ninguna inserte. Las siguientes
        // (el reintento de la que pierda la carrera) dan códigos distintos.
        CyclicBarrier barrera = new CyclicBarrier(2);
        AtomicInteger llamadas = new AtomicInteger();
        when(generador.nuevo()).thenAnswer(inv -> {
            int n = llamadas.incrementAndGet();
            if (n <= 2) {
                barrera.await(CoordinadorBloqueo.TIMEOUT_SEGUNDOS, TimeUnit.SECONDS);
                return repetido;
            }
            return n == 3 ? segundoCodigo : tercerCodigo;
        });
        ExecutorService pool = Executors.newFixedThreadPool(2);
        Future<ResultActions> a = pool.submit(() -> api.crearEquipo(comp.getId(), "Croquis", mixta.getId()));
        Future<ResultActions> b = pool.submit(() -> api.crearEquipo(copa.getId(), "Croquis", catCopa.getId()));

        ResultActions ra = a.get(CoordinadorBloqueo.TIMEOUT_SEGUNDOS, TimeUnit.SECONDS);
        ResultActions rb = b.get(CoordinadorBloqueo.TIMEOUT_SEGUNDOS, TimeUnit.SECONDS);
        pool.shutdownNow();

        ra.andExpect(status().isCreated());
        rb.andExpect(status().isCreated());
        String codigoA = leer(ra).get("codigo").asText();
        String codigoB = leer(rb).get("codigo").asText();
        assertThat(codigoA).isNotEqualTo(codigoB);
        assertThat(List.of(codigoA, codigoB)).contains(repetido);
        assertThat(llamadas.get()).as("el perdedor de la carrera pidió un código nuevo").isEqualTo(3);
        assertThat(equipos.existsByCodigo(codigoA)).isTrue();
        assertThat(equipos.existsByCodigo(codigoB)).isTrue();
    }
}
