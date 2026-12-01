package com.klasifika;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.klasifika.CoordinadorBloqueo.Resultado;
import com.klasifika.config.LimpiezaFlywayTest;
import com.klasifika.config.ParticipanteSesion;
import com.klasifika.dto.CambiarEstadoRequest;
import com.klasifika.dto.NivelRequest;
import com.klasifika.entity.Categoria;
import com.klasifika.entity.Competicion;
import com.klasifika.entity.Equipo;
import com.klasifika.entity.EstadoCompeticion;
import com.klasifika.entity.Organizacion;
import com.klasifika.entity.Participante;
import com.klasifika.entity.Prueba;
import com.klasifika.entity.Rol;
import com.klasifika.entity.TipoPrueba;
import com.klasifika.entity.Usuario;
import com.klasifika.repository.CategoriaRepository;
import com.klasifika.repository.CompeticionRepository;
import com.klasifika.repository.ParticipanteRepository;
import com.klasifika.repository.PruebaRepository;
import com.klasifika.service.CompeticionService;
import com.klasifika.service.ResultadosParticipanteService;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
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
 * RF10 a RF14, RF16 a RF18, RF21 y RF22 (servidor): lo que hace el participante con sus bloques y
 * lo que consulta de sus vías y puntos. Marta y Lucía forman "Rocainómanas" (Mixta); la competición
 * tiene 6 bloques y 4 vías con los puntos típicos del San Granito (10/8/5 y 5/10/20/0).
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({LimpiezaFlywayTest.class, DatosPrueba.class, RelojPrueba.Config.class})
class ResultadosParticipanteIT {

    private static final ObjectMapper JSON = new ObjectMapper();

    @Autowired private MockMvc mvc;
    @Autowired private DatosPrueba datos;
    @Autowired private RelojPrueba reloj;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private CompeticionRepository competiciones;
    @Autowired private CategoriaRepository categorias;
    @Autowired private PruebaRepository pruebas;
    @Autowired private ParticipanteRepository participantes;
    @Autowired private CompeticionService competicionService;
    @Autowired private ResultadosParticipanteService resultadosService;
    @Autowired private PlatformTransactionManager txManager;

    private ExecutorService hilos;
    private Organizacion org;
    private Usuario organizador;
    private ClienteApi api;
    private ClienteParticipante cliente;
    private long compId;
    private Competicion comp;
    private Participante marta;
    private Participante lucia;
    private String tokenMarta;
    private String tokenLucia;

    @BeforeEach
    void preparar() throws Exception {
        hilos = Executors.newFixedThreadPool(2);
        org = datos.crearOrganizacion("bonobo");
        organizador = datos.crearUsuario(org, Rol.ORGANIZADOR, true, "clave");
        api = new ClienteApi(mvc, datos.token(organizador));
        cliente = new ClienteParticipante(mvc);
        compId = api.crearCompeticion("San Granito 2027");
        api.abrirInscripcionCon(compId, 6, 4, ClienteApi.PUNTOS_SAN_GRANITO_MAPA).andExpect(status().isOk());
        comp = competiciones.findById(compId).orElseThrow();
        Categoria mixta = categorias.findByCompeticionIdOrderByIdAsc(compId).get(0);
        String codigo = datos.codigoUnico();
        datos.crearEquipoDirecto(comp, mixta, "Rocainómanas", codigo);
        JsonNode m = unirse(codigo, "Marta", "8901");
        JsonNode l = unirse(codigo, "Lucía", "4827");
        tokenMarta = m.get("tokenSesion").asText();
        tokenLucia = l.get("tokenSesion").asText();
        marta = participantes.findById(m.get("participante").get("participanteId").asLong()).orElseThrow();
        lucia = participantes.findById(l.get("participante").get("participanteId").asLong()).orElseThrow();
        api.estado(compId, "EN_CURSO").andExpect(status().isOk());
    }

    @AfterEach
    void cerrar() {
        hilos.shutdownNow();
    }

    // --- utilidades ---

    private JsonNode unirse(String codigo, String nombre, String pin) throws Exception {
        return JSON.readTree(cliente.unirse(codigo, nombre, null, pin).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString());
    }

    private static String error(String codigo) {
        return "{\"codigos\":[\"" + codigo + "\"]}";
    }

