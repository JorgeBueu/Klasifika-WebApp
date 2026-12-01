package com.klasifika;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.klasifika.config.LimpiezaFlywayTest;
import com.klasifika.directo.CanalPublico;
import com.klasifika.entity.Categoria;
import com.klasifika.entity.Competicion;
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
import java.time.temporal.ChronoUnit;
import java.util.function.BooleanSupplier;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/**
 * Spec 011, T2 (RF6, RF7, RF27, RF32; D46, D58, D60): el canal público de punta a punta, con MockMvc
 * asíncrono y espera activa de hasta 3 s como DirectoParticipanteIT. "San Granito 2027" EN_CURSO con
 * Rocainómanas (Marta y Lucía) y Desplome (Hugo) en Mixta; los registros los hacen los participantes
 * con su sesión y el canal público se abre siempre sin credencial. El máximo de conexiones (503) se
 * prueba en DirectoPublicoCompletoIT, que necesita otro máximo. El reloj es el de prueba.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({LimpiezaFlywayTest.class, DatosPrueba.class, RelojPrueba.Config.class})
class DirectoPublicoIT {

    private static final ObjectMapper JSON = new ObjectMapper();
    private static final String CLASIFICACION = "data:{\"tipos\":[\"clasificacion\"]}";
    private static final String VISIBILIDAD = "data:{\"tipos\":[\"visibilidad\"]}";

    @Autowired private MockMvc mvc;
    @Autowired private JwtEncoder encoder;
    @Autowired private DatosPrueba datos;
    @Autowired private CanalPublico canal;
    @Autowired private RelojPrueba reloj;
    @Autowired private CompeticionRepository competiciones;
    @Autowired private CategoriaRepository categorias;
    @Autowired private PruebaRepository pruebas;
    @Autowired private ParticipanteRepository participantes;
    @Autowired private ResultadoRepository resultados;

    private Organizacion org;
    private Usuario organizador;
    private ClienteApi api;
    private ClienteParticipante cliente;
    private ClientePublico publico;
    private long compId;
    private Competicion comp;
    private String codigo;
    private String tokenLucia;
    private String tokenHugo;

    @BeforeEach
    void preparar() throws Exception {
        reloj.fijar(Instant.parse("2027-06-12T10:00:00Z"));
        org = datos.crearOrganizacion("bonobo");
        organizador = datos.crearUsuario(org, Rol.ORGANIZADOR, true, "clave");
        api = new ClienteApi(mvc, datos.token(organizador));
        cliente = new ClienteParticipante(mvc);
        publico = new ClientePublico(mvc);
        compId = api.crearCompeticion("San Granito 2027");
        api.abrirInscripcionCon(compId, 6, 4, ClienteApi.PUNTOS_SAN_GRANITO_MAPA).andExpect(status().isOk());
        comp = competiciones.findById(compId).orElseThrow();
        codigo = comp.getCodigoPublico();
        Categoria mixta = categorias.findByCompeticionIdOrderByIdAsc(compId).get(0);
        String codigoRoca = datos.codigoUnico();
        String codigoDesplome = datos.codigoUnico();
        datos.crearEquipoDirecto(comp, mixta, "Rocainómanas", codigoRoca);
        datos.crearEquipoDirecto(comp, mixta, "Desplome", codigoDesplome);
        entrar(codigoRoca, "Marta", "8901");
        tokenLucia = entrar(codigoRoca, "Lucía", "4827").get("tokenSesion").asText();
        tokenHugo = entrar(codigoDesplome, "Hugo", "3718").get("tokenSesion").asText();
        api.estado(compId, "EN_CURSO").andExpect(status().isOk());
    }

    @AfterEach
    void dejarTodoComoEstaba() {
        reloj.fijar(Instant.now().truncatedTo(ChronoUnit.SECONDS));
        // la base de datos se limpia al crear cada contexto, no entre clases: sin esto, los resultados
        // de aquí romperían un deleteAll() de participantes en una clase posterior
        resultados.deleteAll();
    }

    // --- utilidades ---

    private JsonNode entrar(String codigoEquipo, String nombre, String pin) throws Exception {
        return JSON.readTree(cliente.unirse(codigoEquipo, nombre, null, pin).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString());
    }

    private static String error(String codigoError) {
        return "{\"codigos\":[\"" + codigoError + "\"]}";
    }

    private Prueba bloque(int numero) {
        return pruebas.findByCompeticionIdAndTipoOrderByNumeroAsc(compId, TipoPrueba.BLOQUE).get(numero - 1);
    }

    private MvcResult abrir() throws Exception {
        return abrir(null);
    }

    /** Abre el canal público (con la cabecera Authorization dada, o sin ella) y espera a "listo". */
    private MvcResult abrir(String authorization) throws Exception {
        MvcResult r = publico.directo(codigo, authorization).andExpect(request().asyncStarted()).andReturn();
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

    // --- apertura sin credencial (RF32, RF27) ---

    @Test
    void sinCabeceraEnviaListoYLasCabecerasContraElBufer() throws Exception {
        MvcResult r = publico.directo(codigo).andExpect(request().asyncStarted())
                .andExpect(header().string("Cache-Control", "no-cache, no-transform"))
                .andExpect(header().string("X-Accel-Buffering", "no"))
                .andExpect(header().string("X-Robots-Tag", "noindex")).andReturn();
        esperar(() -> texto(r).contains("event:listo"));

        assertThat(texto(r)).contains("event:listo").contains("data:{}");
        assertThat(r.getResponse().getContentType()).startsWith("text/event-stream");
        assertThat(canal.suscriptores(compId)).isEqualTo(1);
    }

    @Test
    void unaCabeceraBasuraSeIgnoraYTambienEnviaListo() throws Exception {
        MvcResult r = abrir("Bearer basura");

        assertThat(texto(r)).contains("event:listo");
        assertThat(canal.suscriptores(compId)).isEqualTo(1);
    }

    @Test
    void unJwtDeOrganizadorCaducadoEnAuthorizationSeIgnoraYElCanalSeAbre() throws Exception {
        Instant ahora = Instant.now().truncatedTo(ChronoUnit.SECONDS);
        JwtClaimsSet caducado = JwtClaimsSet.builder()
                .subject(String.valueOf(organizador.getId()))
                .claim("organizacion_id", org.getId())
                .claim("rol", "ORGANIZADOR")
                .issuedAt(ahora.minus(Duration.ofHours(13)))
                .expiresAt(ahora.minus(Duration.ofHours(1)))
                .build();
        String jwtCaducado = encoder.encode(
                JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), caducado)).getTokenValue();

        MvcResult r = abrir("Bearer " + jwtCaducado);

        assertThat(texto(r)).contains("event:listo");
        assertThat(canal.suscriptores(compId)).isEqualTo(1);
    }

    // --- avisos (RF6, D58) ---

    @Test
    void unRegistroDeLuciaAvisaDeLaClasificacion() throws Exception {
        MvcResult r = abrir();

        cliente.registrarBloque(tokenLucia, bloque(1).getId(), "BLOQUE_INTENTO_1").andExpect(status().isOk());

        esperarCambio(r, 0);
        assertThat(texto(r)).contains(CLASIFICACION);
    }

    @Test
    void conLaClasificacionOcultaUnRegistroNoAvisaDeNada() throws Exception {
        MvcResult r = abrir();
        api.ocultar(compId, true).andExpect(status().isOk());
        esperarCambio(r, 0);                          // el aviso "visibilidad"
        assertThat(texto(r)).contains(VISIBILIDAD);

        cliente.registrarBloque(tokenHugo, bloque(1).getId(), "BLOQUE_INTENTO_1").andExpect(status().isOk());

        esperarSinCambio(r, 1);
    }

    @Test
    void elInterruptorAvisaDeLaVisibilidadYRepetirElMismoValorNoAvisa() throws Exception {
        MvcResult r = abrir();

        api.ocultar(compId, true).andExpect(status().isOk());
        esperarCambio(r, 0);
        assertThat(texto(r)).contains(VISIBILIDAD);

        api.ocultar(compId, true).andExpect(status().isOk());   // ya estaba oculta
        esperarSinCambio(r, 1);

        api.ocultar(compId, false).andExpect(status().isOk());
        esperarCambio(r, 1);
    }

    @Test
    void unRegistroEnOtraCompeticionNoLlega() throws Exception {
        Organizacion otraOrg = datos.crearOrganizacion("otra");
        ClienteApi otro = new ClienteApi(mvc, datos.token(datos.crearUsuario(otraOrg, Rol.ORGANIZADOR, true, "clave")));
        long otraId = otro.crearCompeticion("Otra competición");
        otro.abrirInscripcionCon(otraId, 2, 1, ClienteApi.PUNTOS_SAN_GRANITO_MAPA).andExpect(status().isOk());
        Competicion otraComp = competiciones.findById(otraId).orElseThrow();
        Categoria cat = categorias.findByCompeticionIdOrderByIdAsc(otraId).get(0);
        var ajeno = datos.crearEquipoDirecto(otraComp, cat, "Ajena", datos.codigoUnico());
        Participante ana = datos.crearParticipanteDirecto(ajeno, "Ana", "1234");
        otro.estado(otraId, "EN_CURSO").andExpect(status().isOk());
        Prueba bloqueAjeno = pruebas.findByCompeticionIdAndTipoOrderByNumeroAsc(otraId, TipoPrueba.BLOQUE).get(0);
        MvcResult nuestro = abrir();

        otro.resultadosRegistrar(otraId, bloqueAjeno.getId(), ClienteApi.items(ana.getId(), "BLOQUE_INTENTO_1"))
                .andExpect(status().isNoContent());

        esperarSinCambio(nuestro, 0);
    }

    // --- finalizar y publicar (D46) ---

    @Test
    void finalizarOcultaEnviaEstadoYCierraSePuedeVolverAAbrirYPublicarAvisaYCierra() throws Exception {
        MvcResult r = abrir();

        api.estado(compId, "FINALIZADA", true).andExpect(status().isOk());

        esperar(() -> contar(r, "estado") > 0);
        assertThat(texto(r)).contains("event:estado").contains("data:{\"estado\":\"FINALIZADA\"}");
        esperarCierre(0);

        // FINALIZADA y oculta: el canal se puede abrir otra vez, para enterarse de la publicación
        MvcResult otra = abrir();
        assertThat(canal.suscriptores(compId)).isEqualTo(1);

        api.publicar(compId).andExpect(status().isOk());

        esperar(() -> contar(otra, "cambio") > 0);
        assertThat(texto(otra)).contains(VISIBILIDAD);
        esperarCierre(0);

        // ya publicada: no hay nada que esperar
        publico.directo(codigo).andExpect(status().isConflict())
                .andExpect(content().json(error("RESULTADOS_CERRADOS")))
                .andExpect(header().string("X-Robots-Tag", "noindex"));
    }

    @Test
    void finalizarPublicadaEnviaEstadoYYaNoSePuedeAbrir() throws Exception {
        MvcResult r = abrir();

        api.estado(compId, "FINALIZADA", false).andExpect(status().isOk());

        esperar(() -> contar(r, "estado") > 0);
        assertThat(contar(r, "estado")).isEqualTo(1);
        esperarCierre(0);
        publico.directo(codigo).andExpect(status().isConflict())
                .andExpect(content().json(error("RESULTADOS_CERRADOS")));
    }

    // --- eliminar (RF7, D60) ---

    @Test
    void eliminarLaCompeticionCierraLosCanalesSinEnviarNadaYLaLecturaDa404() throws Exception {
        api.estado(compId, "FINALIZADA", true).andExpect(status().isOk());
        MvcResult a = abrir();
        MvcResult b = abrir();
        assertThat(canal.suscriptores(compId)).isEqualTo(2);

        api.eliminar(compId).andExpect(status().isNoContent());

        esperarCierre(0);
        assertThat(contar(a, "cambio") + contar(a, "estado")).isZero();   // solo el "listo"
        assertThat(contar(b, "cambio") + contar(b, "estado")).isZero();
        publico.clasificacion(codigo).andExpect(status().isNotFound())
                .andExpect(content().json(error("CLASIFICACION_PUBLICA_NO_ENCONTRADA")));
        publico.directo(codigo).andExpect(status().isNotFound())
                .andExpect(content().json(error("CLASIFICACION_PUBLICA_NO_ENCONTRADA")));
    }

    // --- errores ---

    @Test
    void conLaInscripcionAbiertaDa409() throws Exception {
        datos.ponerEstado(comp, EstadoCompeticion.INSCRIPCION_ABIERTA);

        publico.directo(codigo).andExpect(status().isConflict())
                .andExpect(content().json(error("RESULTADOS_CERRADOS")));
        assertThat(canal.suscriptores(compId)).isZero();
    }

    @Test
    void unCodigoInventadoOConFormatoNoValidoDa404ConXRobotsTag() throws Exception {
        publico.directo("K7M4XQ2ABCDE").andExpect(status().isNotFound())
                .andExpect(content().json(error("CLASIFICACION_PUBLICA_NO_ENCONTRADA")))
                .andExpect(header().string("X-Robots-Tag", "noindex"));
        publico.directo("abc").andExpect(status().isNotFound())
                .andExpect(content().json(error("CLASIFICACION_PUBLICA_NO_ENCONTRADA")));
    }

    @Test
    void pasadoElPlazoDeSoloLecturaAbrirDa410() throws Exception {
        api.estado(compId, "FINALIZADA", true).andExpect(status().isOk());
        abrir();
        assertThat(canal.suscriptores(compId)).isEqualTo(1);

        reloj.avanzar(Duration.ofDays(20));

        publico.directo(codigo).andExpect(status().isGone())
                .andExpect(content().json(error("CLASIFICACION_PUBLICA_CADUCADA")))
                .andExpect(header().string("X-Robots-Tag", "noindex"));
    }
}
