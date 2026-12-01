package com.klasifika;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.klasifika.config.LimpiezaFlywayTest;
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
import com.klasifika.service.BorradoDatosService;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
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

/**
 * Spec 012, T1 (RF1 a RF10, RF15 a RF17, RF20; D17, D18, D22, D28, D30, D36, D37): el borrado de los
 * datos personales, llamando a {@link BorradoDatosService#ejecutarPendientes()} con el reloj de
 * prueba. San Granito por parejas con Rocainómanas (Marta y Lucía, con resultados), Os do Morrazo
 * (nadie) y "Marta e Lucía" (Paula); y competiciones individuales con inscripciones "Pendente".
 * Finalizado el 12/06/2027 a las 19:00Z (21:00 en Madrid): el cierre es el 27/06 a las 22:00Z.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({LimpiezaFlywayTest.class, DatosPrueba.class, RelojPrueba.Config.class})
class BorradoDatosIT {

    private static final ObjectMapper JSON = new ObjectMapper();
    private static final Instant FIN = Instant.parse("2027-06-12T19:00:00Z");
    private static final Instant ULTIMO_SEGUNDO = Instant.parse("2027-06-27T21:59:59Z");
    private static final Instant CIERRE = Instant.parse("2027-06-27T22:00:00Z");

    @Autowired private MockMvc mvc;
    @Autowired private DatosPrueba datos;
    @Autowired private RelojPrueba reloj;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private BorradoDatosService borrado;
    @Autowired private CompeticionRepository competiciones;
    @Autowired private CategoriaRepository categorias;
    @Autowired private PruebaRepository pruebas;
    @Autowired private ParticipanteRepository participantes;

    private Organizacion org;
    private ClienteApi api;
    private ClienteParticipante cliente;
    private long compId;
    private Competicion comp;
    private Categoria mixta;
    private String codigoRoca;
    private long equipoRoca;
    private long equipoMorrazo;
    private long equipoMarta;
    private Participante marta;
    private Participante lucia;
    private Participante paula;
    private String tokenMarta;
    private Usuario uxia;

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
        String codigoMarta = datos.codigoUnico();
        equipoRoca = datos.crearEquipoDirecto(comp, mixta, "Rocainómanas", codigoRoca).getId();
        equipoMorrazo = datos.crearEquipoDirecto(comp, mixta, "Os do Morrazo", datos.codigoUnico()).getId();
        equipoMarta = datos.crearEquipoDirecto(comp, mixta, "Marta e Lucía", codigoMarta).getId();
        JsonNode m = entrar(codigoRoca, "Marta", "M", "8901");
        marta = participante(m);
        tokenMarta = m.get("tokenSesion").asText();
        lucia = participante(entrar(codigoRoca, "Lucía", "S", "4827"));
        paula = participante(entrar(codigoMarta, "Paula", "L", "2951"));
        uxia = datos.crearMonitor(org, "uxia" + UUID.randomUUID().toString().substring(0, 8));
        api.estado(compId, "EN_CURSO").andExpect(status().isOk());
        datos.crearResultado(marta, bloque(1), "BLOQUE_INTENTO_1", null);            // 10
        datos.crearResultado(marta, via(1), "VIA_ZONA_3", uxia);                     // 20
        datos.crearResultado(lucia, bloque(1), "BLOQUE_INTENTO_2", null);            // 8
        datos.crearResultado(paula, bloque(2), "BLOQUE_INTENTO_3", null);            // 5
        // el PIN de Lucía estaba temporal y con fallos y bloqueos
        jdbc.update("UPDATE participante SET pin_temporal = true, intentos_pin_fallidos = 3, "
                + "bloqueos_pin_seguidos = 2, fecha_bloqueo_pin = now() WHERE id = ?", lucia.getId());
    }

    @AfterEach
    void devolverElReloj() {
        reloj.fijar(Instant.now().truncatedTo(ChronoUnit.SECONDS));
    }

    // --- utilidades ---

    private JsonNode entrar(String codigo, String nombre, String talla, String pin) throws Exception {
        return JSON.readTree(cliente.unirse(codigo, nombre, talla, pin).andExpect(status().isCreated())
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

    private void finalizar(long id) throws Exception {
        reloj.fijar(FIN);
        api.estado(id, "FINALIZADA").andExpect(status().isOk());
    }

    private int ejecutar(Instant cuando) {
        reloj.fijar(cuando);
        return borrado.ejecutarPendientes();
    }

    private List<Map<String, Object>> filasParticipante(long competicionId) {
        return jdbc.queryForList("SELECT p.* FROM participante p JOIN equipo e ON e.id = p.equipo_id "
                + "WHERE e.competicion_id = ? ORDER BY p.id", competicionId);
    }

    private List<String> nombresParticipantes(long competicionId) {
        return jdbc.queryForList("SELECT p.nombre FROM participante p JOIN equipo e ON e.id = p.equipo_id "
                + "WHERE e.competicion_id = ? ORDER BY p.id", String.class, competicionId);
    }

    private List<String> nombresEquipos(long competicionId) {
        return jdbc.queryForList("SELECT nombre FROM equipo WHERE competicion_id = ? ORDER BY id",
                String.class, competicionId);
    }

    private List<Map<String, Object>> resultados(long competicionId) {
        return jdbc.queryForList("SELECT r.participante_id, r.prueba_id, r.puntuacion_id, "
                + "r.registrado_por_usuario_id, r.fecha_registro FROM resultado r JOIN prueba pr "
                + "ON pr.id = r.prueba_id WHERE pr.competicion_id = ? ORDER BY r.id", competicionId);
    }

    private Instant fechaBorrado(long competicionId) {
        java.sql.Timestamp fecha = jdbc.queryForObject(
                "SELECT fecha_borrado_datos FROM competicion WHERE id = ?", java.sql.Timestamp.class, competicionId);
        return fecha == null ? null : fecha.toInstant();
    }

    /** Equipo, posición, empate y puntos de cada fila de la clasificación (sin los nombres de las personas). */
    private List<String> clasificacion(long id) throws Exception {
        JsonNode c = JSON.readTree(api.resultadosClasificacion(id).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString());
        List<String> filas = new ArrayList<>();
        for (JsonNode categoria : c.get("categorias")) {
            for (JsonNode f : categoria.get("equipos")) {
                filas.add(f.get("equipoId").asLong() + "|" + f.get("posicion").asInt() + "|"
                        + f.get("empate").asBoolean() + "|" + f.get("puntos").asInt());
            }
        }
        return filas;
    }

    /** Competición individual en EN_CURSO; un nombre que acaba en "*" es una inscripción "Pendente". */
    private long individual(String... nombres) throws Exception {
        long id = api.crearCompeticion("Bloque de iniciación");
        Competicion ind = competiciones.findById(id).orElseThrow();
        datos.ponerModalidad(ind, 1);
        api.abrirInscripcionCon(id, 4, 0, ClienteApi.PUNTOS_SAN_GRANITO_MAPA).andExpect(status().isOk());
        Categoria cat = categorias.findByCompeticionIdOrderByIdAsc(id).get(0);
        for (String n : nombres) {
            boolean pendiente = n.endsWith("*");
            String nombre = pendiente ? n.substring(0, n.length() - 1) : n;
            Equipo e = datos.crearEquipoDirecto(ind, cat, nombre, datos.codigoUnico());
            if (!pendiente) {
                datos.crearParticipanteDirecto(e, nombre, "1234");
            }
        }
        api.estado(id, "EN_CURSO").andExpect(status().isOk());
        return id;
    }

    private Participante personaDe(long competicionId, String nombre) {
        return participantes.findByEquipoCompeticionIdOrderByFechaAltaAscIdAsc(competicionId).stream()
                .filter(p -> p.getNombre().equals(nombre)).findFirst().orElseThrow();
    }

    private Prueba bloqueDe(long competicionId, int numero) {
        return pruebas.findByCompeticionIdAndTipoOrderByNumeroAsc(competicionId, TipoPrueba.BLOQUE).get(numero - 1);
    }

    // --- cuándo se borra (RF1, RF2, RF9) ---

    @Test
    void antesDelCierreNoSeBorraNada() throws Exception {
        finalizar(compId);
        List<Map<String, Object>> antes = filasParticipante(compId);

        ejecutar(ULTIMO_SEGUNDO);

        assertThat(filasParticipante(compId)).isEqualTo(antes);
        assertThat(fechaBorrado(compId)).isNull();
    }

    @Test
    void enElCierreSeVaciaLaFilaDeCadaParticipante() throws Exception {
        finalizar(compId);

        int borradas = ejecutar(CIERRE);

        assertThat(borradas).isGreaterThanOrEqualTo(1);
        List<Map<String, Object>> filas = filasParticipante(compId);
        assertThat(filas).hasSize(3);
        for (Map<String, Object> p : filas) {
            assertThat(p.get("talla_camiseta")).isNull();
            assertThat(p.get("hash_token_sesion")).isNull();
            assertThat(p.get("hash_pin")).isNull();
            assertThat(p.get("pin_temporal")).isEqualTo(false);
            assertThat(((Number) p.get("intentos_pin_fallidos")).intValue()).isZero();
            assertThat(((Number) p.get("bloqueos_pin_seguidos")).intValue()).isZero();
            assertThat(p.get("fecha_bloqueo_pin")).isNull();
        }
        assertThat(fechaBorrado(compId)).isEqualTo(CIERRE);
    }

    @Test
    void laFechaDeAltaSeConserva() throws Exception {
        finalizar(compId);
        List<Object> antes = filasParticipante(compId).stream().map(p -> p.get("fecha_alta")).toList();

        ejecutar(CIERRE);

        assertThat(filasParticipante(compId).stream().map(p -> p.get("fecha_alta")).toList()).isEqualTo(antes);
    }

    @Test
    void sinFechaFinSeBorraEnLaSiguienteEjecucion() throws Exception {
        finalizar(compId);
        datos.ponerFechaFin(comp, null);

        ejecutar(FIN);

        assertThat(fechaBorrado(compId)).isNotNull();
        assertThat(nombresParticipantes(compId)).containsExactly("Integrante 1", "Integrante 2", "Integrante 1");
    }

    @Test
    void enInscripcionAbiertaYEnCursoNuncaSeBorraAunqueLaFechaHayaPasado() throws Exception {
        // la competición de la preparación sigue en EN_CURSO
        datos.ponerFechaFin(comp, Instant.parse("2020-01-01T00:00:00Z"));
        Competicion abierta = datos.crearCompeticion(org, "Proba de primavera", DatosPrueba.fechaFutura(reloj));
        datos.ponerEstado(abierta, EstadoCompeticion.INSCRIPCION_ABIERTA);
        Categoria cat = datos.crearCategoria(abierta, "Xeral");
        Equipo e = datos.crearEquipoDirecto(abierta, cat, "Gatas", datos.codigoUnico());
        datos.crearParticipanteDirecto(e, "Carme", "1234");
        datos.ponerFechaFin(abierta, Instant.parse("2020-01-01T00:00:00Z"));

        ejecutar(Instant.parse("2030-01-01T00:00:00Z"));

        assertThat(nombresParticipantes(compId)).containsExactly("Marta", "Lucía", "Paula");
        assertThat(nombresParticipantes(abierta.getId())).containsExactly("Carme");
        assertThat(fechaBorrado(compId)).isNull();
        assertThat(fechaBorrado(abierta.getId())).isNull();
    }

    @Test
    void unaFinalizadaSinEquiposSeMarcaComoBorrada() {
        Competicion vacia = datos.crearCompeticion(org, "Proba Bonobo", DatosPrueba.fechaFutura(reloj));
        datos.ponerEstado(vacia, EstadoCompeticion.FINALIZADA);
        datos.ponerFechaFin(vacia, FIN);

        ejecutar(CIERRE);

        assertThat(fechaBorrado(vacia.getId())).isEqualTo(CIERRE);
    }

    @Test
    void dosEjecucionesSeguidasLaSegundaNoHaceNada() throws Exception {
        finalizar(compId);
        ejecutar(CIERRE);
        List<Map<String, Object>> despuesDeLaPrimera = filasParticipante(compId);

        int segunda = ejecutar(CIERRE.plus(Duration.ofHours(1)));

        assertThat(segunda).isZero();
        assertThat(fechaBorrado(compId)).isEqualTo(CIERRE);
        assertThat(filasParticipante(compId)).isEqualTo(despuesDeLaPrimera);
    }

    // --- nombres en parejas (RF3, RF4, D18, D30, D37) ---

    @Test
    void enParejasLosIntegrantesSeNumeranPorEntradaYElEquipoConservaSuNombreYSuCodigo() throws Exception {
        finalizar(compId);

        ejecutar(CIERRE);

        // Marta y Lucía entraron en el mismo instante (reloj fijo): manda el id; Paula, sola en su equipo
        assertThat(nombresParticipantes(compId)).containsExactly("Integrante 1", "Integrante 2", "Integrante 1");
        assertThat(nombresEquipos(compId)).containsExactly("Rocainómanas", "Os do Morrazo", "Marta e Lucía");
        assertThat(jdbc.queryForObject("SELECT codigo FROM equipo WHERE id = ?", String.class, equipoRoca))
                .isEqualTo(codigoRoca);
        assertThat(jdbc.queryForObject("SELECT nombre FROM participante WHERE id = ?", String.class, marta.getId()))
                .isEqualTo("Integrante 1");
    }

    @Test
    void enParejasLaFechaDeAltaMandaAntesQueElId() throws Exception {
        jdbc.update("UPDATE participante SET fecha_alta = ? WHERE id = ?",
                java.sql.Timestamp.from(Instant.parse("2027-06-01T10:00:00Z")), lucia.getId());
        finalizar(compId);

        ejecutar(CIERRE);

        assertThat(jdbc.queryForObject("SELECT nombre FROM participante WHERE id = ?", String.class, lucia.getId()))
                .isEqualTo("Integrante 1");
        assertThat(jdbc.queryForObject("SELECT nombre FROM participante WHERE id = ?", String.class, marta.getId()))
                .isEqualTo("Integrante 2");
    }

    @Test
    void enParejasLosNombresRealesIgualesALosNeutrosEnOrdenCruzadoNoDanError() throws Exception {
        Equipo cruzado = datos.crearEquipoDirecto(comp, mixta, "Cruzadas", datos.codigoUnico());
        Participante ana = datos.crearParticipanteDirecto(cruzado, "Integrante 2", "1234");
        Participante berta = datos.crearParticipanteDirecto(cruzado, "Integrante 1", "1234");
        jdbc.update("UPDATE participante SET fecha_alta = ? WHERE id = ?",
                java.sql.Timestamp.from(Instant.parse("2027-06-01T10:00:00Z")), ana.getId());
        jdbc.update("UPDATE participante SET fecha_alta = ? WHERE id = ?",
                java.sql.Timestamp.from(Instant.parse("2027-06-02T10:00:00Z")), berta.getId());
        finalizar(compId);

        ejecutar(CIERRE);

        assertThat(jdbc.queryForObject("SELECT nombre FROM participante WHERE id = ?", String.class, ana.getId()))
                .isEqualTo("Integrante 1");
        assertThat(jdbc.queryForObject("SELECT nombre FROM participante WHERE id = ?", String.class, berta.getId()))
                .isEqualTo("Integrante 2");
        assertThat(fechaBorrado(compId)).isEqualTo(CIERRE);
    }

    // --- lo que se conserva (RF5, RF10, D22) ---

    @Test
    void losResultadosSeConservanIgualYConAutorYFecha() throws Exception {
        finalizar(compId);
        List<Map<String, Object>> antes = resultados(compId);
        assertThat(antes).hasSize(4);

        ejecutar(CIERRE);

        assertThat(resultados(compId)).isEqualTo(antes);
    }

    @Test
    void laClasificacionDelOrganizadorEnParejasEsIdentica() throws Exception {
        finalizar(compId);
        List<String> antes = clasificacion(compId);
        JsonNode fichaAntes = JSON.readTree(api.resultadosFicha(compId, equipoRoca).andReturn().getResponse().getContentAsString());

        ejecutar(CIERRE);

        assertThat(clasificacion(compId)).isEqualTo(antes);
        JsonNode fichaDespues = JSON.readTree(api.resultadosFicha(compId, equipoRoca).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString());
        assertThat(fichaDespues.get("puntos").asInt()).isEqualTo(fichaAntes.get("puntos").asInt()).isEqualTo(38);
        assertThat(fichaDespues.get("posicion").asInt()).isEqualTo(fichaAntes.get("posicion").asInt());
        assertThat(fichaDespues.get("personas").get(0).get("nombre").asText()).isEqualTo("Integrante 1");
        assertThat(fichaDespues.get("personas").get(0).get("puntos").asInt())
                .isEqualTo(fichaAntes.get("personas").get(0).get("puntos").asInt()).isEqualTo(30);
    }

    @Test
    void elMonitorQueRegistroUnResultadoNoCambia() throws Exception {
        finalizar(compId);
        Map<String, Object> antes = jdbc.queryForMap("SELECT * FROM usuario WHERE id = ?", uxia.getId());

        ejecutar(CIERRE);

        assertThat(jdbc.queryForMap("SELECT * FROM usuario WHERE id = ?", uxia.getId())).isEqualTo(antes);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM resultado WHERE registrado_por_usuario_id = ?",
                Integer.class, uxia.getId())).isEqualTo(1);
    }

    // --- individual (RF3, RF4, RF5, D17, D28, D30, D37) ---

    @Test
    void enIndividualLasInscripcionesTomanSuNumeroPorIdTambienLaPendiente() throws Exception {
        long id = individual("Antón*", "Brais", "Lucía", "Carla");
        datos.crearResultado(personaDe(id, "Lucía"), bloqueDe(id, 1), "BLOQUE_INTENTO_1", null);   // 10
        datos.crearResultado(personaDe(id, "Lucía"), bloqueDe(id, 2), "BLOQUE_INTENTO_1", null);   // 10
        datos.crearResultado(personaDe(id, "Carla"), bloqueDe(id, 1), "BLOQUE_INTENTO_2", null);   // 8
        finalizar(id);
        String posicionesAntes = clasificacion(id).stream().filter(f -> !f.endsWith("|0")).sorted().toList().toString();

        ejecutar(CIERRE);

        assertThat(nombresEquipos(id)).containsExactly("Participante 1", "Participante 2", "Participante 3",
                "Participante 4");
        // el participante de cada inscripción lleva el mismo nombre; la "Pendente" no tiene participante
        assertThat(nombresParticipantes(id)).containsExactly("Participante 2", "Participante 3", "Participante 4");
        assertThat(clasificacion(id).stream().filter(f -> !f.endsWith("|0")).sorted().toList().toString())
                .isEqualTo(posicionesAntes);
        assertThat(clasificacion(id)).hasSize(4);
        assertThat(fechaBorrado(id)).isEqualTo(CIERRE);
    }

    @Test
    void enIndividualLosNombresRealesIgualesALosNeutrosEnOrdenCruzadoNoDanError() throws Exception {
        long id = individual("Participante 2", "Participante 1");
        finalizar(id);

        ejecutar(CIERRE);

        assertThat(nombresEquipos(id)).containsExactly("Participante 1", "Participante 2");
        assertThat(nombresParticipantes(id)).containsExactly("Participante 1", "Participante 2");
        assertThat(fechaBorrado(id)).isEqualTo(CIERRE);
    }

    @Test
    void enIndividualUnNombreRealIgualAlProvisionalAntiguoDeOtraFilaSeBorraBien() throws Exception {
        long id = individual("Ana", "Berta");
        List<Long> ids = jdbc.queryForList("SELECT id FROM equipo WHERE competicion_id = ? ORDER BY id",
                Long.class, id);
        // "~" + id de la OTRA inscripción: el nombre provisional antiguo de cada fila era el nombre real de la otra
        jdbc.update("UPDATE equipo SET nombre = ? WHERE id = ?", "~" + ids.get(1), ids.get(0));
        jdbc.update("UPDATE equipo SET nombre = ? WHERE id = ?", "~" + ids.get(0), ids.get(1));
        finalizar(id);

        ejecutar(CIERRE);

        assertThat(nombresEquipos(id)).containsExactly("Participante 1", "Participante 2");
        assertThat(fechaBorrado(id)).isEqualTo(CIERRE);
    }

    @Test
    void enParejasUnNombreRealIgualAlProvisionalAntiguoDeOtroIntegranteSeBorraBien() throws Exception {
        Equipo e = datos.crearEquipoDirecto(comp, mixta, "Tildes", datos.codigoUnico());
        Participante ana = datos.crearParticipanteDirecto(e, "Ana", "1234");
        Participante berta = datos.crearParticipanteDirecto(e, "Berta", "1234");
        jdbc.update("UPDATE participante SET nombre = ? WHERE id = ?", "~" + berta.getId(), ana.getId());
        jdbc.update("UPDATE participante SET nombre = ? WHERE id = ?", "~" + ana.getId(), berta.getId());
        finalizar(compId);

        ejecutar(CIERRE);

        assertThat(jdbc.queryForList("SELECT nombre FROM participante WHERE equipo_id = ? ORDER BY id",
                String.class, e.getId())).containsExactly("Integrante 1", "Integrante 2");
        assertThat(fechaBorrado(compId)).isEqualTo(CIERRE);
    }

    // --- después del borrado (RF15, RF16, RF17, RF20) ---

    @Test
    void trasElBorradoLaSesionElCodigoYLaDireccionPublicaYaNoValenYElOrganizadorSigue() throws Exception {
        reloj.fijar(FIN);
        api.estado(compId, "FINALIZADA", true).andExpect(status().isOk());   // clasificación oculta
        String codigoPublico = competiciones.findById(compId).orElseThrow().getCodigoPublico();
        ejecutar(CIERRE);

        cliente.yo(tokenMarta).andExpect(status().isUnauthorized())
                .andExpect(content().json(error("SESION_NO_VALIDA")));
        cliente.consultar(codigoRoca).andExpect(status().isConflict())
                .andExpect(content().json(error("ENTRADA_CERRADA")));
        new ClientePublico(mvc).clasificacion(codigoPublico).andExpect(status().isGone())
                .andExpect(content().json(error("CLASIFICACION_PUBLICA_CADUCADA")));
        api.publicar(compId).andExpect(status().isOk());
        api.resultadosClasificacion(compId).andExpect(status().isOk());
        api.eliminar(compId).andExpect(status().isNoContent());
    }
}
