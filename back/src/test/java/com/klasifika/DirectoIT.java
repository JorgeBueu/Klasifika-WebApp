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
import com.klasifika.directo.CanalDirecto;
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
import com.klasifika.service.CambioCompeticion;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/**
 * Spec 009, T2 (RF15, D26, D30, D31, D33): el canal en directo de punta a punta. MockMvc abre el
 * canal (respuesta asíncrona que no termina) y el test mira lo que va llegando a la respuesta, con
 * una espera activa de hasta 3 s. Misma competición que ClasificacionIT: "San Granito 2027" EN_CURSO
 * con Rocainómanas (Marta y Lucía), Desplome (solo Hugo) y Os do Morrazo (nadie) en Mixta, y una
 * categoría Feminina sin equipos. Uxía es la monitora de la vía 1.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({LimpiezaFlywayTest.class, DatosPrueba.class})
@RecordApplicationEvents
class DirectoIT {

    private static final ObjectMapper JSON = new ObjectMapper();

    @Autowired private MockMvc mvc;
    @Autowired private DatosPrueba datos;
    @Autowired private CanalDirecto canal;
    @Autowired private CompeticionRepository competiciones;
    @Autowired private CategoriaRepository categorias;
    @Autowired private PruebaRepository pruebas;
    @Autowired private ParticipanteRepository participantes;
    @Autowired private JwtEncoder encoder;
    @Autowired private ApplicationEvents eventos;

    private Organizacion org;
    private Usuario organizador;
    private ClienteApi api;
    private ClienteParticipante cliente;
    private long compId;
    private Competicion comp;
    private Categoria mixta;
    private Categoria feminina;
    private long equipoRoca;
    private long equipoDesplome;
    private long equipoVacio;
    private String codigoVacio;
    private Participante marta;
    private Participante lucia;
    private Participante hugo;
    private String tokenSesionMarta;
    private Usuario uxia;

    @BeforeEach
    void preparar() throws Exception {
        org = datos.crearOrganizacion("bonobo");
        organizador = datos.crearUsuario(org, Rol.ORGANIZADOR, true, "clave");
        api = new ClienteApi(mvc, datos.token(organizador));
        cliente = new ClienteParticipante(mvc);
        compId = api.crearCompeticion("San Granito 2027");
        api.abrirInscripcionCon(compId, 6, 4, ClienteApi.PUNTOS_SAN_GRANITO_MAPA).andExpect(status().isOk());
        comp = competiciones.findById(compId).orElseThrow();
        mixta = categorias.findByCompeticionIdOrderByIdAsc(compId).get(0);
        feminina = datos.crearCategoria(comp, "Feminina");
        String codigoRoca = datos.codigoUnico();
        String codigoDesplome = datos.codigoUnico();
        codigoVacio = datos.codigoUnico();
        equipoRoca = datos.crearEquipoDirecto(comp, mixta, "Rocainómanas", codigoRoca).getId();
        equipoDesplome = datos.crearEquipoDirecto(comp, mixta, "Desplome", codigoDesplome).getId();
        equipoVacio = datos.crearEquipoDirecto(comp, mixta, "Os do Morrazo", codigoVacio).getId();
        JsonNode m = entrar(codigoRoca, "Marta", "8901");
        marta = participante(m);
        tokenSesionMarta = m.get("tokenSesion").asText();
        lucia = participante(entrar(codigoRoca, "Lucía", "4827"));
        hugo = participante(entrar(codigoDesplome, "Hugo", "3718"));
        uxia = datos.crearMonitor(org, "uxia" + UUID.randomUUID().toString().substring(0, 8));
        datos.asignarVia(via(1), uxia);
        api.estado(compId, "EN_CURSO").andExpect(status().isOk());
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

    private Prueba via(int numero) {
        return pruebas.findByCompeticionIdAndTipoOrderByNumeroAsc(compId, TipoPrueba.VIA).get(numero - 1);
    }

    /** Abre el canal con la cabecera Authorization y espera a que llegue "listo". */
    private MvcResult abrir(ClienteApi cliente, long id) throws Exception {
        MvcResult r = cliente.resultadosDirecto(id).andExpect(request().asyncStarted()).andReturn();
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

    /** Espera activa de hasta 3 s a que se cumpla la condición. */
    private static void esperar(BooleanSupplier condicion) throws InterruptedException {
        long limite = System.currentTimeMillis() + 3000;
        while (!condicion.getAsBoolean() && System.currentTimeMillis() < limite) {
            Thread.sleep(20);
        }
    }

    /** Espera a que llegue el siguiente "cambio" y comprueba que llega exactamente uno más. */
    private void esperarCambio(MvcResult r, long antes) throws Exception {
        esperar(() -> contar(r, "cambio") > antes);
        assertThat(contar(r, "cambio")).isEqualTo(antes + 1);
    }

    /** Da tiempo a que llegara un aviso que no debería llegar, y comprueba que no llegó. */
    private void esperarSinCambio(MvcResult r, long antes) throws Exception {
        Thread.sleep(500);
        assertThat(contar(r, "cambio")).isEqualTo(antes);
    }

    private String tokenConVida(Usuario u, long segundos) {
        Instant ahora = Instant.now().truncatedTo(ChronoUnit.SECONDS);
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .subject(String.valueOf(u.getId()))
                .claim("organizacion_id", org.getId())
                .claim("rol", "ORGANIZADOR")
                .issuedAt(ahora)
                .expiresAt(ahora.plusSeconds(segundos))
                .build();
        return encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();
    }

    private long avisosPublicados(long id) {
        return eventos.stream(CambioCompeticion.class)
                .filter(e -> e.competicionId() == id && e.tipo() == CambioCompeticion.Tipo.CAMBIO).count();
    }

    // --- apertura ---

    @Test
    void abrirConLaCabeceraEnviaListoYDevuelveLasCabecerasContraElBufer() throws Exception {
        MvcResult r = api.resultadosDirecto(compId).andExpect(request().asyncStarted())
                .andExpect(header().string("Cache-Control", "no-cache, no-transform"))
                .andExpect(header().string("X-Accel-Buffering", "no")).andReturn();
        esperar(() -> texto(r).contains("event:listo"));

        assertThat(texto(r)).contains("event:listo").contains("data:{}");
        assertThat(r.getResponse().getContentType()).startsWith("text/event-stream");
        assertThat(canal.suscriptores(compId)).isEqualTo(1);
    }

    // --- avisos de cada tipo de cambio (D33) ---

    @Test
    void unRegistroDelParticipanteGeneraCambio() throws Exception {
        MvcResult r = abrir(api, compId);

        cliente.registrarBloque(tokenSesionMarta, bloque(1).getId(), "BLOQUE_INTENTO_1")
                .andExpect(status().isOk());

        esperarCambio(r, 0);
    }

    @Test
    void unRegistroDelMonitorGeneraCambio() throws Exception {
        MvcResult r = abrir(api, compId);
        ClienteApi comoUxia = new ClienteApi(mvc, datos.token(uxia));

        comoUxia.monitorRegistrar(compId, via(1).getId(), ClienteApi.items(lucia.getId(), "VIA_ZONA_1"))
                .andExpect(status().isNoContent());

        esperarCambio(r, 0);
    }

    @Test
    void unRegistroYUnBorradoDelOrganizadorGeneranCambio() throws Exception {
        MvcResult r = abrir(api, compId);

        api.resultadosRegistrar(compId, bloque(2).getId(), ClienteApi.items(marta.getId(), "BLOQUE_INTENTO_2"))
                .andExpect(status().isNoContent());
        esperarCambio(r, 0);

        api.resultadosBorrar(compId, bloque(2).getId(), marta.getId()).andExpect(status().isNoContent());
        esperarCambio(r, 1);
    }

    @Test
    void corregirUnNivelGeneraCambioPeroRepetirElMismoNoGeneraNinguno() throws Exception {
        api.resultadosRegistrar(compId, bloque(1).getId(), ClienteApi.items(marta.getId(), "BLOQUE_INTENTO_1"))
                .andExpect(status().isNoContent());
        MvcResult r = abrir(api, compId);

        // el mismo nivel: no cambia nada, no se avisa
        api.resultadosRegistrar(compId, bloque(1).getId(), ClienteApi.items(marta.getId(), "BLOQUE_INTENTO_1"))
                .andExpect(status().isNoContent());
        esperarSinCambio(r, 0);

        // otro nivel: sí
        api.resultadosRegistrar(compId, bloque(1).getId(), ClienteApi.items(marta.getId(), "BLOQUE_INTENTO_3"))
                .andExpect(status().isNoContent());
        esperarCambio(r, 0);
    }

    @Test
    void unRegistroRechazadoNoAvisaANadie() throws Exception {
        MvcResult r = abrir(api, compId);

        // nivel de vía en un bloque: NIVEL_NO_VALIDO, se deshace todo
        api.resultadosRegistrar(compId, bloque(1).getId(), ClienteApi.items(marta.getId(), "VIA_ZONA_1"))
                .andExpect(status().isBadRequest());

        esperarSinCambio(r, 0);
    }

    @Test
    void laEntradaDeUnParticipanteNuevoGeneraCambio() throws Exception {
        MvcResult r = abrir(api, compId);

        cliente.unirse(codigoVacio, "Iago", null, "5566").andExpect(status().isCreated());

        esperarCambio(r, 0);
    }

    @Test
    void elCambioDeNombreOCategoriaDeUnEquipoGeneraCambio() throws Exception {
        MvcResult r = abrir(api, compId);

        api.editarEquipo(compId, equipoDesplome, "{\"nombre\":\"Desplome 2\",\"categoriaId\":" + mixta.getId() + "}")
                .andExpect(status().isOk());
        esperarCambio(r, 0);

        api.editarEquipo(compId, equipoDesplome, "{\"nombre\":\"Desplome 2\",\"categoriaId\":" + feminina.getId() + "}")
                .andExpect(status().isOk());
        esperarCambio(r, 1);
    }

    @Test
    void crearYEliminarUnEquipoGeneranCambio() throws Exception {
        MvcResult r = abrir(api, compId);

        api.crearEquipo(compId, "Nube", mixta.getId()).andExpect(status().isCreated());
        esperarCambio(r, 0);

        api.eliminarEquipo(compId, equipoVacio).andExpect(status().isNoContent());
        esperarCambio(r, 1);
    }

    @Test
    void editarYEliminarUnParticipanteGeneranCambio() throws Exception {
        MvcResult r = abrir(api, compId);

        api.editarParticipante(compId, equipoRoca, lucia.getId(), "{\"nombre\":\"Lucía R.\",\"tallaCamiseta\":null}")
                .andExpect(status().isOk());
        esperarCambio(r, 0);

        api.eliminarParticipante(compId, equipoRoca, lucia.getId()).andExpect(status().isNoContent());
        esperarCambio(r, 1);
    }

    @Test
    void corregirSusDatosElParticipantePublicaElAvisoAunqueSoloCambieLaTalla() throws Exception {
        // en EN_CURSO no hay canal; la corrección propia solo existe con la inscripción abierta
        datos.ponerEstado(comp, EstadoCompeticion.INSCRIPCION_ABIERTA);
        long antes = avisosPublicados(compId);

        cliente.corregirYo(tokenSesionMarta, "{\"nombre\":\"Marta\",\"tallaCamiseta\":\"M\"}")
                .andExpect(status().isOk());

        assertThat(avisosPublicados(compId)).isEqualTo(antes + 1);
    }

    @Test
    void elInterruptorDeLaClasificacionNoLlegaAlOrganizador() throws Exception {
        MvcResult r = abrir(api, compId);

        // spec 010 (D10): al organizador no le cambia nada, es quien lo apaga y lo enciende
        api.ocultar(compId, true).andExpect(status().isOk());
        api.ocultar(compId, false).andExpect(status().isOk());

        esperarSinCambio(r, 0);
        assertThat(canal.suscriptores(compId)).isEqualTo(1);
    }

    // --- aislamiento ---

    @Test
    void unCambioEnOtraCompeticionDeOtraOrganizacionNoLlega() throws Exception {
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

        MvcResult nuestro = abrir(api, compId);
        MvcResult suyo = abrir(otro, otraId);

        otro.resultadosRegistrar(otraId, bloqueAjeno.getId(), ClienteApi.items(ana.getId(), "BLOQUE_INTENTO_1"))
                .andExpect(status().isNoContent());

        esperarCambio(suyo, 0);
        esperarSinCambio(nuestro, 0);
        assertThat(canal.suscriptores(compId)).isEqualTo(1);
        assertThat(canal.suscriptores(otraId)).isEqualTo(1);
    }

    // --- cierres ---

    @Test
    void finalizarEnviaEstadoCierraElCanalYDejaCeroSuscriptores() throws Exception {
        MvcResult r = abrir(api, compId);
        MvcResult otra = abrir(api, compId);
        assertThat(canal.suscriptores(compId)).isEqualTo(2);

        api.estado(compId, "FINALIZADA").andExpect(status().isOk());

        esperar(() -> contar(r, "estado") > 0 && contar(otra, "estado") > 0);
        assertThat(texto(r)).contains("event:estado").contains("data:{\"estado\":\"FINALIZADA\"}");
        assertThat(texto(otra)).contains("event:estado");
        assertThat(canal.suscriptores(compId)).isZero();
        // y ya no se puede abrir otro
        api.resultadosDirecto(compId).andExpect(status().isConflict())
                .andExpect(content().json(error("RESULTADOS_CERRADOS")));
    }

    @Test
    void elCanalSeCierraAlCaducarElToken() throws Exception {
        ClienteApi conVidaCorta = new ClienteApi(mvc, tokenConVida(organizador, 2));
        MvcResult r = abrir(conVidaCorta, compId);
        assertThat(canal.suscriptores(compId)).isEqualTo(1);

        // el token vale 2 s como máximo y la espera es de hasta 3 s
        esperar(() -> canal.suscriptores(compId) == 0);

        assertThat(canal.suscriptores(compId)).isZero();
        assertThat(texto(r)).contains("event:listo");
    }

    // --- errores ---

    @Test
    void sinCabeceraOConElTokenEnLaDireccionDa401() throws Exception {
        String ruta = "/api/competiciones/" + compId + "/resultados/directo";

        mvc.perform(get(ruta)).andExpect(status().isUnauthorized())
                .andExpect(content().json(error("NO_AUTENTICADO")));
        // D26: el token en la dirección no se acepta
        mvc.perform(get(ruta + "?access_token=" + datos.token(organizador)))
                .andExpect(status().isUnauthorized()).andExpect(content().json(error("NO_AUTENTICADO")));
        assertThat(canal.suscriptores(compId)).isZero();
    }

    @Test
    void conUnTokenCaducadoDa401() throws Exception {
        String ruta = "/api/competiciones/" + compId + "/resultados/directo";
        Instant ahora = Instant.now().truncatedTo(ChronoUnit.SECONDS);
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .subject(String.valueOf(organizador.getId()))
                .claim("organizacion_id", org.getId())
                .claim("rol", "ORGANIZADOR")
                .issuedAt(ahora.minus(Duration.ofHours(13)))
                .expiresAt(ahora.minus(Duration.ofHours(1)))
                .build();
        String caducado = encoder.encode(
                        JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();

        mvc.perform(get(ruta).header(HttpHeaders.AUTHORIZATION, "Bearer " + caducado))
                .andExpect(status().isUnauthorized()).andExpect(content().json(error("NO_AUTENTICADO")));
        assertThat(canal.suscriptores(compId)).isZero();
    }

    @Test
    void unMonitorOUnaSesionDeParticipanteDan403() throws Exception {
        ClienteApi comoUxia = new ClienteApi(mvc, datos.token(uxia));
        ClienteApi comoMarta = new ClienteApi(mvc, tokenSesionMarta);

        for (ClienteApi c : List.of(comoUxia, comoMarta)) {
            c.resultadosDirecto(compId).andExpect(status().isForbidden())
                    .andExpect(content().json(error("NO_AUTORIZADO")));
        }
        assertThat(canal.suscriptores(compId)).isZero();
    }

    @Test
    void otraOrganizacionOUnaCompeticionInexistenteDan404() throws Exception {
        Organizacion otraOrg = datos.crearOrganizacion("otra");
        ClienteApi otro = new ClienteApi(mvc, datos.token(datos.crearUsuario(otraOrg, Rol.ORGANIZADOR, true, "clave")));

        otro.resultadosDirecto(compId).andExpect(status().isNotFound())
                .andExpect(content().json(error("COMPETICION_NO_ENCONTRADA")));
        api.resultadosDirecto(999999999L).andExpect(status().isNotFound())
                .andExpect(content().json(error("COMPETICION_NO_ENCONTRADA")));
        assertThat(canal.suscriptores(compId)).isZero();
    }

    @Test
    void soloSePuedeAbrirEnEnCurso() throws Exception {
        for (EstadoCompeticion estado : List.of(EstadoCompeticion.BORRADOR, EstadoCompeticion.INSCRIPCION_ABIERTA,
                EstadoCompeticion.FINALIZADA)) {
            datos.ponerEstado(comp, estado);

            api.resultadosDirecto(compId).andExpect(status().isConflict())
                    .andExpect(content().json(error("RESULTADOS_CERRADOS")));
        }
        assertThat(canal.suscriptores(compId)).isZero();
    }
}
