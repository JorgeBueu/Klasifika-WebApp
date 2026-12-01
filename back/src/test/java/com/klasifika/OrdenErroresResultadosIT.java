package com.klasifika;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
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
import com.klasifika.entity.Usuario;
import com.klasifika.repository.CategoriaRepository;
import com.klasifika.repository.CompeticionRepository;
import com.klasifika.repository.PruebaRepository;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * RF33, parte del participante: cuando una petición incumple varias condiciones sale solo el
 * código de la primera, en este orden: SESION_NO_VALIDA -> SESION_FINALIZADA -> RESULTADOS_CERRADOS
 * -> PRUEBA_NO_ENCONTRADA -> NO_AUTORIZADO (la prueba es una vía) -> NIVEL_NO_VALIDO (registro) o
 * RESULTADO_NO_ENCONTRADO (borrado). Cada test junta varios fallos a la vez y comprueba cuál gana.
 * Después, las del monitor y las del organizador (T3), que incluyen las credenciales:
 * NO_AUTENTICADO -> NO_AUTORIZADO -> COMPETICION_NO_ENCONTRADA -> RESULTADOS_CERRADOS ->
 * PRUEBA_NO_ENCONTRADA -> (monitor) NO_AUTORIZADO si es un bloque -> VIA_NO_ASIGNADA ->
 * PARTICIPANTE_NO_ENCONTRADO -> NIVEL_NO_VALIDO o RESULTADO_NO_ENCONTRADO.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({LimpiezaFlywayTest.class, DatosPrueba.class})
class OrdenErroresResultadosIT {

    private static final ObjectMapper JSON = new ObjectMapper();
    private static final String NIVEL_MALO = "{\"etiqueta\":\"ZONA_9\"}";
    private static final String NIVEL_BUENO = "{\"etiqueta\":\"BLOQUE_INTENTO_1\"}";

    @Autowired private MockMvc mvc;
    @Autowired private DatosPrueba datos;
    @Autowired private CompeticionRepository competiciones;
    @Autowired private CategoriaRepository categorias;
    @Autowired private PruebaRepository pruebas;

    private Organizacion org;
    private String tokenOrganizador;
    private ClienteApi api;
    private ClienteParticipante cliente;
    private Competicion comp;
    private long compId;
    private long equipoId;
    private long martaId;
    private String tokenMarta;
    private long bloqueId;
    private long viaId;
    private long viaSinMonitorId;
    private Usuario uxia;
    private String tokenMonitor;

    @BeforeEach
    void preparar() throws Exception {
        org = datos.crearOrganizacion("bonobo");
        tokenOrganizador = datos.token(datos.crearUsuario(org, Rol.ORGANIZADOR, true, "clave"));
        api = new ClienteApi(mvc, tokenOrganizador);
        cliente = new ClienteParticipante(mvc);
        compId = api.crearCompeticion("San Granito 2027");
        api.abrirInscripcionCon(compId, 4, 2, ClienteApi.PUNTOS_SAN_GRANITO_MAPA).andExpect(status().isOk());
        comp = competiciones.findById(compId).orElseThrow();
        Categoria mixta = categorias.findByCompeticionIdOrderByIdAsc(compId).get(0);
        String codigo = datos.codigoUnico();
        datos.crearEquipoDirecto(comp, mixta, "Rocainómanas", codigo);
        JsonNode m = JSON.readTree(cliente.unirse(codigo, "Marta", null, "8901").andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString());
        tokenMarta = m.get("tokenSesion").asText();
        martaId = m.get("participante").get("participanteId").asLong();
        equipoId = m.get("participante").get("equipoId").asLong();
        Prueba b = pruebas.findByCompeticionIdAndTipoOrderByNumeroAsc(compId, TipoPrueba.BLOQUE).get(0);
        Prueba v = pruebas.findByCompeticionIdAndTipoOrderByNumeroAsc(compId, TipoPrueba.VIA).get(0);
        bloqueId = b.getId();
        viaId = v.getId();
        viaSinMonitorId = pruebas.findByCompeticionIdAndTipoOrderByNumeroAsc(compId, TipoPrueba.VIA).get(1).getId();
        uxia = datos.crearMonitor(org, "uxia" + UUID.randomUUID().toString().substring(0, 8));
        datos.asignarVia(v, uxia);
        tokenMonitor = datos.token(uxia);
        api.estado(compId, "EN_CURSO").andExpect(status().isOk());
    }

