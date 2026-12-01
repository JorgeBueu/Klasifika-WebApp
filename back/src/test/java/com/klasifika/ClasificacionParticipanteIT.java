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
import com.klasifika.entity.Participante;
import com.klasifika.entity.Prueba;
import com.klasifika.entity.Rol;
import com.klasifika.entity.TipoPrueba;
import com.klasifika.entity.Usuario;
import com.klasifika.repository.CategoriaRepository;
import com.klasifika.repository.CompeticionRepository;
import com.klasifika.repository.ParticipanteRepository;
import com.klasifika.repository.PruebaRepository;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Spec 010, T1 (RF4, RF5, RF8 en el servidor, D5, D15, D21, D45, D70): la clasificación del
 * participante. San Granito por parejas EN_CURSO (bloques 10/8/5): Mixta con Rocainómanas (Marta y
 * Lucía), As Xabarinas da Rocha (Ana) y Os do Morrazo (nadie); Feminina con Gatas do Granito (Paula);
 * Masculina sin equipos.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({LimpiezaFlywayTest.class, DatosPrueba.class})
class ClasificacionParticipanteIT {

    private static final ObjectMapper JSON = new ObjectMapper();

    @Autowired private MockMvc mvc;
    @Autowired private DatosPrueba datos;
    @Autowired private CompeticionRepository competiciones;
    @Autowired private CategoriaRepository categorias;
    @Autowired private PruebaRepository pruebas;
    @Autowired private ParticipanteRepository participantes;

    private ClienteApi api;
    private ClienteParticipante cliente;
    private String tokenOrganizador;
    private long compId;
    private Competicion comp;
    private Categoria mixta;
    private Categoria feminina;
    private Categoria masculina;
    private long equipoRoca;
    private long equipoXabarinas;
    private long equipoVacio;
    private long equipoGatas;
    private String codigoRoca;
    private Participante marta;
    private Participante lucia;
    private Participante ana;
    private Participante paula;
    private String tokenMarta;