    private Prueba bloque(int numero) {
        return pruebas.findByCompeticionIdAndTipoOrderByNumeroAsc(compId, TipoPrueba.BLOQUE).get(numero - 1);
    }

    private Prueba via(int numero) {
        return pruebas.findByCompeticionIdAndTipoOrderByNumeroAsc(compId, TipoPrueba.VIA).get(numero - 1);
    }

    private int filas(Participante p) {
        return jdbc.queryForObject("select count(*) from resultado where participante_id = ?", Integer.class,
                p.getId());
    }

    private int filasDeLaCompeticion() {
        return jdbc.queryForObject("select count(*) from resultado where prueba_id in "
                + "(select id from prueba where competicion_id = ?)", Integer.class, compId);
    }

    private String etiquetaGuardada(Participante p, Prueba prueba) {
        return jdbc.queryForObject("select pu.etiqueta from resultado r join puntuacion pu on pu.id = r.puntuacion_id "
                + "where r.participante_id = ? and r.prueba_id = ?", String.class, p.getId(), prueba.getId());
    }

    private Instant fechaGuardada(Participante p, Prueba prueba) {
        return jdbc.queryForObject("select fecha_registro from resultado where participante_id = ? and prueba_id = ?",
                Timestamp.class, p.getId(), prueba.getId()).toInstant();
    }

    private Long autorGuardado(Participante p, Prueba prueba) {
        return jdbc.queryForObject("select registrado_por_usuario_id from resultado "
                + "where participante_id = ? and prueba_id = ?", Long.class, p.getId(), prueba.getId());
    }

    // --- registrar, cambiar, reenviar y borrar (RF13, RF14, RF16, RF17) ---

    @Test
    void registrarUnBloqueDevuelveSusPuntosYElTotalDelEquipo() throws Exception {
        cliente.registrarBloque(tokenMarta, bloque(1).getId(), "BLOQUE_INTENTO_1").andExpect(status().isOk())
                .andExpect(jsonPath("$.numIntentos").value(3))
                .andExpect(jsonPath("$.bloques.length()").value(6))
                .andExpect(jsonPath("$.vias.length()").value(4))
                .andExpect(jsonPath("$.integrantes.length()").value(2))
                .andExpect(jsonPath("$.integrantes[0].participanteId").value(marta.getId()))
                .andExpect(jsonPath("$.integrantes[0].propio").value(true))
                .andExpect(jsonPath("$.integrantes[0].resultados.length()").value(1))
                .andExpect(jsonPath("$.integrantes[0].resultados[0].pruebaId").value(bloque(1).getId()))
                .andExpect(jsonPath("$.integrantes[0].resultados[0].etiqueta").value("BLOQUE_INTENTO_1"))
                .andExpect(jsonPath("$.integrantes[0].resultados[0].puntos").value(10))
                .andExpect(jsonPath("$.integrantes[0].puntosBloques").value(10))
                .andExpect(jsonPath("$.integrantes[0].total").value(10))
                .andExpect(jsonPath("$.integrantes[1].propio").value(false))
                .andExpect(jsonPath("$.integrantes[1].total").value(0))
                .andExpect(jsonPath("$.totalEquipo").value(10));

        assertThat(etiquetaGuardada(marta, bloque(1))).isEqualTo("BLOQUE_INTENTO_1");
        assertThat(autorGuardado(marta, bloque(1))).as("lo registra el propio participante").isNull();
    }

    @Test
    void cambiarElNivelDejaUnaUnicaFilaConElNuevoNivelYLaNuevaFecha() throws Exception {
        cliente.registrarBloque(tokenMarta, bloque(1).getId(), "BLOQUE_INTENTO_1").andExpect(status().isOk());
        Instant antes = fechaGuardada(marta, bloque(1));
        reloj.avanzar(Duration.ofMinutes(5));

        cliente.registrarBloque(tokenMarta, bloque(1).getId(), "BLOQUE_INTENTO_2").andExpect(status().isOk())
                .andExpect(jsonPath("$.integrantes[0].puntosBloques").value(8))
                .andExpect(jsonPath("$.totalEquipo").value(8));

        assertThat(filas(marta)).isEqualTo(1);
        assertThat(etiquetaGuardada(marta, bloque(1))).isEqualTo("BLOQUE_INTENTO_2");
        assertThat(fechaGuardada(marta, bloque(1))).isEqualTo(antes.plus(Duration.ofMinutes(5)));
    }

