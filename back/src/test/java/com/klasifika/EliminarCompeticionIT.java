package com.klasifika;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.klasifika.config.LimpiezaFlywayTest;
import com.klasifika.entity.Categoria;
import com.klasifika.entity.Competicion;
import com.klasifika.entity.Organizacion;
import com.klasifika.entity.Rol;
import com.klasifika.repository.CategoriaRepository;
import com.klasifika.repository.CompeticionRepository;
import com.klasifika.repository.ParticipanteRepository;
import com.klasifika.repository.PruebaRepository;
import com.klasifika.entity.Participante;
import com.klasifika.entity.Prueba;
import com.klasifika.entity.TipoPrueba;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpMethod;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

/**
 * RF1 a RF5: eliminar una competición con todo lo suyo (spec 003, T2). Se comprueba con SQL
 * directo que no queda ninguna fila en las seis tablas, y que las operaciones posteriores (por
 * id, por código de equipo y por sesión de participante) ya no encuentran nada.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({LimpiezaFlywayTest.class, DatosPrueba.class})
class EliminarCompeticionIT {

    private static final ObjectMapper JSON = new ObjectMapper();
    private static final String NO_ENCONTRADA = "{\"codigos\":[\"COMPETICION_NO_ENCONTRADA\"]}";

    @Autowired private MockMvc mvc;
    @Autowired private DatosPrueba datos;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private CompeticionRepository competiciones;
    @Autowired private CategoriaRepository categorias;
    @Autowired private ParticipanteRepository participantes;
    @Autowired private PruebaRepository pruebas;

    private Organizacion org;
    private ClienteApi api;
    private ClienteParticipante cliente;
    private String codigoCroquis;
    private String tokenLucia;

    @BeforeEach
    void preparar() {
        org = datos.crearOrganizacion("bonobo");
        api = new ClienteApi(mvc, datos.token(datos.crearUsuario(org, Rol.ORGANIZADOR, true, "clave")));
        cliente = new ClienteParticipante(mvc);
    }

    // --- preparación ---

    /** Competición en INSCRIPCION_ABIERTA con 6 bloques, 4 vías, puntos y la categoría "Mixta". */
    private long competicionAbierta(String nombre) throws Exception {
        long id = api.crearCompeticion(nombre);
        api.abrirInscripcionCon(id, 6, 4, ClienteApi.PUNTOS_SAN_GRANITO_MAPA).andExpect(status().isOk());
        return id;
    }

    /** "Croquis" (Lucía) y "Rocainómanas" (Marta y Noa): 2 equipos y 3 participantes. */
    private void conEquipos(long id) throws Exception {
        Competicion comp = competiciones.findById(id).orElseThrow();
        Categoria mixta = categorias.findByCompeticionIdOrderByIdAsc(id).get(0);
        codigoCroquis = datos.codigoUnico();
        datos.crearEquipoDirecto(comp, mixta, "Croquis", codigoCroquis);
        String codigoRoca = datos.codigoUnico();
        datos.crearEquipoDirecto(comp, mixta, "Rocainómanas", codigoRoca);
        tokenLucia = JSON.readTree(cliente.unirse(codigoCroquis, "Lucía", "M", "4827")
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString())
                .get("tokenSesion").asText();
        cliente.unirse(codigoRoca, "Marta", null, "8901").andExpect(status().isCreated());
        cliente.unirse(codigoRoca, "Noa", null, "3718").andExpect(status().isCreated());
    }

    /** Filas de cada tabla que cuelgan de la competición. */
    private Map<String, Integer> filas(long id) {
        Map<String, Integer> m = new LinkedHashMap<>();
        for (String tabla : new String[] {"categoria", "prueba", "puntuacion", "equipo"}) {
            m.put(tabla, jdbc.queryForObject("select count(*) from " + tabla + " where competicion_id = ?",
                    Integer.class, id));
        }
        m.put("participante", jdbc.queryForObject("select count(*) from participante where equipo_id in "
                + "(select id from equipo where competicion_id = ?)", Integer.class, id));
        m.put("competicion", jdbc.queryForObject("select count(*) from competicion where id = ?",
                Integer.class, id));
        return m;
    }

    private void assertNoQuedaNada(long id) {
        assertThat(filas(id)).containsOnly(
                Map.entry("categoria", 0), Map.entry("prueba", 0), Map.entry("puntuacion", 0),
                Map.entry("equipo", 0), Map.entry("participante", 0), Map.entry("competicion", 0));
    }

    // --- estados en los que se puede eliminar ---

    @Test
    void enBorradorSeEliminaConSusPruebasYPuntos() throws Exception {
        long id = api.crearCompeticion("Proba Bonobo");
        api.gardarBorrador(id, api.configActual(id, 6, 4, ClienteApi.PUNTOS_SAN_GRANITO_MAPA))
                .andExpect(status().isOk());
        api.categoria(id, "Mixta").andExpect(status().isCreated());
        assertThat(filas(id)).containsEntry("prueba", 10).containsEntry("puntuacion", 7);

        api.eliminar(id).andExpect(status().isNoContent());

        assertNoQuedaNada(id);
    }

    @Test
    void enInscripcionAbiertaSeEliminaConEquiposYParticipantes() throws Exception {
        long id = competicionAbierta("Proba Bonobo");
        conEquipos(id);
        assertThat(filas(id)).containsEntry("equipo", 2).containsEntry("participante", 3);

        api.eliminar(id).andExpect(status().isNoContent());

        assertNoQuedaNada(id);
    }

    @Test
    void finalizadaSeEliminaConTodo() throws Exception {
        long id = competicionAbierta("Proba Bonobo");
        conEquipos(id);
        api.estado(id, "EN_CURSO").andExpect(status().isOk());
        api.estado(id, "FINALIZADA").andExpect(status().isOk());

        api.eliminar(id).andExpect(status().isNoContent());

        assertNoQuedaNada(id);
    }

    /** RF34 (spec 005): los resultados se borran con la competición, sin filas huérfanas. */
    @Test
    void finalizadaConResultadosLosBorraTodosSinFilasHuerfanas() throws Exception {
        long id = competicionAbierta("Proba Bonobo");
        conEquipos(id);
        api.estado(id, "EN_CURSO").andExpect(status().isOk());
        List<Participante> personas = participantes.findByEquipoCompeticionIdOrderByFechaAltaAscIdAsc(id);
        List<Prueba> bloques = pruebas.findByCompeticionIdAndTipoOrderByNumeroAsc(id, TipoPrueba.BLOQUE);
        List<Prueba> vias = pruebas.findByCompeticionIdAndTipoOrderByNumeroAsc(id, TipoPrueba.VIA);
        for (Participante p : personas) {
            datos.crearResultado(p, bloques.get(0), "BLOQUE_INTENTO_1", null);
            datos.crearResultado(p, bloques.get(1), "BLOQUE_INTENTO_3", null);
            datos.crearResultado(p, vias.get(0), "VIA_ZONA_2", null);
        }
        api.estado(id, "FINALIZADA").andExpect(status().isOk());
        assertThat(jdbc.queryForObject("select count(*) from resultado where prueba_id in "
                + "(select id from prueba where competicion_id = ?)", Integer.class, id)).isEqualTo(9);

        api.eliminar(id).andExpect(status().isNoContent());

        assertNoQuedaNada(id);
        for (Participante p : personas) {
            assertThat(jdbc.queryForObject("select count(*) from resultado where participante_id = ?",
                    Integer.class, p.getId())).isZero();
        }
        assertThat(jdbc.queryForObject("select count(*) from resultado r where not exists "
                + "(select 1 from prueba p where p.id = r.prueba_id)", Integer.class)).isZero();
    }

    @Test
    void otraCompeticionDeLaMismaOrganizacionQuedaIntacta() throws Exception {
        long otra = competicionAbierta("Copa de invierno");
        conEquipos(otra);
        Map<String, Integer> antes = filas(otra);
        long id = competicionAbierta("Proba Bonobo");
        conEquipos(id);

        api.eliminar(id).andExpect(status().isNoContent());

        assertThat(filas(otra)).isEqualTo(antes);
        assertThat(antes.get("participante")).isEqualTo(3);
    }

    // --- EN_CURSO no se elimina ---

    @Test
    void enCursoDa409NoEliminableYNoSeBorraNada() throws Exception {
        long id = competicionAbierta("Proba Bonobo");
        conEquipos(id);
        api.estado(id, "EN_CURSO").andExpect(status().isOk());
        Map<String, Integer> antes = filas(id);

        api.eliminar(id).andExpect(status().isConflict())
                .andExpect(content().json("{\"codigos\":[\"COMPETICION_NO_ELIMINABLE\"]}"));

        assertThat(filas(id)).isEqualTo(antes);
        assertThat(antes.get("competicion")).isEqualTo(1);
    }

    // --- después de eliminar ---

    @Test
    void despuesDeEliminarTodoLoDeLaCompeticionDaNoEncontrada() throws Exception {
        long id = competicionAbierta("Proba Bonobo");
        api.eliminar(id).andExpect(status().isNoContent());

        api.detalle(id).andExpect(status().isNotFound()).andExpect(content().json(NO_ENCONTRADA));
        api.gardarEdicion(id, ClienteApi.config("Proba Bonobo", DatosPrueba.fechaFutura().toString(), 2, 6, 4,
                ClienteApi.PUNTOS_SAN_GRANITO_MAPA, 2L))
                .andExpect(status().isNotFound()).andExpect(content().json(NO_ENCONTRADA));
        api.estado(id, "EN_CURSO").andExpect(status().isNotFound()).andExpect(content().json(NO_ENCONTRADA));
        api.categoria(id, "Sénior").andExpect(status().isNotFound()).andExpect(content().json(NO_ENCONTRADA));
        api.crearEquipo(id, "{\"nombre\":\"Croquis\",\"categoriaId\":1}")
                .andExpect(status().isNotFound()).andExpect(content().json(NO_ENCONTRADA));
        api.eliminar(id).andExpect(status().isNotFound()).andExpect(content().json(NO_ENCONTRADA));
    }

    @Test
    void sePuedeCrearOtraProbaBonoboConElMismoNombre() throws Exception {
        long id = competicionAbierta("Proba Bonobo");
        api.eliminar(id).andExpect(status().isNoContent());

        api.enviar(HttpMethod.POST, "/api/competiciones",
                "{\"nombre\":\"Proba Bonobo\",\"fechaEvento\":\"" + DatosPrueba.fechaFutura() + "\"}")
                .andExpect(status().isCreated());
    }

    @Test
    void elCodigoDeCroquisYLaSesionDeLuciaDejanDeValer() throws Exception {
        long id = competicionAbierta("Proba Bonobo");
        conEquipos(id);
        cliente.yo(tokenLucia).andExpect(status().isOk());

        api.eliminar(id).andExpect(status().isNoContent());

        String codigoNoValido = "{\"codigos\":[\"CODIGO_NO_VALIDO\"]}";
        cliente.consultar(codigoCroquis).andExpect(status().isNotFound())
                .andExpect(content().json(codigoNoValido));
        cliente.unirse(codigoCroquis, "Noa", null, "3718").andExpect(status().isNotFound())
                .andExpect(content().json(codigoNoValido));
        cliente.yo(tokenLucia).andExpect(status().isUnauthorized())
                .andExpect(content().json("{\"codigos\":[\"SESION_NO_VALIDA\"]}"));
    }

    // --- quién puede ---

    @Test
    void otraOrganizacionRecibe404YNoSeBorraNada() throws Exception {
        long id = competicionAbierta("Proba Bonobo");
        conEquipos(id);
        Map<String, Integer> antes = filas(id);
        Organizacion ajena = datos.crearOrganizacion("ajena");
        ClienteApi apiAjena = new ClienteApi(mvc,
                datos.token(datos.crearUsuario(ajena, Rol.ORGANIZADOR, true, "clave")));

        apiAjena.eliminar(id).andExpect(status().isNotFound()).andExpect(content().json(NO_ENCONTRADA));

        assertThat(filas(id)).isEqualTo(antes);
    }

    @Test
    void otraOrganizacionConLaCompeticionEnCursoRecibe404NoElConflicto() throws Exception {
        long id = competicionAbierta("Proba Bonobo");
        api.estado(id, "EN_CURSO").andExpect(status().isOk());
        Organizacion ajena = datos.crearOrganizacion("ajena");
        ClienteApi apiAjena = new ClienteApi(mvc,
                datos.token(datos.crearUsuario(ajena, Rol.ORGANIZADOR, true, "clave")));

        apiAjena.eliminar(id).andExpect(status().isNotFound()).andExpect(content().json(NO_ENCONTRADA));
    }

    @Test
    void monitorYSesionDeParticipanteRecibenForbiddenYSinTokenUnauthorized() throws Exception {
        long id = competicionAbierta("Proba Bonobo");
        conEquipos(id);
        Map<String, Integer> antes = filas(id);
        ClienteApi monitor = new ClienteApi(mvc,
                datos.token(datos.crearUsuario(org, Rol.MONITOR, true, "clave")));

        monitor.eliminar(id).andExpect(status().isForbidden())
                .andExpect(content().json("{\"codigos\":[\"NO_AUTORIZADO\"]}"));
        new ClienteApi(mvc, tokenLucia).eliminar(id).andExpect(status().isForbidden())
                .andExpect(content().json("{\"codigos\":[\"NO_AUTORIZADO\"]}"));
        mvc.perform(delete("/api/competiciones/" + id)).andExpect(status().isUnauthorized())
                .andExpect(content().json("{\"codigos\":[\"NO_AUTENTICADO\"]}"));

        assertThat(filas(id)).isEqualTo(antes);
    }
}