    @BeforeEach
    void preparar() throws Exception {
        Organizacion org = datos.crearOrganizacion("bonobo");
        Usuario organizador = datos.crearUsuario(org, Rol.ORGANIZADOR, true, "clave");
        tokenOrganizador = datos.token(organizador);
        api = new ClienteApi(mvc, tokenOrganizador);
        cliente = new ClienteParticipante(mvc);
        compId = api.crearCompeticion("San Granito 2027");
        api.abrirInscripcionCon(compId, 6, 4, ClienteApi.PUNTOS_SAN_GRANITO_MAPA).andExpect(status().isOk());
        comp = competiciones.findById(compId).orElseThrow();
        mixta = categorias.findByCompeticionIdOrderByIdAsc(compId).get(0);
        feminina = datos.crearCategoria(comp, "Feminina");
        masculina = datos.crearCategoria(comp, "Masculina");
        codigoRoca = datos.codigoUnico();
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

    private String leerTexto(String token) throws Exception {
        return cliente.clasificacion(token).andExpect(status().isOk()).andReturn().getResponse()
                .getContentAsString();
    }

    private JsonNode leer(String token) throws Exception {
        return JSON.readTree(leerTexto(token));
    }

    private JsonNode categoria(JsonNode clasificacion, int indice) {
        return clasificacion.get("categorias").get(indice);
    }

    private static List<String> nombres(JsonNode categoria) {
        List<String> r = new ArrayList<>();
        categoria.get("equipos").forEach(f -> r.add(f.get("nombre").asText()));
        return r;
    }

    // --- contenido (RF4, RF8, D5, D15) ---

    @Test
    void martaVeTodasLasCategoriasConPosicionNombreYPuntosYSuEquipoId() throws Exception {
        datos.crearResultado(marta, bloque(1), "BLOQUE_INTENTO_1", null);   // 10
        datos.crearResultado(lucia, bloque(1), "BLOQUE_INTENTO_1", null);   // 10 -> Rocainómanas 20
        datos.crearResultado(ana, bloque(1), "BLOQUE_INTENTO_2", null);     // 8
        datos.crearResultado(paula, bloque(1), "BLOQUE_INTENTO_1", null);   // 10

        JsonNode c = leer(tokenMarta);

        assertThat(c.get("estadoCompeticion").asText()).isEqualTo("EN_CURSO");
        assertThat(c.get("oculta").asBoolean()).isFalse();
        assertThat(c.get("equipoId").asLong()).isEqualTo(equipoRoca);
        assertThat(c.get("categoriaId").asLong()).isEqualTo(mixta.getId());
        // todas las categorías, en el orden de la configuración, también la vacía
        assertThat(c.get("categorias").size()).isEqualTo(3);
        assertThat(categoria(c, 0).get("categoriaId").asLong()).isEqualTo(mixta.getId());
        assertThat(categoria(c, 1).get("categoriaId").asLong()).isEqualTo(feminina.getId());
        assertThat(categoria(c, 2).get("categoriaId").asLong()).isEqualTo(masculina.getId());
        assertThat(categoria(c, 2).get("equipos").size()).isZero();

        assertThat(nombres(categoria(c, 0))).containsExactly("Rocainómanas", "As Xabarinas da Rocha", "Os do Morrazo");
        JsonNode roca = categoria(c, 0).get("equipos").get(0);
        assertThat(roca.get("equipoId").asLong()).isEqualTo(equipoRoca);
        assertThat(roca.get("posicion").asInt()).isEqualTo(1);
        assertThat(roca.get("puntos").asInt()).isEqualTo(20);
        assertThat(roca.get("empate").asBoolean()).isFalse();
        JsonNode xabarinas = categoria(c, 0).get("equipos").get(1);
        assertThat(xabarinas.get("equipoId").asLong()).isEqualTo(equipoXabarinas);
        assertThat(xabarinas.get("posicion").asInt()).isEqualTo(2);
        assertThat(xabarinas.get("puntos").asInt()).isEqualTo(8);
        // un equipo sin nadie dentro (RF8) aparece con su posición y 0 pts
        JsonNode vacio = categoria(c, 0).get("equipos").get(2);
        assertThat(vacio.get("equipoId").asLong()).isEqualTo(equipoVacio);
        assertThat(vacio.get("posicion").asInt()).isEqualTo(3);
        assertThat(vacio.get("puntos").asInt()).isZero();
        assertThat(categoria(c, 1).get("equipos").get(0).get("equipoId").asLong()).isEqualTo(equipoGatas);
    }

    @Test
    void laRespuestaNoTraeIntegrantesNiSinNadieDentroNiNombresDePersonas() throws Exception {
        String texto = leerTexto(tokenMarta);

        assertThat(texto).doesNotContain("integrantes", "sinNadieDentro", "Lucía", "Marta", "Ana", "Paula");
        // cada fila trae exactamente estos cinco campos (D5, D15)
        Iterator<String> campos = categoria(JSON.readTree(texto), 0).get("equipos").get(0).fieldNames();
        List<String> lista = new ArrayList<>();
        campos.forEachRemaining(lista::add);
        assertThat(lista).containsExactlyInAnyOrder("equipoId", "nombre", "posicion", "empate", "puntos");
    }

    @Test
    void posicionesYPuntosCoincidenConLosDeLaClasificacionDelOrganizador() throws Exception {
        datos.crearResultado(marta, bloque(1), "BLOQUE_INTENTO_1", null);
        datos.crearResultado(ana, bloque(1), "BLOQUE_INTENTO_2", null);

        JsonNode participante = leer(tokenMarta);
        JsonNode organizador = JSON.readTree(api.resultadosClasificacion(compId).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString());

        for (int i = 0; i < 3; i++) {
            JsonNode a = categoria(participante, i).get("equipos");
            JsonNode b = categoria(organizador, i).get("equipos");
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
    void losEquiposConLosMismosPuntosEmpatanYElSiguienteSaltaLaPosicion() throws Exception {
        datos.crearResultado(marta, bloque(1), "BLOQUE_INTENTO_1", null);   // Rocainómanas 10
        datos.crearResultado(ana, bloque(1), "BLOQUE_INTENTO_1", null);     // As Xabarinas 10

        JsonNode mix = categoria(leer(tokenMarta), 0);

        assertThat(nombres(mix)).containsExactly("As Xabarinas da Rocha", "Rocainómanas", "Os do Morrazo");
        assertThat(mix.get("equipos").get(0).get("posicion").asInt()).isEqualTo(1);
        assertThat(mix.get("equipos").get(0).get("empate").asBoolean()).isTrue();
        assertThat(mix.get("equipos").get(1).get("posicion").asInt()).isEqualTo(1);
        assertThat(mix.get("equipos").get(1).get("empate").asBoolean()).isTrue();
        assertThat(mix.get("equipos").get(2).get("posicion").asInt()).isEqualTo(3);
        assertThat(mix.get("equipos").get(2).get("empate").asBoolean()).isFalse();
    }

    // --- individual: las inscripciones "Pendente" no aparecen (D45, D70) ---

    @Test
    void enIndividualLaInscripcionPendienteNoApareceYLasPosicionesNoTienenHuecos() throws Exception {
        Competicion ind = datos.crearCompeticion(datos.crearOrganizacion("otra"), "Bloque de iniciación",
                java.time.LocalDate.of(2027, 6, 19));
        ind = datos.ponerModalidad(ind, 1);
        datos.ponerEstado(ind, EstadoCompeticion.INSCRIPCION_ABIERTA);
        Categoria unica = datos.crearCategoria(ind, "Xeral");
        String codigoAnton = datos.codigoUnico();
        datos.crearEquipoDirecto(ind, unica, "Antón", codigoAnton);
        String codigoBrais = datos.codigoUnico();
        long idBrais = datos.crearEquipoDirecto(ind, unica, "Brais", codigoBrais).getId();
        String codigoCarla = datos.codigoUnico();
        long idCarla = datos.crearEquipoDirecto(ind, unica, "Carla", codigoCarla).getId();
        String tokenBrais = entrar(codigoBrais, "Brais", "8901").get("tokenSesion").asText();
        entrar(codigoCarla, "Carla", "4827");
        datos.ponerEstado(ind, EstadoCompeticion.EN_CURSO);
        Organizacion orgInd = ind.getOrganizacion();
        ClienteApi apiInd = new ClienteApi(mvc,
                datos.token(datos.crearUsuario(orgInd, Rol.ORGANIZADOR, true, "clave")));

        // el participante ve "1.º Brais, 2.º Carla", sin Antón y sin huecos
        JsonNode c = leer(tokenBrais);
        JsonNode filas = categoria(c, 0).get("equipos");
        assertThat(nombres(categoria(c, 0))).containsExactly("Brais", "Carla");
        assertThat(filas.get(0).get("posicion").asInt()).isEqualTo(1);
        assertThat(filas.get(1).get("posicion").asInt()).isEqualTo(2);
        assertThat(filas.get(0).get("equipoId").asLong()).isEqualTo(idBrais);
        assertThat(filas.get(1).get("equipoId").asLong()).isEqualTo(idCarla);
        assertThat(c.get("equipoId").asLong()).isEqualTo(idBrais);
        assertThat(leerTexto(tokenBrais)).doesNotContain("Antón");

        // el organizador sigue viendo a Antón primero (orden alfabético a 0 puntos)
        JsonNode org = JSON.readTree(apiInd.resultadosClasificacion(ind.getId()).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString());
        assertThat(nombres(org.get("categorias").get(0))).containsExactly("Antón", "Brais", "Carla");
        assertThat(org.get("categorias").get(0).get("equipos").get(0).get("posicion").asInt()).isEqualTo(1);

        // cuando Antón entra, cuenta
        entrar(codigoAnton, "Antón", "3718");
        assertThat(nombres(categoria(leer(tokenBrais), 0))).containsExactly("Antón", "Brais", "Carla");
    }

    // --- oculta (RF5, D21) ---

    @Test
    void conLaClasificacionOcultaSoloLlegaElEstadoYQueEstaOculta() throws Exception {
        datos.crearResultado(marta, bloque(1), "BLOQUE_INTENTO_1", null);
        api.ocultar(compId, true).andExpect(status().isOk());

        String texto = leerTexto(tokenMarta);
        JsonNode c = JSON.readTree(texto);

        assertThat(c.get("estadoCompeticion").asText()).isEqualTo("EN_CURSO");
        assertThat(c.get("oculta").asBoolean()).isTrue();
        assertThat(c.get("equipoId").isNull()).isTrue();
        assertThat(c.get("categoriaId").isNull()).isTrue();
        assertThat(c.get("categorias").size()).isZero();
        assertThat(texto).doesNotContain("Rocainómanas", "Gatas", "posicion", "puntos");
        // "Puntos" no cambia: los resultados siguen llegando
        cliente.resultados(tokenMarta).andExpect(status().isOk()).andExpect(jsonPath("$.totalEquipo").value(10));
    }

    // --- estados y errores ---

    @Test
    void enInscripcionAbiertaDaResultadosCerrados() throws Exception {
        datos.ponerEstado(comp, EstadoCompeticion.INSCRIPCION_ABIERTA);

        cliente.clasificacion(tokenMarta).andExpect(status().isConflict())
                .andExpect(content().json(error("RESULTADOS_CERRADOS")));
    }

    @Test
    void sinSesionOConUnaSesionSustituidaDaSesionNoValida() throws Exception {
        cliente.clasificacion(null).andExpect(status().isUnauthorized());
        cliente.clasificacion("a".repeat(43)).andExpect(status().isUnauthorized())
                .andExpect(content().json(error("SESION_NO_VALIDA")));

        // Marta entra en otro móvil: el token viejo deja de valer
        new ClienteParticipante(mvc).xaEstou(codigoRoca, marta.getId(), "8901").andExpect(status().isOk());
        cliente.clasificacion(tokenMarta).andExpect(status().isUnauthorized())
                .andExpect(content().json(error("SESION_NO_VALIDA")));
    }

    @Test
    void conElTokenDeUnOrganizadorNoSeLeeLaClasificacion() throws Exception {
        // en el área del participante un token que no es de participante da siempre SESION_NO_VALIDA
        // (RespuestaNoAutorizado, spec 002): el plan decía 403 NO_AUTORIZADO, pero el área ya no lo usa
        cliente.clasificacion(tokenOrganizador).andExpect(status().isUnauthorized())
                .andExpect(content().json(error("SESION_NO_VALIDA")));
    }

    @Test
    void pasadoElPlazoDeLecturaDaSesionFinalizada() throws Exception {
        datos.ponerEstado(comp, EstadoCompeticion.FINALIZADA);   // fecha_fin vacía: sin periodo (D57)

        cliente.clasificacion(tokenMarta).andExpect(status().isUnauthorized())
                .andExpect(content().json(error("SESION_FINALIZADA")));
    }
}
