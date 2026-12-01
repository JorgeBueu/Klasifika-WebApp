package com.klasifika;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.klasifika.config.LimpiezaFlywayTest;
import com.klasifika.entity.Categoria;
import com.klasifika.entity.Competicion;
import com.klasifika.entity.EstadoCompeticion;
import com.klasifika.entity.Organizacion;
import com.klasifika.entity.Prueba;
import com.klasifika.entity.Rol;
import com.klasifika.entity.TipoPrueba;
import com.klasifika.repository.CategoriaRepository;
import com.klasifika.repository.CompeticionRepository;
import com.klasifika.repository.PruebaRepository;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.AfterEach;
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
 * Spec 010, T1 (RF17, RF18, RF20, RF21; D34, D44, D57): el periodo de solo lectura de 15 días tras
 * finalizar. San Granito por parejas con Rocainómanas (Marta y Lucía), Gatas do Granito (Paula, con
 * una plaza libre) y Os do Morrazo (nadie); y una competición individual con Lucía dentro y Antón
 * "Pendente". El reloj es el de prueba: se finaliza el 12/06/2027 a las 19:00Z (21:00 en Madrid).
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({LimpiezaFlywayTest.class, DatosPrueba.class, RelojPrueba.Config.class})
class PeriodoLecturaIT {

    private static final ObjectMapper JSON = new ObjectMapper();
    private static final Instant FINALIZADA_A_LAS_21 = Instant.parse("2027-06-12T19:00:00Z");
    private static final Instant ULTIMO_SEGUNDO = Instant.parse("2027-06-27T21:59:59Z");
    private static final Instant CIERRE = Instant.parse("2027-06-27T22:00:00Z");

    @Autowired private MockMvc mvc;
    @Autowired private DatosPrueba datos;
    @Autowired private RelojPrueba reloj;
    @Autowired private CompeticionRepository competiciones;
    @Autowired private CategoriaRepository categorias;
    @Autowired private PruebaRepository pruebas;

    private Organizacion org;
    private ClienteApi api;
    private ClienteParticipante cliente;
    private long compId;
    private Competicion comp;
    private Categoria mixta;
    private String codigoRoca;
    private String codigoGatas;
    private String codigoVacio;
    private long idMarta;
    private long idLucia;
    private long idPaula;
    private String tokenMarta;
    private String tokenLucia;

    @BeforeEach
    void preparar() throws Exception {
        reloj.fijar(Instant.parse("2027-06-12T10:00:00Z"));
        org = datos.crearOrganizacion("bonobo");
        api = new ClienteApi(mvc, datos.token(datos.crearUsuario(org, Rol.ORGANIZADOR, true, "clave")));
        cliente = new ClienteParticipante(mvc);
        compId = api.crearCompeticion("San Granito 2027");
        api.abrirInscripcionCon(compId, 6, 4, ClienteApi.PUNTOS_SAN_GRANITO_MAPA).andExpect(status().isOk());
        comp = competiciones.findById(compId).orElseThrow();
        mixta = categorias.findByCompeticionIdOrderByIdAsc(compId).get(0);
        codigoRoca = datos.codigoUnico();
        codigoGatas = datos.codigoUnico();
        codigoVacio = datos.codigoUnico();
        datos.crearEquipoDirecto(comp, mixta, "Rocainómanas", codigoRoca);
        datos.crearEquipoDirecto(comp, mixta, "Gatas do Granito", codigoGatas);
        datos.crearEquipoDirecto(comp, mixta, "Os do Morrazo", codigoVacio);
        JsonNode marta = entrar(codigoRoca, "Marta", "8901");
        idMarta = marta.get("participante").get("participanteId").asLong();
        tokenMarta = marta.get("tokenSesion").asText();
        JsonNode lucia = entrar(codigoRoca, "Lucía", "4827");
        idLucia = lucia.get("participante").get("participanteId").asLong();
        tokenLucia = lucia.get("tokenSesion").asText();
        idPaula = entrar(codigoGatas, "Paula", "2951").get("participante").get("participanteId").asLong();
        api.estado(compId, "EN_CURSO").andExpect(status().isOk());
    }

    @AfterEach
    void devolverElReloj() {
        reloj.fijar(Instant.now().truncatedTo(java.time.temporal.ChronoUnit.SECONDS));
    }

    // --- utilidades ---

    private JsonNode entrar(String codigo, String nombre, String pin) throws Exception {
        return JSON.readTree(cliente.unirse(codigo, nombre, null, pin).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString());
    }

    private static String error(String codigo) {
        return "{\"codigos\":[\"" + codigo + "\"]}";
    }