    @Test
    void reenviarElMismoNivelNoCambiaNiLaFechaNiElAutor() throws Exception {
        cliente.registrarBloque(tokenMarta, bloque(1).getId(), "BLOQUE_INTENTO_1").andExpect(status().isOk());
        Instant fecha = fechaGuardada(marta, bloque(1));
        reloj.avanzar(Duration.ofMinutes(5));

        cliente.registrarBloque(tokenMarta, bloque(1).getId(), "BLOQUE_INTENTO_1").andExpect(status().isOk())
                .andExpect(jsonPath("$.integrantes[0].puntosBloques").value(10));

        assertThat(filas(marta)).isEqualTo(1);
        assertThat(fechaGuardada(marta, bloque(1))).isEqualTo(fecha);
    }

    @Test
    void reenviarElNivelQueYaPusoElOrganizadorNoCambiaLaAutoria() throws Exception {
        datos.crearResultado(marta, bloque(4), "BLOQUE_INTENTO_1", organizador);
        Instant fecha = fechaGuardada(marta, bloque(4));
        reloj.avanzar(Duration.ofMinutes(5));

        // Marta ve el B4 sin marcar (pantalla vieja) y toca "1.º": no cambia nada y no borra
        cliente.registrarBloque(tokenMarta, bloque(4).getId(), "BLOQUE_INTENTO_1").andExpect(status().isOk())
                .andExpect(jsonPath("$.integrantes[0].puntosBloques").value(10));

        assertThat(autorGuardado(marta, bloque(4))).isEqualTo(organizador.getId());
        assertThat(fechaGuardada(marta, bloque(4))).isEqualTo(fecha);
    }

    @Test
    void cambiarUnBloqueDelOrganizadorPasaAserDelParticipante() throws Exception {
        datos.crearResultado(marta, bloque(5), "BLOQUE_INTENTO_1", organizador);

        cliente.registrarBloque(tokenMarta, bloque(5).getId(), "BLOQUE_INTENTO_3").andExpect(status().isOk());

        assertThat(etiquetaGuardada(marta, bloque(5))).isEqualTo("BLOQUE_INTENTO_3");
        assertThat(autorGuardado(marta, bloque(5))).isNull();
    }

    @Test
    void borrarDejaElBloqueSinRegistrarYBorrarDeNuevoDaResultadoNoEncontrado() throws Exception {
        cliente.registrarBloque(tokenMarta, bloque(1).getId(), "BLOQUE_INTENTO_2").andExpect(status().isOk());

        cliente.borrarBloque(tokenMarta, bloque(1).getId()).andExpect(status().isOk())
                .andExpect(jsonPath("$.integrantes[0].resultados.length()").value(0))
                .andExpect(jsonPath("$.integrantes[0].total").value(0))
                .andExpect(jsonPath("$.totalEquipo").value(0));
        assertThat(filas(marta)).isZero();

        cliente.borrarBloque(tokenMarta, bloque(1).getId()).andExpect(status().isNotFound())
                .andExpect(content().json(error("RESULTADO_NO_ENCONTRADO")));
        // un bloque que nunca tuvo resultado, igual
        cliente.borrarBloque(tokenMarta, bloque(2).getId()).andExpect(status().isNotFound())
                .andExpect(content().json(error("RESULTADO_NO_ENCONTRADO")));
    }

    @Test
    void unBloqueRegistradoPorElOrganizadorSePuedeDeshacer() throws Exception {
        datos.crearResultado(marta, bloque(3), "BLOQUE_INTENTO_2", organizador);

        cliente.borrarBloque(tokenMarta, bloque(3).getId()).andExpect(status().isOk())
                .andExpect(jsonPath("$.totalEquipo").value(0));

        assertThat(filas(marta)).isZero();
    }

