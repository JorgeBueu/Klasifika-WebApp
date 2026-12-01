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
import java.util.List;
import java.util.UUID;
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
 * RF4, RF34 y RF35: eliminar un participante o un equipo en EN_CURSO borra sus resultados con él, y el
 * recuento que ve el organizador antes de confirmar es el de ese momento. Rocainómanas: Marta con 10
 * resultados (los 6 bloques y las 4 vías) y Lucía con 7 (6 bloques y la vía 1), 17 en total. Desplome
 * (Hugo, con 1) no se toca. Uxía figura como autora de varios.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({LimpiezaFlywayTest.class, DatosPrueba.class})
class EliminarConResultadosIT {

    private static final ObjectMapper JSON = new ObjectMapper();

    @Autowired private MockMvc mvc;
    @Autowired private DatosPrueba datos;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private CompeticionRepository competiciones;
    @Autowired private CategoriaRepository categorias;
    @Autowired private PruebaRepository pruebas;
    @Autowired private ParticipanteRepository participantes;

    private Organizacion org;
    private ClienteApi api;
    private Usuario uxia;
    private long compId;
    private long equipoRoca;
    private long equipoDesplome;
    private Participante marta;
    private Participante lucia;
    private Participante hugo;

    @BeforeEach
    void preparar() throws Exception {
        org = datos.crearOrganizacion("bonobo");
        api = new ClienteApi(mvc, datos.token(datos.crearUsuario(org, Rol.ORGANIZADOR, true, "clave")));
        ClienteParticipante cliente = new ClienteParticipante(mvc);
        compId = api.crearCompeticion("San Granito 2027");
        api.abrirInscripcionCon(compId, 6, 4, ClienteApi.PUNTOS_SAN_GRANITO_MAPA).andExpect(status().isOk());
        Competicion comp = competiciones.findById(compId).orElseThrow();
        Categoria mixta = categorias.findByCompeticionIdOrderByIdAsc(compId).get(0);
        String codigoRoca = datos.codigoUnico();
        String codigoDesplome = datos.codigoUnico();
        equipoRoca = datos.crearEquipoDirecto(comp, mixta, "Rocainómanas", codigoRoca).getId();
        equipoDesplome = datos.crearEquipoDirecto(comp, mixta, "Desplome", codigoDesplome).getId();
        marta = entrar(cliente, codigoRoca, "Marta", "8901");
        lucia = entrar(cliente, codigoRoca, "Lucía", "4827");
        hugo = entrar(cliente, codigoDesplome, "Hugo", "3718");
        uxia = datos.crearMonitor(org, "uxia" + UUID.randomUUID().toString().substring(0, 8));
        api.estado(compId, "EN_CURSO").andExpect(status().isOk());

        List<Prueba> bloques = pruebas.findByCompeticionIdAndTipoOrderByNumeroAsc(compId, TipoPrueba.BLOQUE);
        List<Prueba> vias = pruebas.findByCompeticionIdAndTipoOrderByNumeroAsc(compId, TipoPrueba.VIA);
        for (Prueba b : bloques) {
            datos.crearResultado(marta, b, "BLOQUE_INTENTO_1", null);
            datos.crearResultado(lucia, b, "BLOQUE_INTENTO_2", null);
        }
        for (Prueba v : vias) {
            datos.crearResultado(marta, v, "VIA_ZONA_2", uxia);
        }
        datos.crearResultado(lucia, vias.get(0), "VIA_ZONA_1", uxia);
        datos.crearResultado(hugo, bloques.get(0), "BLOQUE_INTENTO_1", null);
    }

    private Participante entrar(ClienteParticipante cliente, String codigo, String nombre, String pin)
            throws Exception {
        JsonNode r = JSON.readTree(cliente.unirse(codigo, nombre, null, pin).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString());
        return participantes.findById(r.get("participante").get("participanteId").asLong()).orElseThrow();
    }

    private static String error(String codigo) {
        return "{\"codigos\":[\"" + codigo + "\"]}";
    }

    private int resultadosDe(Participante p) {
        return jdbc.queryForObject("select count(*) from resultado where participante_id = ?", Integer.class,
                p.getId());
    }

    private int resultadosDeLaCompeticion() {
        return jdbc.queryForObject("select count(*) from resultado where prueba_id in "
                + "(select id from prueba where competicion_id = ?)", Integer.class, compId);
    }

    private int resultadosHuerfanos() {
        return jdbc.queryForObject("select count(*) from resultado r where not exists "
                + "(select 1 from participante p where p.id = r.participante_id)", Integer.class);
    }

    // --- recuentos (RF35, D6) ---