    private static JsonNode leer(ResultActions r) throws Exception {
        return JSON.readTree(r.andReturn().getResponse().getContentAsString());
    }

    /** Finaliza por la API con el reloj en ese instante (así fecha_fin sale de él), publicada. */
    private void finalizarEn(long id, Instant instante) throws Exception {
        reloj.fijar(instante);
        api.estado(id, "FINALIZADA").andExpect(status().isOk());
    }

    private Prueba bloque(int numero) {
        return pruebas.findByCompeticionIdAndTipoOrderByNumeroAsc(compId, TipoPrueba.BLOQUE).get(numero - 1);
    }

    // --- lecturas (RF17) ---

    @Test
    void enElPeriodoMartaSigueLeyendoYoResultadosYClasificacion() throws Exception {
        cliente.registrarBloque(tokenMarta, bloque(1).getId(), "BLOQUE_INTENTO_1").andExpect(status().isOk());
        finalizarEn(compId, FINALIZADA_A_LAS_21);

        cliente.yo(tokenMarta).andExpect(status().isOk())
                .andExpect(jsonPath("$.estadoCompeticion").value("FINALIZADA"))
                .andExpect(jsonPath("$.clasificacionOculta").value(false))
                .andExpect(jsonPath("$.nombre").value("Marta"));
        cliente.resultados(tokenMarta).andExpect(status().isOk())
                .andExpect(jsonPath("$.estadoCompeticion").value("FINALIZADA"))
                .andExpect(jsonPath("$.totalEquipo").value(10));
        cliente.clasificacion(tokenMarta).andExpect(status().isOk())
                .andExpect(jsonPath("$.estadoCompeticion").value("FINALIZADA"))
                .andExpect(jsonPath("$.oculta").value(false))
                .andExpect(jsonPath("$.categorias[0].equipos[0].nombre").value("Rocainómanas"));
    }

    @Test
    void conLaClasificacionOcultaAlFinalizarElParticipanteLaLeeOcultaYLaBienvenidaLoDice() throws Exception {
        reloj.fijar(FINALIZADA_A_LAS_21);
        api.estado(compId, "FINALIZADA", true).andExpect(status().isOk());

        cliente.yo(tokenMarta).andExpect(status().isOk()).andExpect(jsonPath("$.clasificacionOculta").value(true));
        cliente.clasificacion(tokenMarta).andExpect(status().isOk())
                .andExpect(jsonPath("$.oculta").value(true))
                .andExpect(jsonPath("$.categorias").isEmpty());
    }

    // --- escrituras (RF17) ---

    @Test
    void enElPeriodoRegistrarYBorrarDanResultadosCerradosAntesQueLoDemas() throws Exception {
        cliente.registrarBloque(tokenMarta, bloque(1).getId(), "BLOQUE_INTENTO_1").andExpect(status().isOk());
        finalizarEn(compId, FINALIZADA_A_LAS_21);
        String cerrados = error("RESULTADOS_CERRADOS");

        cliente.registrarBloque(tokenMarta, bloque(1).getId(), "BLOQUE_INTENTO_2")
                .andExpect(status().isConflict()).andExpect(content().json(cerrados));
        // aunque la prueba no exista y el nivel sea malo: RESULTADOS_CERRADOS va antes
        cliente.registrarBloque(tokenMarta, bloque(1).getId() + 9999, "NIVEL_MALO")
                .andExpect(status().isConflict()).andExpect(content().json(cerrados));
        cliente.borrarBloque(tokenMarta, bloque(1).getId())
                .andExpect(status().isConflict()).andExpect(content().json(cerrados));
        // el resultado de antes sigue ahí
        cliente.resultados(tokenMarta).andExpect(jsonPath("$.totalEquipo").value(10));
    }

    @Test
    void enElPeriodoCorregirLosDatosDaEdicionParticipanteCerrada() throws Exception {
        finalizarEn(compId, FINALIZADA_A_LAS_21);

        cliente.corregirYo(tokenMarta, "{\"nombre\":\"Marta R.\",\"tallaCamiseta\":\"S\"}")
                .andExpect(status().isConflict()).andExpect(content().json(error("EDICION_PARTICIPANTE_CERRADA")));
    }

    // --- entradas con código (RF18, D31, D44) ---

