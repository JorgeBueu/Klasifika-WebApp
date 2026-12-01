package com.klasifika;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.klasifika.config.LimpiezaFlywayTest;
import com.klasifika.directo.CanalParticipante;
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
import com.klasifika.repository.ResultadoRepository;
import java.time.Duration;
import java.time.Instant;
import java.util.function.BooleanSupplier;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/**
 * Spec 010, T2 (RF13, RF14, RF23, RF30, RF33; D46, D51, D58, D66, D67): el canal en directo del
 * participante de punta a punta, con MockMvc asíncrono y espera activa de hasta 3 s como DirectoIT.
 * Misma competición: "San Granito 2027" EN_CURSO con Rocainómanas (Marta y Lucía) y Desplome (Hugo)
 * en Mixta. El reloj es el de prueba: solo se mueve con avanzar() y se deja como estaba.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({LimpiezaFlywayTest.class, DatosPrueba.class, RelojPrueba.Config.class})
class DirectoParticipanteIT {

    private static final ObjectMapper JSON = new ObjectMapper();
    private static final String EQUIPO_Y_COMPETICION = "data:{\"tipos\":[\"equipo\",\"competicion\"]}";
    private static final String SOLO_COMPETICION = "data:{\"tipos\":[\"competicion\"]}";
    private static final String VISIBILIDAD = "data:{\"tipos\":[\"visibilidad\"]}";

    @Autowired private MockMvc mvc;
    @Autowired private DatosPrueba datos;
    @Autowired private CanalParticipante canal;
    @Autowired private RelojPrueba reloj;
    @Autowired private CompeticionRepository competiciones;
    @Autowired private CategoriaRepository categorias;
    @Autowired private PruebaRepository pruebas;
    @Autowired private ParticipanteRepository participantes;
    @Autowired private ResultadoRepository resultados;

    private Instant relojInicial;
    private Organizacion org;
    private Usuario organizador;
    private ClienteApi api;
    private ClienteParticipante cliente;
    private long compId;
    private Competicion comp;
    private Categoria mixta;
    private String codigoRoca;
    private Participante marta;
    private Participante lucia;
    private Participante hugo;
    private String tokenMarta;
    private String tokenLucia;
    private String tokenHugo;

    @BeforeEach
    void preparar() throws Exception {
        relojInicial = reloj.instant();
        org = datos.crearOrganizacion("bonobo");
        organizador = datos.crearUsuario(org, Rol.ORGANIZADOR, true, "clave");
        api = new ClienteApi(mvc, datos.token(organizador));
        cliente = new ClienteParticipante(mvc);
        compId = api.crearCompeticion("San Granito 2027");
        api.abrirInscripcionCon(compId, 6, 4, ClienteApi.PUNTOS_SAN_GRANITO_MAPA).andExpect(status().isOk());
        comp = competiciones.findById(compId).orElseThrow();
        mixta = categorias.findByCompeticionIdOrderByIdAsc(compId).get(0);
        codigoRoca = datos.codigoUnico();
        String codigoDesplome = datos.codigoUnico();
        datos.crearEquipoDirecto(comp, mixta, "Rocainómanas", codigoRoca);
        datos.crearEquipoDirecto(comp, mixta, "Desplome", codigoDesplome);
        JsonNode m = entrar(codigoRoca, "Marta", "8901");
        marta = participante(m);
        tokenMarta = m.get("tokenSesion").asText();
        JsonNode l = entrar(codigoRoca, "Lucía", "4827");
        lucia = participante(l);
        tokenLucia = l.get("tokenSesion").asText();
        JsonNode h = entrar(codigoDesplome, "Hugo", "3718");
        hugo = participante(h);
        tokenHugo = h.get("tokenSesion").asText();
        api.estado(compId, "EN_CURSO").andExpect(status().isOk());
    }

    @AfterEach
    void dejarTodoComoEstaba() {
        reloj.fijar(relojInicial);
        // la base de datos se limpia al crear cada contexto, no entre clases: sin esto, los resultados
        // de aquí romperían un deleteAll() de participantes en una clase posterior (InscripcionConcurrenciaIT)
        resultados.deleteAll();
    }

    // --- utilidades ---

    private JsonNode entrar(String codigo, String nombre, String pin) throws Exception {
        return JSON.readTree(cliente.unirse(codigo, nombre, null, pin).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString());
    }

    private Participante participante(JsonNode respuesta) {
        return participantes.findById(respuesta.get("participante").get("participanteId").asLong()).orElseThrow();
    }

    private static String error(String codigo) {
        return "{\"codigos\":[\"" + codigo + "\"]}";
    }

    private Prueba bloque(int numero) {
        return pruebas.findByCompeticionIdAndTipoOrderByNumeroAsc(compId, TipoPrueba.BLOQUE).get(numero - 1);
    }

    /** Abre el canal con la sesión dada y espera a que llegue "listo". */
    private MvcResult abrir(String token) throws Exception {
        MvcResult r = cliente.directo(token).andExpect(request().asyncStarted()).andReturn();
        esperar(() -> texto(r).contains("event:listo"));
        return r;
    }

    private static String texto(MvcResult r) {
        try {
            return r.getResponse().getContentAsString();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private static long contar(MvcResult r, String evento) {
        return texto(r).lines().filter(l -> l.equals("event:" + evento)).count();
    }

    private static void esperar(BooleanSupplier condicion) throws InterruptedException {
        long limite = System.currentTimeMillis() + 3000;
        while (!condicion.getAsBoolean() && System.currentTimeMillis() < limite) {
            Thread.sleep(20);
        }
    }

    private void esperarCambio(MvcResult r, long antes) throws Exception {
        esperar(() -> contar(r, "cambio") > antes);
        assertThat(contar(r, "cambio")).isEqualTo(antes + 1);
    }

    private void esperarSinCambio(MvcResult r, long antes) throws Exception {
        Thread.sleep(500);
        assertThat(contar(r, "cambio")).isEqualTo(antes);
    }

    private void esperarCierre(long total) throws Exception {
        esperar(() -> canal.suscriptores(compId) == total);
        assertThat(canal.suscriptores(compId)).isEqualTo(total);
    }

    // --- apertura ---

    @Test
    void conLaCabeceraEnviaListoYLasCabecerasContraElBufer() throws Exception {
        MvcResult r = cliente.directo(tokenMarta).andExpect(request().asyncStarted())
                .andExpect(header().string("Cache-Control", "no-cache, no-transform"))
                .andExpect(header().string("X-Accel-Buffering", "no")).andReturn();
        esperar(() -> texto(r).contains("event:listo"));

        assertThat(texto(r)).contains("event:listo").contains("data:{}");
        assertThat(r.getResponse().getContentType()).startsWith("text/event-stream");
        assertThat(canal.suscriptores(compId)).isEqualTo(1);
    }

    // --- avisos por equipo y visibilidad (RF13, D51) ---

    @Test
    void unRegistroDeLuciaLlegaAMartaConEquipoYAHugoSoloComoCompeticion() throws Exception {
        MvcResult deMarta = abrir(tokenMarta);
        MvcResult deHugo = abrir(tokenHugo);

        cliente.registrarBloque(tokenLucia, bloque(1).getId(), "BLOQUE_INTENTO_1").andExpect(status().isOk());

        esperarCambio(deMarta, 0);
        esperarCambio(deHugo, 0);
        assertThat(texto(deMarta)).contains(EQUIPO_Y_COMPETICION);
        assertThat(texto(deHugo)).contains(SOLO_COMPETICION).doesNotContain("equipo\"");
    }

    @Test
    void conLaClasificacionOcultaSoloLlegaLoDelPropioEquipo() throws Exception {
        MvcResult deMarta = abrir(tokenMarta);
        api.ocultar(compId, true).andExpect(status().isOk());
        esperarCambio(deMarta, 0);                  // el aviso "visibilidad"

        cliente.registrarBloque(tokenHugo, bloque(1).getId(), "BLOQUE_INTENTO_1").andExpect(status().isOk());
        esperarSinCambio(deMarta, 1);               // otro equipo y oculta: nada

        cliente.registrarBloque(tokenLucia, bloque(2).getId(), "BLOQUE_INTENTO_1").andExpect(status().isOk());
        esperarCambio(deMarta, 1);                  // el suyo: sí
        assertThat(texto(deMarta)).contains(EQUIPO_Y_COMPETICION);
    }

    @Test
    void elInterruptorAvisaDeLaVisibilidadYRepetirElMismoValorNoAvisa() throws Exception {
        MvcResult r = abrir(tokenMarta);

        api.ocultar(compId, true).andExpect(status().isOk());
        esperarCambio(r, 0);
        assertThat(texto(r)).contains(VISIBILIDAD);

        api.ocultar(compId, true).andExpect(status().isOk());   // ya estaba oculta
        esperarSinCambio(r, 1);

        api.ocultar(compId, false).andExpect(status().isOk());
        esperarCambio(r, 1);
    }

    @Test
    void dosBloquesSeguidosDanComoMuchoUnAvisoPorSegundo() throws Exception {
        MvcResult r = abrir(tokenMarta);

        cliente.registrarBloque(tokenLucia, bloque(1).getId(), "BLOQUE_INTENTO_1").andExpect(status().isOk());
        cliente.registrarBloque(tokenLucia, bloque(2).getId(), "BLOQUE_INTENTO_1").andExpect(status().isOk());

        esperar(() -> contar(r, "cambio") >= 1);
        Thread.sleep(300);
        assertThat(contar(r, "cambio")).isEqualTo(1);       // el segundo espera al final del segundo
        esperar(() -> contar(r, "cambio") >= 2);
        assertThat(contar(r, "cambio")).isEqualTo(2);
    }

    @Test
    void unRegistroEnOtraCompeticionNoLlega() throws Exception {
        Organizacion otraOrg = datos.crearOrganizacion("otra");
        ClienteApi otro = new ClienteApi(mvc, datos.token(datos.crearUsuario(otraOrg, Rol.ORGANIZADOR, true, "clave")));
        long otraId = otro.crearCompeticion("Otra competición");
        otro.abrirInscripcionCon(otraId, 2, 1, ClienteApi.PUNTOS_SAN_GRANITO_MAPA).andExpect(status().isOk());
        Competicion otraComp = competiciones.findById(otraId).orElseThrow();
        Categoria cat = categorias.findByCompeticionIdOrderByIdAsc(otraId).get(0);
        Equipo ajeno = datos.crearEquipoDirecto(otraComp, cat, "Ajena", datos.codigoUnico());
        Participante ana = datos.crearParticipanteDirecto(ajeno, "Ana", "1234");
        otro.estado(otraId, "EN_CURSO").andExpect(status().isOk());
        Prueba bloqueAjeno = pruebas.findByCompeticionIdAndTipoOrderByNumeroAsc(otraId, TipoPrueba.BLOQUE).get(0);
        MvcResult nuestro = abrir(tokenMarta);

        otro.resultadosRegistrar(otraId, bloqueAjeno.getId(), ClienteApi.items(ana.getId(), "BLOQUE_INTENTO_1"))
                .andExpect(status().isNoContent());

        esperarSinCambio(nuestro, 0);
    }

    // --- finalizar y publicar (D66) ---

    @Test
    void finalizarOcultaEnviaEstadoYCierraSePuedeVolverAAbrirYPublicarAvisaYCierra() throws Exception {
        MvcResult r = abrir(tokenMarta);

        api.estado(compId, "FINALIZADA", true).andExpect(status().isOk());

        esperar(() -> contar(r, "estado") > 0);
        assertThat(texto(r)).contains("event:estado").contains("data:{\"estado\":\"FINALIZADA\"}");
        esperarCierre(0);

        // FINALIZADA y oculta: el canal se puede abrir otra vez (RF23), para enterarse de la publicación
        MvcResult otra = abrir(tokenMarta);
        assertThat(canal.suscriptores(compId)).isEqualTo(1);

        api.publicar(compId).andExpect(status().isOk());

        esperar(() -> contar(otra, "cambio") > 0);
        assertThat(texto(otra)).contains(VISIBILIDAD);
        esperarCierre(0);

        // ya publicada: no hay nada que esperar
        cliente.directo(tokenMarta).andExpect(status().isConflict())
                .andExpect(content().json(error("RESULTADOS_CERRADOS")));
    }

    @Test
    void finalizarPublicadaEnviaEstadoYYaNoSePuedeAbrir() throws Exception {
        MvcResult r = abrir(tokenMarta);

        api.estado(compId, "FINALIZADA", false).andExpect(status().isOk());

        esperar(() -> contar(r, "estado") > 0);
        assertThat(contar(r, "estado")).isEqualTo(1);
        esperarCierre(0);
        cliente.directo(tokenMarta).andExpect(status().isConflict())
                .andExpect(content().json(error("RESULTADOS_CERRADOS")));
    }

    // --- sesión vigente (RF14) ---

    @Test
    void xaEstouEnOtroMovilNoAvisaYElCanalViejoSeCierraEnElLatido() throws Exception {
        api.estado(compId, "FINALIZADA", true).andExpect(status().isOk());
        MvcResult viejo = abrir(tokenMarta);

        cliente.xaEstou(codigoRoca, marta.getId(), "8901").andExpect(status().isOk());

        Thread.sleep(300);
        assertThat(contar(viejo, "cambio")).isZero();          // D46: "Xa estou" no publica nada
        assertThat(canal.suscriptores(compId)).isEqualTo(1);   // aún no se ha enterado
        canal.latido();
        esperarCierre(0);
    }

    @Test
    void eliminarAMartaCierraSuCanalEnElSiguienteAvisoSinEnviarleNada() throws Exception {
        MvcResult deMarta = abrir(tokenMarta);
        MvcResult deHugo = abrir(tokenHugo);

        api.eliminarParticipante(compId, marta.getEquipo().getId(), marta.getId()).andExpect(status().isNoContent());

        esperarCambio(deHugo, 0);
        esperarCierre(1);
        assertThat(contar(deMarta, "cambio")).isZero();
    }

    @Test
    void pasadoElPlazoDeSoloLecturaElLatidoCierraElCanal() throws Exception {
        api.estado(compId, "FINALIZADA", true).andExpect(status().isOk());
        abrir(tokenMarta);
        assertThat(canal.suscriptores(compId)).isEqualTo(1);

        reloj.avanzar(Duration.ofDays(20));
        canal.latido();

        esperarCierre(0);
    }

    // --- errores ---

    @Test
    void sinCabeceraOConElTokenEnLaDireccionDa401() throws Exception {
        cliente.directo(null).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/participante/directo?access_token=" + tokenMarta))
                .andExpect(status().isUnauthorized());
        assertThat(canal.suscriptores(compId)).isZero();
    }

    @Test
    void unTokenDeOrganizadorNoEntraEnElAreaDelParticipante() throws Exception {
        // contrato de la 002: en toda /api/participante/** un token que no es de sesión da 401 SESION_NO_VALIDA
        cliente.directo(datos.token(organizador)).andExpect(status().isUnauthorized())
                .andExpect(content().json(error("SESION_NO_VALIDA")));
        assertThat(canal.suscriptores(compId)).isZero();
    }

    @Test
    void conLaInscripcionAbiertaDa409() throws Exception {
        datos.ponerEstado(comp, EstadoCompeticion.INSCRIPCION_ABIERTA);

        cliente.directo(tokenMarta).andExpect(status().isConflict())
                .andExpect(content().json(error("RESULTADOS_CERRADOS")));
        assertThat(canal.suscriptores(compId)).isZero();
    }

    @Test
    void conUnaSesionSustituidaDa401() throws Exception {
        cliente.xaEstou(codigoRoca, marta.getId(), "8901").andExpect(status().isOk());

        cliente.directo(tokenMarta).andExpect(status().isUnauthorized())
                .andExpect(content().json(error("SESION_NO_VALIDA")));
        assertThat(canal.suscriptores(compId)).isZero();
    }
}