    @Test
    void borrarSoloAfectaAlParticipanteDeLaSesion() throws Exception {
        cliente.registrarBloque(tokenMarta, bloque(1).getId(), "BLOQUE_INTENTO_1").andExpect(status().isOk());
        cliente.registrarBloque(tokenLucia, bloque(1).getId(), "BLOQUE_INTENTO_3").andExpect(status().isOk());

        cliente.borrarBloque(tokenLucia, bloque(1).getId()).andExpect(status().isOk())
                .andExpect(jsonPath("$.totalEquipo").value(10));

        assertThat(filas(marta)).isEqualTo(1);
        assertThat(filas(lucia)).isZero();
    }

    @Test
    void elCuerpoConOtroParticipanteIdSeIgnoraYSeRegistraElDeLaSesion() throws Exception {
        String cuerpo = "{\"etiqueta\":\"BLOQUE_INTENTO_1\",\"participanteId\":" + lucia.getId() + "}";

        cliente.registrarBloqueJson(tokenMarta, bloque(3).getId(), cuerpo).andExpect(status().isOk());

        assertThat(filas(marta)).isEqualTo(1);
        assertThat(filas(lucia)).as("el compañero no recibe nada").isZero();
    }

    // --- permisos y validaciones (RF11, RF18) ---

    @Test
    void unaViaDa403NoAutorizadoAlRegistrarYAlBorrarYNoGuardaNada() throws Exception {
        cliente.registrarBloque(tokenMarta, via(4).getId(), "VIA_ZONA_2").andExpect(status().isForbidden())
                .andExpect(content().json(error("NO_AUTORIZADO")));
        datos.crearResultado(marta, via(1), "VIA_ZONA_1", null);
        cliente.borrarBloque(tokenMarta, via(1).getId()).andExpect(status().isForbidden())
                .andExpect(content().json(error("NO_AUTORIZADO")));

        assertThat(filas(marta)).as("solo la que se creó por SQL").isEqualTo(1);
    }

    @Test
    void unNivelDeOtroTipoOQueLaCompeticionNoTieneDaNivelNoValido() throws Exception {
        String invalido = error("NIVEL_NO_VALIDO");
        // "Zona 2" en un bloque
        cliente.registrarBloque(tokenMarta, bloque(3).getId(), "VIA_ZONA_2").andExpect(status().isBadRequest())
                .andExpect(content().json(invalido));
        // la competición tiene 3 intentos: no existe el 4.º ni el 5.º
        cliente.registrarBloque(tokenMarta, bloque(3).getId(), "BLOQUE_INTENTO_4").andExpect(status().isBadRequest())
                .andExpect(content().json(invalido));
        cliente.registrarBloque(tokenMarta, bloque(3).getId(), "BLOQUE_INTENTO_5").andExpect(status().isBadRequest())
                .andExpect(content().json(invalido));
        // claves que no son de ningún nivel
        cliente.registrarBloque(tokenMarta, bloque(3).getId(), "BLOQUE_INTENTO_3_O_MAS")
                .andExpect(status().isBadRequest()).andExpect(content().json(invalido));
        cliente.registrarBloque(tokenMarta, bloque(3).getId(), "").andExpect(status().isBadRequest())
                .andExpect(content().json(invalido));
        cliente.registrarBloqueJson(tokenMarta, bloque(3).getId(), "{}").andExpect(status().isBadRequest())
                .andExpect(content().json(invalido));

        assertThat(filas(marta)).isZero();
    }

    @Test
    void unaPruebaQueNoExisteODeOtraCompeticionDaPruebaNoEncontrada() throws Exception {
        String noEncontrada = error("PRUEBA_NO_ENCONTRADA");
        long ultimo = bloque(6).getId();
        // "B17" en una competición de 6 bloques
        cliente.registrarBloque(tokenMarta, ultimo + 10_000, "BLOQUE_INTENTO_1").andExpect(status().isNotFound())
                .andExpect(content().json(noEncontrada));
        cliente.borrarBloque(tokenMarta, ultimo + 10_000).andExpect(status().isNotFound())
                .andExpect(content().json(noEncontrada));
        cliente.registrarBloque(tokenMarta, "abc", "BLOQUE_INTENTO_1").andExpect(status().isNotFound())
                .andExpect(content().json(noEncontrada));

        // un bloque de otra competición de la misma organización
        long otra = api.crearCompeticion("Copa de invierno");
        api.abrirInscripcionCon(otra, 2, 1, ClienteApi.PUNTOS_SAN_GRANITO_MAPA).andExpect(status().isOk());
        long ajena = pruebas.findByCompeticionIdAndTipoOrderByNumeroAsc(otra, TipoPrueba.BLOQUE).get(0).getId();
        cliente.registrarBloque(tokenMarta, ajena, "BLOQUE_INTENTO_1").andExpect(status().isNotFound())
                .andExpect(content().json(noEncontrada));
        assertThat(jdbc.queryForObject("select count(*) from resultado where prueba_id = ?", Integer.class, ajena))
                .isZero();
    }