    @Test
    void laConsultaDelCodigoMuestraElEquipoConSuEstadoYSusIntegrantes() throws Exception {
        finalizarEn(compId, FINALIZADA_A_LAS_21);

        cliente.consultar(codigoRoca).andExpect(status().isOk())
                .andExpect(jsonPath("$.estadoCompeticion").value("FINALIZADA"))
                .andExpect(jsonPath("$.equipoNombre").value("Rocainómanas"))
                .andExpect(jsonPath("$.integrantes.length()").value(2))
                .andExpect(jsonPath("$.plazasLibres").value(0));
        // un equipo con una plaza libre y otro vacío: el cliente decide no ofrecer "Unirme"
        cliente.consultar(codigoGatas).andExpect(status().isOk())
                .andExpect(jsonPath("$.plazasLibres").value(1))
                .andExpect(jsonPath("$.estadoCompeticion").value("FINALIZADA"));
        cliente.consultar(codigoVacio).andExpect(status().isOk())
                .andExpect(jsonPath("$.integrantes.length()").value(0));
    }

    @Test
    void xaEstouEnElPeriodoDaSesionNuevaYLaViejaPierdeLaSuya() throws Exception {
        finalizarEn(compId, FINALIZADA_A_LAS_21);

        JsonNode nueva = leer(new ClienteParticipante(mvc).xaEstou(codigoRoca, idMarta, "8901")
                .andExpect(status().isOk()).andExpect(jsonPath("$.debeElegirPin").value(false)));
        String tokenNuevo = nueva.get("tokenSesion").asText();

        cliente.yo(tokenMarta).andExpect(status().isUnauthorized())
                .andExpect(content().json(error("SESION_NO_VALIDA")));
        cliente.yo(tokenNuevo).andExpect(status().isOk())
                .andExpect(jsonPath("$.estadoCompeticion").value("FINALIZADA"));
    }

    @Test
    void unPinTemporalPendienteSigueFuncionandoEnElPeriodo() throws Exception {
        String temporal = leer(api.restablecerPin(compId, equipoDe("Rocainómanas"), idLucia)
                .andExpect(status().isOk())).get("pinTemporal").asText();
        finalizarEn(compId, FINALIZADA_A_LAS_21);

        new ClienteParticipante(mvc).xaEstou(codigoRoca, idLucia, temporal).andExpect(status().isOk())
                .andExpect(jsonPath("$.debeElegirPin").value(true)).andExpect(jsonPath("$.tokenSesion").doesNotExist());
        JsonNode sesion = leer(new ClienteParticipante(mvc).pinNovo(codigoRoca, idLucia, temporal, "9051")
                .andExpect(status().isOk()));
        cliente.yo(sesion.get("tokenSesion").asText()).andExpect(status().isOk());
    }

    @Test
    void cincoPinMalosEnElPeriodoBloqueanComoSiempre() throws Exception {
        finalizarEn(compId, FINALIZADA_A_LAS_21);

        for (int i = 0; i < 4; i++) {
            new ClienteParticipante(mvc).xaEstou(codigoRoca, idMarta, "0852").andExpect(status().isUnauthorized())
                    .andExpect(content().json(error("PIN_INCORRECTO")));
        }
        new ClienteParticipante(mvc).xaEstou(codigoRoca, idMarta, "0852").andExpect(status().isLocked())
                .andExpect(jsonPath("$.codigos[0]").value("PIN_BLOQUEADO"));
    }

    @Test
    void unirseSigueCerradoEnElPeriodo() throws Exception {
        finalizarEn(compId, FINALIZADA_A_LAS_21);

        // Gatas do Granito tiene una plaza libre, pero "Unirme ao equipo" ya no se acepta
        cliente.unirse(codigoGatas, "Carme", null, "8901").andExpect(status().isConflict())
                .andExpect(content().json(error("ENTRADA_CERRADA")));
        assertThat(leer(cliente.consultar(codigoGatas)).get("integrantes").size()).isEqualTo(1);
    }

    // --- límite del plazo (D34) ---

    @Test
    void hastaElUltimoSegundoDelDia15ValeYALasCeroHorasDelDia16Ya() throws Exception {
        finalizarEn(compId, FINALIZADA_A_LAS_21);

        reloj.fijar(ULTIMO_SEGUNDO);
        cliente.yo(tokenMarta).andExpect(status().isOk());
        cliente.consultar(codigoRoca).andExpect(status().isOk());

        reloj.fijar(CIERRE);
        cliente.yo(tokenMarta).andExpect(status().isUnauthorized())
                .andExpect(content().json(error("SESION_FINALIZADA")));
        cliente.resultados(tokenMarta).andExpect(status().isUnauthorized())
                .andExpect(content().json(error("SESION_FINALIZADA")));
        cliente.clasificacion(tokenMarta).andExpect(status().isUnauthorized())
                .andExpect(content().json(error("SESION_FINALIZADA")));
        cliente.consultar(codigoRoca).andExpect(status().isConflict())
                .andExpect(content().json(error("ENTRADA_CERRADA")));
        new ClienteParticipante(mvc).xaEstou(codigoRoca, idMarta, "8901").andExpect(status().isConflict())
                .andExpect(content().json(error("ENTRADA_CERRADA")));
    }