    private static String error(String codigo) {
        return "{\"codigos\":[\"" + codigo + "\"]}";
    }

    /** Las tres operaciones a la vez con un mismo token y una misma prueba, con un mal nivel en el PUT. */
    private void todasDan(String token, Object pruebaId, String cuerpoPut, int estado, String codigo) throws Exception {
        var coincide = status().is(estado);
        var peticionGet = get("/api/participante/resultados");
        var peticionPut = put("/api/participante/resultados/" + pruebaId)
                .contentType(MediaType.APPLICATION_JSON).content(cuerpoPut);
        var peticionDelete = delete("/api/participante/resultados/" + pruebaId);
        if (token != null) {
            peticionGet.header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
            peticionPut.header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
            peticionDelete.header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
        }
        mvc.perform(peticionGet).andExpect(coincide).andExpect(content().json(error(codigo)));
        mvc.perform(peticionPut).andExpect(coincide).andExpect(content().json(error(codigo)));
        mvc.perform(peticionDelete).andExpect(coincide).andExpect(content().json(error(codigo)));
    }

    // --- 1. SESION_NO_VALIDA (gana a todo) ---

    @Test
    void sinTokenOConTokenInventadoDaSesionNoValidaAunqueTodoLoDemasFalle() throws Exception {
        datos.ponerEstado(comp, EstadoCompeticion.INSCRIPCION_ABIERTA);
        todasDan(null, bloqueId + 9999, NIVEL_MALO, 401, "SESION_NO_VALIDA");
        todasDan("a".repeat(43), viaId, NIVEL_MALO, 401, "SESION_NO_VALIDA");
    }

    @Test
    void unJwtDeUsuarioEnLasRutasDelParticipanteDaSesionNoValida() throws Exception {
        todasDan(tokenOrganizador, bloqueId, NIVEL_BUENO, 401, "SESION_NO_VALIDA");
        String monitor = datos.token(datos.crearMonitor(org, "uxia" + java.util.UUID.randomUUID()));
        todasDan(monitor, bloqueId, NIVEL_BUENO, 401, "SESION_NO_VALIDA");
    }

    @Test
    void unParticipanteEliminadoDaSesionNoValidaAntesQueLaPrueba() throws Exception {
        api.eliminarParticipante(compId, equipoId, martaId).andExpect(status().isNoContent());

        todasDan(tokenMarta, bloqueId + 9999, NIVEL_MALO, 401, "SESION_NO_VALIDA");
    }

    // --- 2. SESION_FINALIZADA ---

    @Test
    void enFinalizadaDaSesionFinalizadaAntesQueLoDemas() throws Exception {
        api.estado(compId, "FINALIZADA").andExpect(status().isOk());
        // spec 010: recién finalizada hay periodo de solo lectura; aquí el plazo ya venció (hace 30 días)
        datos.ponerFechaFin(comp, java.time.Instant.now().minus(java.time.Duration.ofDays(30)));

        // prueba inexistente, nivel malo y competición cerrada a la vez
        todasDan(tokenMarta, bloqueId + 9999, NIVEL_MALO, 401, "SESION_FINALIZADA");
        todasDan(tokenMarta, viaId, NIVEL_MALO, 401, "SESION_FINALIZADA");
    }

    // --- 3. RESULTADOS_CERRADOS ---

    @Test
    void enInscripcionAbiertaDaResultadosCerradosAntesQueLaPruebaOLaVia() throws Exception {
        datos.ponerEstado(comp, EstadoCompeticion.INSCRIPCION_ABIERTA);

        todasDan(tokenMarta, bloqueId + 9999, NIVEL_MALO, 409, "RESULTADOS_CERRADOS");
        todasDan(tokenMarta, viaId, NIVEL_MALO, 409, "RESULTADOS_CERRADOS");
    }

    // --- 4. PRUEBA_NO_ENCONTRADA ---

