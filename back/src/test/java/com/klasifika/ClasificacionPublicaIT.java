package com.klasifika;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.klasifika.config.LimpiezaFlywayTest;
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
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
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
import org.springframework.test.web.servlet.ResultActions;

/**
 * Spec 011, T1 (RF1 a RF5, RF8, RF32 sin el canal; D15, D35, D36, D39, D44, D45, D47, D57, D59, D61,
 * D65): la clasificación pública, sin credencial. San Granito por parejas con Mixta (Rocainómanas con
 * Marta y Lucía, As Xabarinas da Rocha con Ana, Os do Morrazo sin nadie), Feminina (Gatas do Granito
 * con Paula) y Masculina vacía; y una individual con Antón "Pendente", Brais y Carla. El reloj es el de
 * prueba: se finaliza el 12/06/2027 a las 19:00Z (21:00 en Madrid) y la dirección vale hasta el 27/06.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({LimpiezaFlywayTest.class, DatosPrueba.class, RelojPrueba.Config.class})
class ClasificacionPublicaIT {

    private static final ObjectMapper JSON = new ObjectMapper();
    private static final Instant FINALIZADA_A_LAS_21 = Instant.parse("2027-06-12T19:00:00Z");
    private static final Instant ULTIMO_SEGUNDO = Instant.parse("2027-06-27T21:59:59Z");
    private static final Instant CIERRE = Instant.parse("2027-06-27T22:00:00Z");

    @Autowired private MockMvc mvc;
    @Autowired private DatosPrueba datos;
    @Autowired private RelojPrueba reloj;
    @Autowired private JwtEncoder encoder;
    @Autowired private CompeticionRepository competiciones;
    @Autowired private CategoriaRepository categorias;
    @Autowired private PruebaRepository pruebas;
    @Autowired private ParticipanteRepository participantes;

    private Organizacion org;
    private Usuario organizador;
    private String tokenOrganizador;
    private ClienteApi api;
    private ClienteParticipante cliente;
    private ClientePublico publico;
    private long compId;
    private Competicion comp;
    private String codigo;
    private Categoria mixta;
    private Categoria feminina;
    private Categoria masculina;
    private long equipoRoca;
    private long equipoXabarinas;
    private long equipoVacio;
    private long equipoGatas;
    private Participante marta;
    private Participante lucia;
    private Participante ana;
    private Participante paula;
    private String tokenMarta;

    @BeforeEach
    void preparar() throws Exception {
        reloj.fijar(Instant.parse("2027-06-12T10:00:00Z"));
        org = datos.crearOrganizacion("bonobo");
        organizador = datos.crearUsuario(org, Rol.ORGANIZADOR, true, "clave");
        tokenOrganizador = datos.token(organizador);
        api = new ClienteApi(mvc, tokenOrganizador);
        cliente = new ClienteParticipante(mvc);
        publico = new ClientePublico(mvc);
        compId = api.crearCompeticion("San Granito 2027");
        api.abrirInscripcionCon(compId, 6, 4, ClienteApi.PUNTOS_SAN_GRANITO_MAPA).andExpect(status().isOk());
        comp = competiciones.findById(compId).orElseThrow();
        codigo = comp.getCodigoPublico();
        mixta = categorias.findByCompeticionIdOrderByIdAsc(compId).get(0);
        feminina = datos.crearCategoria(comp, "Feminina");
        masculina = datos.crearCategoria(comp, "Masculina");
        String codigoRoca = datos.codigoUnico();
        String codigoXabarinas = datos.codigoUnico();
        String codigoGatas = datos.codigoUnico();
        equipoRoca = datos.crearEquipoDirecto(comp, mixta, "Rocainómanas", codigoRoca).getId();
        equipoXabarinas = datos.crearEquipoDirecto(comp, mixta, "As Xabarinas da Rocha", codigoXabarinas).getId();
        equipoVacio = datos.crearEquipoDirecto(comp, mixta, "Os do Morrazo", datos.codigoUnico()).getId();
        equipoGatas = datos.crearEquipoDirecto(comp, feminina, "Gatas do Granito", codigoGatas).getId();
        JsonNode m = entrar(codigoRoca, "Marta", "8901");
        marta = participante(m);
        tokenMarta = m.get("tokenSesion").asText();
        lucia = participante(entrar(codigoRoca, "Lucía", "4827"));
        ana = participante(entrar(codigoXabarinas, "Ana", "3718"));
        paula = participante(entrar(codigoGatas, "Paula", "2951"));
    }

    @AfterEach
    void devolverElReloj() {
        reloj.fijar(Instant.now().truncatedTo(ChronoUnit.SECONDS));
    }

    // --- utilidades ---

    private JsonNode entrar(String codigoEquipo, String nombre, String pin) throws Exception {
        return JSON.readTree(cliente.unirse(codigoEquipo, nombre, null, pin).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString());
    }

    private Participante participante(JsonNode respuesta) {
        return participantes.findById(respuesta.get("participante").get("participanteId").asLong()).orElseThrow();
    }

    private static String error(String codigoError) {
        return "{\"codigos\":[\"" + codigoError + "\"]}";
    }

    private static JsonNode leer(ResultActions r) throws Exception {
        return JSON.readTree(r.andReturn().getResponse().getContentAsString());
    }

    private String leerTexto(String codigoPublico) throws Exception {
        return publico.clasificacion(codigoPublico).andExpect(status().isOk()).andReturn().getResponse()
                .getContentAsString();
    }

    private JsonNode leerPublica() throws Exception {
        return JSON.readTree(leerTexto(codigo));
    }

    private JsonNode categoria(JsonNode clasificacion, int indice) {
        return clasificacion.get("categorias").get(indice);
    }

    private static List<String> nombres(JsonNode categoria) {
        List<String> r = new ArrayList<>();
        categoria.get("equipos").forEach(f -> r.add(f.get("nombre").asText()));
        return r;
    }

    private Prueba bloque(int numero) {
        return pruebas.findByCompeticionIdAndTipoOrderByNumeroAsc(compId, TipoPrueba.BLOQUE).get(numero - 1);
    }

    private void empezar() throws Exception {
        api.estado(compId, "EN_CURSO").andExpect(status().isOk());
    }

    private void finalizarEn(Instant instante, boolean ocultar) throws Exception {
        reloj.fijar(instante);
        api.estado(compId, "FINALIZADA", ocultar).andExpect(status().isOk());
    }

    // --- sin credencial, en cada estado (RF3 a RF5, D47) ---

    @Test
    void enBorradorYEnInscripcionAbiertaSoloLlegaLaCabeceraAunqueEsteOculta() throws Exception {
        // BORRADOR: una competición recién creada (sin abrir)
        long borrador = api.crearCompeticion("Borrador");
        String codigoBorrador = competiciones.findById(borrador).orElseThrow().getCodigoPublico();
        JsonNode b = JSON.readTree(leerTexto(codigoBorrador));
        assertThat(b.get("estado").asText()).isEqualTo("BORRADOR");
        assertThat(b.get("oculta").asBoolean()).isFalse();
        assertThat(b.get("categorias").size()).isZero();
        api.ocultar(borrador, true).andExpect(status().isOk());
        assertThat(JSON.readTree(leerTexto(codigoBorrador)).get("oculta").asBoolean()).isTrue();

        // INSCRIPCION_ABIERTA: sin categorías ni equipos, aunque haya (RF5)
        datos.crearResultado(marta, bloque(1), "BLOQUE_INTENTO_1", null);
        JsonNode i = leerPublica();
        assertThat(i.get("estado").asText()).isEqualTo("INSCRIPCION_ABIERTA");
        assertThat(i.get("oculta").asBoolean()).isFalse();
        assertThat(i.get("categorias").size()).isZero();
        assertThat(i.get("competicion").asText()).isEqualTo(comp.getNombre());
        assertThat(i.get("organizacion").asText()).isEqualTo(org.getNombre());
        assertThat(i.get("individual").asBoolean()).isFalse();
        assertThat(i.get("caducaEn").isNull()).isTrue();

        api.ocultar(compId, true).andExpect(status().isOk());
        JsonNode oculta = leerPublica();
        assertThat(oculta.get("oculta").asBoolean()).isTrue();
        assertThat(oculta.get("categorias").size()).isZero();
    }

    @Test
    void enCursoVisibleLlegaTodoEnElOrdenDeLaConfiguracionConLosMismosPuntosQueElOrganizador() throws Exception {
        empezar();
        datos.crearResultado(marta, bloque(1), "BLOQUE_INTENTO_1", null);   // 10
        datos.crearResultado(lucia, bloque(1), "BLOQUE_INTENTO_1", null);   // 10 -> Rocainómanas 20
        datos.crearResultado(ana, bloque(1), "BLOQUE_INTENTO_2", null);     // 8
        datos.crearResultado(paula, bloque(1), "BLOQUE_INTENTO_1", null);   // 10

        JsonNode c = leerPublica();

        assertThat(c.get("estado").asText()).isEqualTo("EN_CURSO");
        assertThat(c.get("oculta").asBoolean()).isFalse();
        assertThat(c.get("caducaEn").isNull()).isTrue();
        assertThat(c.get("categorias").size()).isEqualTo(3);
        assertThat(categoria(c, 0).get("categoriaId").asLong()).isEqualTo(mixta.getId());
        assertThat(categoria(c, 0).get("nombre").asText()).isEqualTo("Mixta");
        assertThat(categoria(c, 1).get("categoriaId").asLong()).isEqualTo(feminina.getId());
        assertThat(categoria(c, 2).get("categoriaId").asLong()).isEqualTo(masculina.getId());
        assertThat(categoria(c, 2).get("equipos").size()).isZero();   // las vacías también llegan
        assertThat(nombres(categoria(c, 0))).containsExactly("Rocainómanas", "As Xabarinas da Rocha", "Os do Morrazo");

        JsonNode delOrganizador = leer(api.resultadosClasificacion(compId).andExpect(status().isOk()));
        for (int i = 0; i < 3; i++) {
            JsonNode a = categoria(c, i).get("equipos");
            JsonNode b = categoria(delOrganizador, i).get("equipos");
            assertThat(a.size()).isEqualTo(b.size());
            for (int j = 0; j < a.size(); j++) {
                assertThat(a.get(j).get("equipoId")).isEqualTo(b.get(j).get("equipoId"));
                assertThat(a.get(j).get("posicion")).isEqualTo(b.get(j).get("posicion"));
                assertThat(a.get(j).get("puntos")).isEqualTo(b.get(j).get("puntos"));
                assertThat(a.get(j).get("empate")).isEqualTo(b.get(j).get("empate"));
            }
        }
    }

    @Test
    void enCursoOcultaNoLlegaNingunaCategoria() throws Exception {
        empezar();
        datos.crearResultado(marta, bloque(1), "BLOQUE_INTENTO_1", null);
        api.ocultar(compId, true).andExpect(status().isOk());

        String texto = leerTexto(codigo);
        JsonNode c = JSON.readTree(texto);

        assertThat(c.get("estado").asText()).isEqualTo("EN_CURSO");
        assertThat(c.get("oculta").asBoolean()).isTrue();
        assertThat(c.get("categorias").size()).isZero();
        assertThat(texto).doesNotContain("Rocainómanas", "Gatas", "posicion", "puntos");
    }

    @Test
    void enFinalizadaOcultaYPublicadaLlegaLaFechaLimite() throws Exception {
        empezar();
        datos.crearResultado(marta, bloque(1), "BLOQUE_INTENTO_1", null);
        finalizarEn(FINALIZADA_A_LAS_21, true);

        JsonNode oculta = leerPublica();
        assertThat(oculta.get("estado").asText()).isEqualTo("FINALIZADA");
        assertThat(oculta.get("oculta").asBoolean()).isTrue();
        assertThat(oculta.get("caducaEn").asText()).isEqualTo(CIERRE.toString());
        assertThat(oculta.get("categorias").size()).isZero();

        api.publicar(compId).andExpect(status().isOk());
        JsonNode publicada = leerPublica();
        assertThat(publicada.get("estado").asText()).isEqualTo("FINALIZADA");
        assertThat(publicada.get("oculta").asBoolean()).isFalse();
        assertThat(publicada.get("caducaEn").asText()).isEqualTo(CIERRE.toString());
        assertThat(publicada.get("categorias").size()).isEqualTo(3);
        assertThat(categoria(publicada, 0).get("equipos").get(0).get("puntos").asInt()).isEqualTo(10);
    }

    // --- contenido (RF3, D15, D39, D65) ---

    @Test
    void laRespuestaNoTraeIntegrantesNiNombresDePersonasPeroSiElIdDeCadaEquipo() throws Exception {
        empezar();
        datos.crearResultado(marta, bloque(1), "BLOQUE_INTENTO_1", null);

        String texto = leerTexto(codigo);
        JsonNode c = JSON.readTree(texto);

        assertThat(texto).doesNotContain("integrantes", "sinNadieDentro", "Marta", "Lucía", "Ana", "Paula");
        Iterator<String> campos = categoria(c, 0).get("equipos").get(0).fieldNames();
        List<String> lista = new ArrayList<>();
        campos.forEachRemaining(lista::add);
        assertThat(lista).containsExactlyInAnyOrder("equipoId", "nombre", "posicion", "empate", "puntos");
        assertThat(categoria(c, 0).get("equipos").get(0).get("equipoId").asLong()).isEqualTo(equipoRoca);
        assertThat(categoria(c, 0).get("equipos").get(1).get("equipoId").asLong()).isEqualTo(equipoXabarinas);
        assertThat(categoria(c, 1).get("equipos").get(0).get("equipoId").asLong()).isEqualTo(equipoGatas);
    }

    @Test
    void unEquipoSinNadieDentroApareceConCeroPuntos() throws Exception {
        empezar();
        datos.crearResultado(marta, bloque(1), "BLOQUE_INTENTO_1", null);

        JsonNode vacio = categoria(leerPublica(), 0).get("equipos").get(2);

        assertThat(vacio.get("equipoId").asLong()).isEqualTo(equipoVacio);
        assertThat(vacio.get("nombre").asText()).isEqualTo("Os do Morrazo");
        assertThat(vacio.get("puntos").asInt()).isZero();
    }

    @Test
    void enIndividualLaInscripcionPendienteNoApareceYLasPosicionesNoTienenHuecos() throws Exception {
        Organizacion otraOrg = datos.crearOrganizacion("otra");
        Competicion ind = datos.crearCompeticion(otraOrg, "Bloque de iniciación", LocalDate.of(2027, 6, 19));
        ind = datos.ponerModalidad(ind, 1);
        datos.ponerEstado(ind, EstadoCompeticion.INSCRIPCION_ABIERTA);
        Categoria unica = datos.crearCategoria(ind, "Xeral");
        datos.crearEquipoDirecto(ind, unica, "Antón", datos.codigoUnico());
        String codigoBrais = datos.codigoUnico();
        String codigoCarla = datos.codigoUnico();
        long idBrais = datos.crearEquipoDirecto(ind, unica, "Brais", codigoBrais).getId();
        long idCarla = datos.crearEquipoDirecto(ind, unica, "Carla", codigoCarla).getId();
        entrar(codigoBrais, "Brais", "8901");
        entrar(codigoCarla, "Carla", "4827");
        datos.ponerEstado(ind, EstadoCompeticion.EN_CURSO);

        String texto = leerTexto(ind.getCodigoPublico());
        JsonNode c = JSON.readTree(texto);

        assertThat(c.get("individual").asBoolean()).isTrue();
        assertThat(nombres(categoria(c, 0))).containsExactly("Brais", "Carla");
        assertThat(categoria(c, 0).get("equipos").get(0).get("posicion").asInt()).isEqualTo(1);
        assertThat(categoria(c, 0).get("equipos").get(1).get("posicion").asInt()).isEqualTo(2);
        assertThat(categoria(c, 0).get("equipos").get(0).get("equipoId").asLong()).isEqualTo(idBrais);
        assertThat(categoria(c, 0).get("equipos").get(1).get("equipoId").asLong()).isEqualTo(idCarla);
        assertThat(texto).doesNotContain("Antón");
    }

    // --- la cabecera Authorization se ignora; X-Robots-Tag (RF32, D54, D61) ---

    @Test
    void cualquierCabeceraAuthorizationDaLaMismaRespuestaQueSinCabecera() throws Exception {
        empezar();
        datos.crearResultado(marta, bloque(1), "BLOQUE_INTENTO_1", null);
        String sinCabecera = leerTexto(codigo);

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

        for (String cabecera : new String[] {"Bearer " + tokenOrganizador, "Bearer " + jwtCaducado,
                "Bearer " + tokenMarta, "Bearer basura", "Bearer a.b.c", "Basura sin esquema"}) {
            publico.clasificacion(codigo, cabecera).andExpect(status().isOk())
                    .andExpect(content().json(sinCabecera, true));
        }
        // también con un código que no existe: 404 de siempre, nunca 401
        publico.clasificacion("ZZZZZZZZZZZZ", "Bearer basura").andExpect(status().isNotFound());
    }

    @Test
    void todasLasRespuestasLlevanXRobotsTagNoindex() throws Exception {
        publico.clasificacion(codigo).andExpect(status().isOk()).andExpect(header().string("X-Robots-Tag", "noindex"));
        publico.clasificacion("abc").andExpect(status().isNotFound())
                .andExpect(header().string("X-Robots-Tag", "noindex"));
        empezar();
        finalizarEn(FINALIZADA_A_LAS_21, false);
        reloj.fijar(CIERRE);
        publico.clasificacion(codigo).andExpect(status().isGone())
                .andExpect(header().string("X-Robots-Tag", "noindex"));
    }

    // --- errores (RF8, D44, D57) ---

    @Test
    void unCodigoMalFormadoOInexistenteOEliminadoDa404() throws Exception {
        publico.clasificacion("abc").andExpect(status().isNotFound())
                .andExpect(content().json(error("CLASIFICACION_PUBLICA_NO_ENCONTRADA")));
        publico.clasificacion(codigo.toLowerCase()).andExpect(status().isNotFound());   // mayúsculas exactas
        publico.clasificacion(codigo.substring(1)).andExpect(status().isNotFound());    // 11 caracteres
        // 12 caracteres válidos que no existen
        publico.clasificacion("ZZZZZZZZZZZZ").andExpect(status().isNotFound())
                .andExpect(content().json(error("CLASIFICACION_PUBLICA_NO_ENCONTRADA")));

        // una competición eliminada
        long otra = api.crearCompeticion("Se eliminará");
        String codigoOtra = competiciones.findById(otra).orElseThrow().getCodigoPublico();
        publico.clasificacion(codigoOtra).andExpect(status().isOk());
        api.eliminar(otra).andExpect(status().isNoContent());
        publico.clasificacion(codigoOtra).andExpect(status().isNotFound())
                .andExpect(content().json(error("CLASIFICACION_PUBLICA_NO_ENCONTRADA")));
    }

    @Test
    void laDireccionValeHastaElUltimoSegundoDelDia15() throws Exception {
        empezar();
        finalizarEn(FINALIZADA_A_LAS_21, false);

        reloj.fijar(ULTIMO_SEGUNDO);
        publico.clasificacion(codigo).andExpect(status().isOk());

        reloj.fijar(CIERRE);
        publico.clasificacion(codigo).andExpect(status().isGone())
                .andExpect(content().json(error("CLASIFICACION_PUBLICA_CADUCADA")));
    }

    @Test
    void enFinalizadaSinFechaFinLaDireccionYaEstaCaducada() throws Exception {
        empezar();
        finalizarEn(FINALIZADA_A_LAS_21, false);
        datos.ponerFechaFin(comp, null);

        publico.clasificacion(codigo).andExpect(status().isGone())
                .andExpect(content().json(error("CLASIFICACION_PUBLICA_CADUCADA")));
    }

    @Test
    void cincuentaCodigosInexistentesSeguidosNoBloqueanNada() throws Exception {
        for (int i = 0; i < 50; i++) {
            publico.clasificacion("ZZZZZZZZZZZ" + (i % 2 == 0 ? "Y" : "X")).andExpect(status().isNotFound());
        }
        publico.clasificacion(codigo).andExpect(status().isOk());
    }

    // --- el organizador recibe los datos de la ligazón (RF2, D59, P10) ---

    @Test
    void elOrganizadorRecibeSuCodigoEnCadaEstado() throws Exception {
        JsonNode d = leer(api.detalle(compId).andExpect(status().isOk()));
        assertThat(d.get("ligazonPublica").get("codigo").asText()).isEqualTo(codigo);
        assertThat(d.get("ligazonPublica").get("caducaEn").isNull()).isTrue();
        assertThat(d.get("ligazonPublica").get("ultimoDia").isNull()).isTrue();
        assertThat(d.get("ligazonPublica").get("caducada").asBoolean()).isFalse();

        // también en BORRADOR
        long borrador = api.crearCompeticion("Borrador");
        JsonNode b = leer(api.detalle(borrador).andExpect(status().isOk()));
        assertThat(b.get("ligazonPublica").get("codigo").asText())
                .isEqualTo(competiciones.findById(borrador).orElseThrow().getCodigoPublico());

        empezar();
        assertThat(leer(api.detalle(compId)).get("ligazonPublica").get("codigo").asText()).isEqualTo(codigo);
    }

    @Test
    void enFinalizadaLaLigazonTraeLaFechaLimiteYSeMarcaCaducadaDespues() throws Exception {
        empezar();
        finalizarEn(FINALIZADA_A_LAS_21, false);

        JsonNode l = leer(api.detalle(compId)).get("ligazonPublica");
        assertThat(l.get("codigo").asText()).isEqualTo(codigo);
        assertThat(l.get("caducaEn").asText()).isEqualTo(CIERRE.toString());
        assertThat(l.get("ultimoDia").asText()).isEqualTo("2027-06-27");
        assertThat(l.get("caducada").asBoolean()).isFalse();

        reloj.fijar(CIERRE);
        JsonNode despues = leer(api.detalle(compId)).get("ligazonPublica");
        assertThat(despues.get("caducada").asBoolean()).isTrue();
        assertThat(despues.get("ultimoDia").asText()).isEqualTo("2027-06-27");
    }

    @Test
    void enFinalizadaSinFechaFinLaLigazonEstaCaducadaYSinFecha() throws Exception {
        empezar();
        finalizarEn(FINALIZADA_A_LAS_21, false);
        datos.ponerFechaFin(comp, null);

        JsonNode l = leer(api.detalle(compId)).get("ligazonPublica");
        assertThat(l.get("caducada").asBoolean()).isTrue();
        assertThat(l.get("ultimoDia").isNull()).isTrue();
        assertThat(l.get("caducaEn").isNull()).isTrue();
    }

    @Test
    void otraOrganizacionNoVeNiLaCompeticionNiSuCodigo() throws Exception {
        Organizacion otra = datos.crearOrganizacion("otra");
        ClienteApi apiOtra = new ClienteApi(mvc,
                datos.token(datos.crearUsuario(otra, Rol.ORGANIZADOR, true, "clave")));

        apiOtra.detalle(compId).andExpect(status().isNotFound());
    }

    @Test
    void elCodigoPublicoNoCambiaAlCambiarDeEstadoNiAlPublicar() throws Exception {
        empezar();
        finalizarEn(FINALIZADA_A_LAS_21, true);
        api.publicar(compId).andExpect(status().isOk());

        assertThat(competiciones.findById(compId).orElseThrow().getCodigoPublico()).isEqualTo(codigo);
    }
}