    // --- estados (RF10) ---

    @Test
    void enInscripcionAbiertaTodoDaResultadosCerradosTambienLaConsulta() throws Exception {
        datos.ponerEstado(comp, EstadoCompeticion.INSCRIPCION_ABIERTA);
        String cerrados = error("RESULTADOS_CERRADOS");

        cliente.resultados(tokenMarta).andExpect(status().isConflict()).andExpect(content().json(cerrados));
        cliente.registrarBloque(tokenMarta, bloque(1).getId(), "BLOQUE_INTENTO_1")
                .andExpect(status().isConflict()).andExpect(content().json(cerrados));
        cliente.borrarBloque(tokenMarta, bloque(1).getId()).andExpect(status().isConflict())
                .andExpect(content().json(cerrados));

        assertThat(filasDeLaCompeticion()).isZero();
    }

    @Test
    void enFinalizadaLaSesionYaNoVale() throws Exception {
        cliente.registrarBloque(tokenMarta, bloque(1).getId(), "BLOQUE_INTENTO_1").andExpect(status().isOk());
        api.estado(compId, "FINALIZADA").andExpect(status().isOk());
        // spec 010: recién finalizada hay periodo de solo lectura (PeriodoLecturaIT); aquí el plazo ya venció
        datos.ponerFechaFin(comp, reloj.instant().minus(Duration.ofDays(30)));
        String finalizada = error("SESION_FINALIZADA");

        cliente.resultados(tokenMarta).andExpect(status().isUnauthorized()).andExpect(content().json(finalizada));
        cliente.registrarBloque(tokenMarta, bloque(1).getId(), "BLOQUE_INTENTO_2")
                .andExpect(status().isUnauthorized()).andExpect(content().json(finalizada));
        cliente.borrarBloque(tokenMarta, bloque(1).getId()).andExpect(status().isUnauthorized())
                .andExpect(content().json(finalizada));

        assertThat(etiquetaGuardada(marta, bloque(1))).isEqualTo("BLOQUE_INTENTO_1");
    }

    // --- cálculo (RF12, RF21, RF22) ---

    @Test
    void unBloqueAlPrimerIntentoYLaViaHastaLaZona2Suman20ParaElEquipo() throws Exception {
        cliente.registrarBloque(tokenMarta, bloque(1).getId(), "BLOQUE_INTENTO_1").andExpect(status().isOk());
        // la vía la registra un monitor (T3): aquí se crea directamente
        datos.crearResultado(marta, via(4), "VIA_ZONA_2", null);

        cliente.resultados(tokenMarta).andExpect(status().isOk())
                .andExpect(jsonPath("$.integrantes[0].puntosBloques").value(10))
                .andExpect(jsonPath("$.integrantes[0].puntosVias").value(10))
                .andExpect(jsonPath("$.integrantes[0].total").value(20))
                .andExpect(jsonPath("$.integrantes[0].resultados.length()").value(2))
                .andExpect(jsonPath("$.totalEquipo").value(20));
    }

    @Test
    void cadaIntegranteVeSuFilaPrimeraYElMismoTotalDelEquipo() throws Exception {
        cliente.registrarBloque(tokenMarta, bloque(1).getId(), "BLOQUE_INTENTO_1").andExpect(status().isOk());
        cliente.registrarBloque(tokenLucia, bloque(2).getId(), "BLOQUE_INTENTO_3").andExpect(status().isOk());
        datos.crearResultado(lucia, via(1), "VIA_SIN_ZONA", null);

        cliente.resultados(tokenLucia).andExpect(status().isOk())
                .andExpect(jsonPath("$.integrantes[0].participanteId").value(lucia.getId()))
                .andExpect(jsonPath("$.integrantes[0].propio").value(true))
                .andExpect(jsonPath("$.integrantes[0].total").value(5))
                // "Sen zona" cuenta como resultado aunque valga 0
                .andExpect(jsonPath("$.integrantes[0].resultados.length()").value(2))
                .andExpect(jsonPath("$.integrantes[1].participanteId").value(marta.getId()))
                .andExpect(jsonPath("$.integrantes[1].total").value(10))
                .andExpect(jsonPath("$.totalEquipo").value(15));
        cliente.resultados(tokenMarta).andExpect(jsonPath("$.totalEquipo").value(15))
                .andExpect(jsonPath("$.integrantes[0].participanteId").value(marta.getId()));
    }