    @Test
    void unaPruebaInexistenteDaPruebaNoEncontradaAntesQueElNivel() throws Exception {
        mvc.perform(put("/api/participante/resultados/" + (bloqueId + 9999))
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenMarta)
                .contentType(MediaType.APPLICATION_JSON).content(NIVEL_MALO))
                .andExpect(status().isNotFound()).andExpect(content().json(error("PRUEBA_NO_ENCONTRADA")));
        mvc.perform(delete("/api/participante/resultados/" + (bloqueId + 9999))
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenMarta))
                .andExpect(status().isNotFound()).andExpect(content().json(error("PRUEBA_NO_ENCONTRADA")));
    }

    // --- 5. NO_AUTORIZADO (vía) ---

    @Test
    void unaViaDaNoAutorizadoAntesQueElNivelOElResultadoInexistente() throws Exception {
        mvc.perform(put("/api/participante/resultados/" + viaId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenMarta)
                .contentType(MediaType.APPLICATION_JSON).content(NIVEL_MALO))
                .andExpect(status().isForbidden()).andExpect(content().json(error("NO_AUTORIZADO")));
        // sin resultado en esa vía: gana NO_AUTORIZADO, no RESULTADO_NO_ENCONTRADO
        mvc.perform(delete("/api/participante/resultados/" + viaId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenMarta))
                .andExpect(status().isForbidden()).andExpect(content().json(error("NO_AUTORIZADO")));
    }

    // --- 6. NIVEL_NO_VALIDO o RESULTADO_NO_ENCONTRADO ---

    @Test
    void enUnBloqueSoloQuedanElNivelMaloOElResultadoInexistente() throws Exception {
        mvc.perform(put("/api/participante/resultados/" + bloqueId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenMarta)
                .contentType(MediaType.APPLICATION_JSON).content(NIVEL_MALO))
                .andExpect(status().isBadRequest()).andExpect(content().json(error("NIVEL_NO_VALIDO")));
        mvc.perform(delete("/api/participante/resultados/" + bloqueId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenMarta))
                .andExpect(status().isNotFound()).andExpect(content().json(error("RESULTADO_NO_ENCONTRADO")));
    }

    // =====================================================================================
    // Monitor y organizador (T3)
    // =====================================================================================

    private static final long INEXISTENTE = 999_999_999L;
    private static final String VIA_9 = ClienteApi.items(INEXISTENTE, "VIA_ZONA_9");

    private MockHttpServletRequestBuilder conToken(MockHttpServletRequestBuilder peticion, String token) {
        return token == null ? peticion : peticion.header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
    }

    private static MockHttpServletRequestBuilder conCuerpo(MockHttpServletRequestBuilder peticion, String json) {
        return peticion.contentType(MediaType.APPLICATION_JSON).content(json);
    }

    /** Las cuatro operaciones del monitor sobre una vía: buscador, pantalla del equipo, registro y borrado. */
    private List<MockHttpServletRequestBuilder> operacionesMonitor(Object comp, Object prueba, Object equipo,
                                                                   Object participante, String cuerpo) {
        String base = "/api/monitor/competiciones/" + comp + "/vias/" + prueba;
        List<MockHttpServletRequestBuilder> ops = new ArrayList<>();
        ops.add(get(base + "/busqueda?texto=rocai"));
        ops.add(get(base + "/equipos/" + equipo));
        ops.add(conCuerpo(put(base + "/resultados"), cuerpo));
        ops.add(delete(base + "/participantes/" + participante));
        return ops;
    }

    /** Las cinco operaciones del organizador: buscador, ficha, pantalla de una prueba, registro y borrado. */
    private List<MockHttpServletRequestBuilder> operacionesOrganizador(Object comp, Object prueba, Object equipo,
                                                                       Object participante, String cuerpo) {
        String base = "/api/competiciones/" + comp + "/resultados";
        List<MockHttpServletRequestBuilder> ops = new ArrayList<>();
        ops.add(get(base + "/busqueda?texto=rocai"));
        ops.add(get(base + "/equipos/" + equipo));
        ops.add(get(base + "/pruebas/" + prueba + "/equipos/" + equipo));
        ops.add(conCuerpo(put(base + "/pruebas/" + prueba), cuerpo));
        ops.add(delete(base + "/pruebas/" + prueba + "/participantes/" + participante));
        return ops;
    }

    private void todasDan(List<MockHttpServletRequestBuilder> ops, String token, int estado, String codigo)
            throws Exception {
        for (MockHttpServletRequestBuilder op : ops) {
            mvc.perform(conToken(op, token)).andExpect(status().is(estado))
                    .andExpect(content().json(error(codigo)));
        }
    }

    // --- credenciales (las dos primeras posiciones del orden) ---

    @Test
    void sinTokenLasOperacionesDelMonitorYDelOrganizadorDanNoAutenticadoAunqueTodoLoDemasFalle() throws Exception {
        datos.ponerEstado(comp, EstadoCompeticion.FINALIZADA);
        todasDan(operacionesMonitor(compId + 9999, bloqueId + 9999, INEXISTENTE, INEXISTENTE, VIA_9), null, 401,
                "NO_AUTENTICADO");
        todasDan(operacionesOrganizador(compId + 9999, bloqueId + 9999, INEXISTENTE, INEXISTENTE, VIA_9), null,
                401, "NO_AUTENTICADO");
    }

    @Test
    void elTokenDeOrganizadorEnLasRutasDelMonitorYElDeMonitorEnLasDelOrganizadorDanNoAutorizado() throws Exception {
        todasDan(operacionesMonitor(compId + 9999, bloqueId + 9999, INEXISTENTE, INEXISTENTE, VIA_9),
                tokenOrganizador, 403, "NO_AUTORIZADO");
        todasDan(operacionesOrganizador(compId + 9999, bloqueId + 9999, INEXISTENTE, INEXISTENTE, VIA_9),
                tokenMonitor, 403, "NO_AUTORIZADO");
    }

    @Test
    void laSesionDeUnParticipanteEnLasRutasDeUsuarioDaNoAutorizado() throws Exception {
        todasDan(operacionesMonitor(compId, viaId, equipoId, martaId, VIA_9), tokenMarta, 403, "NO_AUTORIZADO");
        todasDan(operacionesOrganizador(compId, viaId, equipoId, martaId, VIA_9), tokenMarta, 403,
                "NO_AUTORIZADO");
    }

    // --- monitor: COMPETICION_NO_ENCONTRADA -> RESULTADOS_CERRADOS -> PRUEBA_NO_ENCONTRADA -> NO_AUTORIZADO
    //     (bloque) -> VIA_NO_ASIGNADA -> PARTICIPANTE_NO_ENCONTRADO -> NIVEL_NO_VALIDO / RESULTADO_NO_ENCONTRADO ---

    @Test
    void monitorUnaCompeticionInexistenteGanaATodo() throws Exception {
        todasDan(operacionesMonitor(compId + 9999, bloqueId + 9999, INEXISTENTE, INEXISTENTE, VIA_9), tokenMonitor,
                404, "COMPETICION_NO_ENCONTRADA");
    }

    @Test
    void monitorResultadosCerradosGanaALaPruebaInexistenteYAlBloque() throws Exception {
        datos.ponerEstado(comp, EstadoCompeticion.INSCRIPCION_ABIERTA);
        todasDan(operacionesMonitor(compId, bloqueId + 9999, INEXISTENTE, INEXISTENTE, VIA_9), tokenMonitor, 409,
                "RESULTADOS_CERRADOS");
        datos.ponerEstado(comp, EstadoCompeticion.FINALIZADA);
        todasDan(operacionesMonitor(compId, bloqueId, INEXISTENTE, INEXISTENTE, VIA_9), tokenMonitor, 409,
                "RESULTADOS_CERRADOS");
    }

    @Test
    void monitorUnaPruebaInexistenteGanaAlPermisoYAlRestoDeCodigos() throws Exception {
        todasDan(operacionesMonitor(compId, bloqueId + 9999, INEXISTENTE, INEXISTENTE, VIA_9), tokenMonitor, 404,
                "PRUEBA_NO_ENCONTRADA");
    }

    @Test
    void monitorUnBloqueDaNoAutorizadoAntesQueViaNoAsignadaOLosDatos() throws Exception {
        todasDan(operacionesMonitor(compId, bloqueId, INEXISTENTE, INEXISTENTE, VIA_9), tokenMonitor, 403,
                "NO_AUTORIZADO");
    }

    @Test
    void monitorUnaViaSinSuMonitorDaViaNoAsignadaAntesQueLosDatos() throws Exception {
        todasDan(operacionesMonitor(compId, viaSinMonitorId, INEXISTENTE, INEXISTENTE, VIA_9), tokenMonitor, 403,
                "VIA_NO_ASIGNADA");
    }

    @Test
    void monitorEnSuViaSoloQuedanLosCodigosDeLosDatosEnSuOrden() throws Exception {
        ClienteApi comoUxia = new ClienteApi(mvc, tokenMonitor);

        comoUxia.monitorPrueba(compId, viaId, INEXISTENTE).andExpect(status().isNotFound())
                .andExpect(content().json(error("EQUIPO_NO_ENCONTRADO")));
        // un participante inexistente gana a un nivel malo
        comoUxia.monitorRegistrar(compId, viaId, VIA_9).andExpect(status().isNotFound())
                .andExpect(content().json(error("PARTICIPANTE_NO_ENCONTRADO")));
        comoUxia.monitorRegistrar(compId, viaId, ClienteApi.items(martaId, "VIA_ZONA_9"))
                .andExpect(status().isBadRequest()).andExpect(content().json(error("NIVEL_NO_VALIDO")));
        // borrar: participante inexistente antes que resultado inexistente
        comoUxia.monitorBorrar(compId, viaId, INEXISTENTE).andExpect(status().isNotFound())
                .andExpect(content().json(error("PARTICIPANTE_NO_ENCONTRADO")));
        comoUxia.monitorBorrar(compId, viaId, martaId).andExpect(status().isNotFound())
                .andExpect(content().json(error("RESULTADO_NO_ENCONTRADO")));
    }

    // --- organizador: COMPETICION_NO_ENCONTRADA -> RESULTADOS_CERRADOS -> PRUEBA_NO_ENCONTRADA ->
    //     PARTICIPANTE_NO_ENCONTRADO -> NIVEL_NO_VALIDO / RESULTADO_NO_ENCONTRADO ---

    @Test
    void organizadorUnaCompeticionInexistenteGanaATodo() throws Exception {
        todasDan(operacionesOrganizador(compId + 9999, bloqueId + 9999, INEXISTENTE, INEXISTENTE, VIA_9),
                tokenOrganizador, 404, "COMPETICION_NO_ENCONTRADA");
    }

    @Test
    void organizadorResultadosCerradosGanaALaPruebaInexistente() throws Exception {
        datos.ponerEstado(comp, EstadoCompeticion.INSCRIPCION_ABIERTA);
        todasDan(operacionesOrganizador(compId, bloqueId + 9999, INEXISTENTE, INEXISTENTE, VIA_9),
                tokenOrganizador, 409, "RESULTADOS_CERRADOS");
    }

    @Test
    void organizadorUnaPruebaInexistenteGanaAlParticipanteYAlNivel() throws Exception {
        String base = "/api/competiciones/" + compId + "/resultados/pruebas/" + (bloqueId + 9999);
        todasDan(List.of(
                get(base + "/equipos/" + INEXISTENTE),
                conCuerpo(put(base), VIA_9),
                delete(base + "/participantes/" + INEXISTENTE)), tokenOrganizador, 404, "PRUEBA_NO_ENCONTRADA");
    }

    @Test
    void organizadorElParticipanteInexistenteGanaAlNivelMaloYAlResultadoInexistente() throws Exception {
        ClienteApi comoOrganizador = new ClienteApi(mvc, tokenOrganizador);

        comoOrganizador.resultadosPrueba(compId, bloqueId, INEXISTENTE).andExpect(status().isNotFound())
                .andExpect(content().json(error("EQUIPO_NO_ENCONTRADO")));
        comoOrganizador.resultadosRegistrar(compId, bloqueId, VIA_9).andExpect(status().isNotFound())
                .andExpect(content().json(error("PARTICIPANTE_NO_ENCONTRADO")));
        comoOrganizador.resultadosBorrar(compId, bloqueId, INEXISTENTE).andExpect(status().isNotFound())
                .andExpect(content().json(error("PARTICIPANTE_NO_ENCONTRADO")));
    }

    @Test
    void organizadorAlFinalSoloQuedaElNivelMaloOElResultadoInexistente() throws Exception {
        ClienteApi comoOrganizador = new ClienteApi(mvc, tokenOrganizador);

        // el organizador puede con vías sin monitor: no hay NO_AUTORIZADO ni VIA_NO_ASIGNADA para él
        comoOrganizador.resultadosRegistrar(compId, viaSinMonitorId, ClienteApi.items(martaId, "BLOQUE_INTENTO_1"))
                .andExpect(status().isBadRequest()).andExpect(content().json(error("NIVEL_NO_VALIDO")));
        comoOrganizador.resultadosRegistrar(compId, bloqueId, ClienteApi.items(martaId, "VIA_ZONA_1"))
                .andExpect(status().isBadRequest()).andExpect(content().json(error("NIVEL_NO_VALIDO")));
        comoOrganizador.resultadosBorrar(compId, viaSinMonitorId, martaId).andExpect(status().isNotFound())
                .andExpect(content().json(error("RESULTADO_NO_ENCONTRADO")));
        comoOrganizador.resultadosBorrar(compId, bloqueId, martaId).andExpect(status().isNotFound())
                .andExpect(content().json(error("RESULTADO_NO_ENCONTRADO")));
    }
}