    @Test
    void finalizadaEntreLas0000YLas0200LocalesElPlazoCuentaDesdeElDiaLocal() throws Exception {
        // 13/06/2027 00:30 en Madrid = 12/06 22:30Z -> el día local es el 13, así que vale hasta el 28
        finalizarEn(compId, Instant.parse("2027-06-12T22:30:00Z"));

        reloj.fijar(CIERRE.plus(Duration.ofDays(1)).minusSeconds(1));   // 28/06 21:59:59Z
        cliente.yo(tokenMarta).andExpect(status().isOk());
        reloj.fijar(CIERRE.plus(Duration.ofDays(1)));                    // 28/06 22:00:00Z
        cliente.yo(tokenMarta).andExpect(status().isUnauthorized())
                .andExpect(content().json(error("SESION_FINALIZADA")));
    }

    @Test
    void conFechaFinVaciaNoHayPeriodo() throws Exception {
        finalizarEn(compId, FINALIZADA_A_LAS_21);
        datos.ponerFechaFin(comp, null);

        cliente.yo(tokenMarta).andExpect(status().isUnauthorized())
                .andExpect(content().json(error("SESION_FINALIZADA")));
        cliente.consultar(codigoRoca).andExpect(status().isConflict())
                .andExpect(content().json(error("ENTRADA_CERRADA")));
    }

    // --- RF21 ---

    @Test
    void siSeEliminaLaCompeticionEnElPeriodoLaSesionYElCodigoDejanDeValer() throws Exception {
        finalizarEn(compId, FINALIZADA_A_LAS_21);
        api.eliminar(compId).andExpect(status().isNoContent());

        cliente.yo(tokenMarta).andExpect(status().isUnauthorized())
                .andExpect(content().json(error("SESION_NO_VALIDA")));
        cliente.consultar(codigoRoca).andExpect(status().isNotFound())
                .andExpect(content().json(error("CODIGO_NO_VALIDO")));
    }

    // --- individual (D44) ---

    @Test
    void enIndividualXaEntreiAntesFuncionaYEntrarDeLaInscripcionPendienteEstaCerrado() throws Exception {
        Competicion ind = datos.crearCompeticion(org, "Bloque de iniciación",
                DatosPrueba.fechaFutura(reloj));
        ind = datos.ponerModalidad(ind, 1);
        datos.ponerEstado(ind, EstadoCompeticion.INSCRIPCION_ABIERTA);
        Categoria unica = datos.crearCategoria(ind, "Xeral");
        String codigoLucia = datos.codigoUnico();
        String codigoAnton = datos.codigoUnico();
        long equipoLucia = datos.crearEquipoDirecto(ind, unica, "Lucía", codigoLucia).getId();
        datos.crearEquipoDirecto(ind, unica, "Antón", codigoAnton);
        JsonNode lucia = entrar(codigoLucia, "Lucía", "4827");
        long idLuciaInd = lucia.get("participante").get("participanteId").asLong();
        datos.ponerEstado(ind, EstadoCompeticion.EN_CURSO);
        finalizarEn(ind.getId(), FINALIZADA_A_LAS_21);

        // "Xa entrei antes": solo el PIN
        new ClienteParticipante(mvc).xaEstou(codigoLucia, idLuciaInd, "4827").andExpect(status().isOk())
                .andExpect(jsonPath("$.debeElegirPin").value(false));
        // "Entrar" de Antón, que nadie ha usado: cerrado
        cliente.unirse(codigoAnton, "Antón", null, "8901").andExpect(status().isConflict())
                .andExpect(content().json(error("ENTRADA_CERRADA")));
        // la consulta de su código funciona: sin integrantes y con el estado
        cliente.consultar(codigoAnton).andExpect(status().isOk())
                .andExpect(jsonPath("$.estadoCompeticion").value("FINALIZADA"))
                .andExpect(jsonPath("$.integrantes.length()").value(0));
        assertThat(equipoLucia).isPositive();
    }

    private long equipoDe(String nombre) throws Exception {
        for (JsonNode e : JSON.readTree(api.equipos(compId).andReturn().getResponse().getContentAsString())
                .get("equipos")) {
            if (e.get("nombre").asText().equals(nombre)) {
                return e.get("id").asLong();
            }
        }
        throw new AssertionError("No hay equipo " + nombre);
    }
}