    @Test
    void laRespuestaTraeLosNivelesConSusPuntosYNingunDatoSecreto() throws Exception {
        String cuerpo = cliente.resultados(tokenMarta).andExpect(status().isOk())
                .andExpect(jsonPath("$.niveles.length()").value(7))
                .andExpect(jsonPath("$.niveles[0].etiqueta").value("BLOQUE_INTENTO_1"))
                .andExpect(jsonPath("$.niveles[0].puntos").value(10))
                .andReturn().getResponse().getContentAsString();

        assertThat(cuerpo).doesNotContain("hash", "Hash", "pin", "token", "Token", "codigo");
    }

    // --- concurrencia (RF10, RF13) ---

    private ParticipanteSesion sesionDeMarta() {
        Participante p = participantes.findById(marta.getId()).orElseThrow();
        return new ParticipanteSesion(p.getId(), p.getEquipo().getId(), compId, p.getHashTokenSesion());
    }

    private CoordinadorBloqueo coordinador() {
        return new CoordinadorBloqueo(hilos, txManager, competiciones, jdbc);
    }

    @Test
    void dosRegistrosDelMismoBloqueAlaVezDejanUnaSolaFila() throws Exception {
        long pruebaId = bloque(1).getId();
        // A registra "1.º" con la fila de la competición bloqueada; B llega a la vez con "2.º" y espera
        Resultado<ResultActions> b = coordinador().coordinar(compId,
                () -> resultadosService.registrar(sesionDeMarta(), pruebaId,
                        new NivelRequest("BLOQUE_INTENTO_1")),
                () -> cliente.registrarBloque(tokenMarta, pruebaId, "BLOQUE_INTENTO_2"));

        assertThat(b.error()).isNull();
        b.valor().andExpect(status().isOk());
        assertThat(filas(marta)).as("nunca dos filas ni un error").isEqualTo(1);
        assertThat(etiquetaGuardada(marta, bloque(1))).as("vale el último").isEqualTo("BLOQUE_INTENTO_2");
    }

    @Test
    void registroACaballoDeFinalizarOSeGuardaOSeRechazaConResultadosCerrados() throws Exception {
        long pruebaId = bloque(1).getId();
        // "Finalizar" va primero: el registro de B espera, ve FINALIZADA (en el periodo de solo lectura,
        // spec 010) y se rechaza con RESULTADOS_CERRADOS, no con SESION_FINALIZADA
        Resultado<ResultActions> b = coordinador().coordinar(compId,
                () -> competicionService.cambiarEstado(org.getId(), compId, new CambiarEstadoRequest("FINALIZADA", false)),
                () -> cliente.registrarBloque(tokenMarta, pruebaId, "BLOQUE_INTENTO_1"));

        assertThat(b.error()).isNull();
        b.valor().andExpect(status().isConflict()).andExpect(content().json(error("RESULTADOS_CERRADOS")));
        assertThat(filas(marta)).isZero();
    }

    @Test
    void registroPrimeroYFinalizarDespuesGuardaElResultado() throws Exception {
        long pruebaId = bloque(1).getId();
        Resultado<ResultActions> b = coordinador().coordinar(compId,
                () -> resultadosService.registrar(sesionDeMarta(), pruebaId,
                        new NivelRequest("BLOQUE_INTENTO_1")),
                () -> api.estado(compId, "FINALIZADA"));

        assertThat(b.error()).isNull();
        b.valor().andExpect(status().isOk());
        assertThat(etiquetaGuardada(marta, bloque(1))).isEqualTo("BLOQUE_INTENTO_1");
    }
}