    @Test
    void elRecuentoEsElDeMartaYElDelEquipo() throws Exception {
        api.recuentoParticipante(compId, equipoRoca, marta.getId()).andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(10));
        api.recuentoParticipante(compId, equipoRoca, lucia.getId()).andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(7));
        api.recuentoEquipo(compId, equipoRoca).andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(17));
        api.recuentoEquipo(compId, equipoDesplome).andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(1));
    }

    @Test
    void elRecuentoSeCalculaEnElMomentoYSinResultadosEsCero() throws Exception {
        api.resultadosBorrar(compId, pruebas.findByCompeticionIdAndTipoOrderByNumeroAsc(compId, TipoPrueba.BLOQUE)
                .get(0).getId(), marta.getId()).andExpect(status().isNoContent());

        api.recuentoParticipante(compId, equipoRoca, marta.getId()).andExpect(jsonPath("$.total").value(9));
        api.recuentoEquipo(compId, equipoRoca).andExpect(jsonPath("$.total").value(16));

        jdbc.update("delete from resultado where participante_id in (?, ?)", marta.getId(), lucia.getId());
        api.recuentoEquipo(compId, equipoRoca).andExpect(jsonPath("$.total").value(0));
    }

    @Test
    void elRecuentoRespetaLasComprobacionesDeLaInscripcion() throws Exception {
        api.recuentoEquipo(compId, 999999999L).andExpect(status().isNotFound())
                .andExpect(content().json(error("EQUIPO_NO_ENCONTRADO")));
        api.recuentoParticipante(compId, equipoRoca, 999999999L).andExpect(status().isNotFound())
                .andExpect(content().json(error("PARTICIPANTE_NO_ENCONTRADO")));
        // Hugo es de otro equipo
        api.recuentoParticipante(compId, equipoRoca, hugo.getId()).andExpect(status().isNotFound())
                .andExpect(content().json(error("PARTICIPANTE_NO_ENCONTRADO")));
        api.recuentoEquipo(compId + 9999, equipoRoca).andExpect(status().isNotFound())
                .andExpect(content().json(error("COMPETICION_NO_ENCONTRADA")));

        Organizacion otraOrg = datos.crearOrganizacion("otra");
        ClienteApi otro = new ClienteApi(mvc, datos.token(datos.crearUsuario(otraOrg, Rol.ORGANIZADOR, true, "clave")));
        otro.recuentoEquipo(compId, equipoRoca).andExpect(status().isNotFound())
                .andExpect(content().json(error("COMPETICION_NO_ENCONTRADA")));
        // un monitor no puede
        new ClienteApi(mvc, datos.token(uxia)).recuentoEquipo(compId, equipoRoca)
                .andExpect(status().isForbidden()).andExpect(content().json(error("NO_AUTORIZADO")));
    }

    // --- eliminar (RF35) ---

    @Test
    void eliminarAMartaEnCursoBorraSusResultadosYNoLosDeLucia() throws Exception {
        assertThat(resultadosDeLaCompeticion()).isEqualTo(18);

        api.eliminarParticipante(compId, equipoRoca, marta.getId()).andExpect(status().isNoContent());

        assertThat(resultadosDe(marta)).isZero();
        assertThat(resultadosDe(lucia)).isEqualTo(7);
        assertThat(resultadosDe(hugo)).isEqualTo(1);
        assertThat(resultadosDeLaCompeticion()).isEqualTo(8);
        assertThat(resultadosHuerfanos()).isZero();
        api.recuentoEquipo(compId, equipoRoca).andExpect(jsonPath("$.total").value(7));
    }

    @Test
    void eliminarElEquipoEnCursoBorraLosResultadosDeTodosSusIntegrantes() throws Exception {
        api.eliminarEquipo(compId, equipoRoca).andExpect(status().isNoContent());

        assertThat(resultadosDe(marta)).isZero();
        assertThat(resultadosDe(lucia)).isZero();
        assertThat(resultadosDe(hugo)).as("el otro equipo queda intacto").isEqualTo(1);
        assertThat(resultadosDeLaCompeticion()).isEqualTo(1);
        assertThat(resultadosHuerfanos()).isZero();
    }

    @Test
    void despuesDeBorrarSusResultadosSePuedeEliminarAlMonitorQueEraAutor() throws Exception {
        // Uxía figura como autora de resultados de Marta y de Lucía
        api.eliminarMonitor(uxia.getId()).andExpect(status().isConflict())
                .andExpect(content().json(error("MONITOR_CON_RESULTADOS")));

        api.eliminarParticipante(compId, equipoRoca, marta.getId()).andExpect(status().isNoContent());
        api.eliminarMonitor(uxia.getId()).andExpect(status().isConflict())
                .andExpect(content().json(error("MONITOR_CON_RESULTADOS")));

        api.eliminarEquipo(compId, equipoRoca).andExpect(status().isNoContent());
        api.eliminarMonitor(uxia.getId()).andExpect(status().isNoContent());
        assertThat(jdbc.queryForObject("select count(*) from usuario where id = ?", Integer.class, uxia.getId()))
                .isZero();
    }
}
