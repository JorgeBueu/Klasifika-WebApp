package com.klasifika;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.klasifika.config.LimpiezaFlywayTest;
import com.klasifika.entity.Organizacion;
import com.klasifika.entity.Rol;
import com.klasifika.entity.Usuario;
import com.klasifika.service.BorradoDatosService;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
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
import org.springframework.test.web.servlet.ResultActions;

/**
 * Spec 012, T3 (RF11, RF13, RF19; D31, D33, D35, D43, D44): los datos del borrado que ve el
 * organizador en el detalle ({@code borradoDatos}) y en la lista ({@code sinFinalizar}). San Granito
 * finalizado el 12/06/2027 a las 19:00Z (21:00 en Madrid): el cierre es el 27/06 a las 22:00Z, es
 * decir, las 00:00 del 28/06 en Madrid, y el último día del plazo es el 27/06.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({LimpiezaFlywayTest.class, DatosPrueba.class, RelojPrueba.Config.class})
class DetalleBorradoIT {

    private static final ObjectMapper JSON = new ObjectMapper();
    private static final Instant FIN = Instant.parse("2027-06-12T19:00:00Z");
    private static final Instant CIERRE = Instant.parse("2027-06-27T22:00:00Z");

    @Autowired private MockMvc mvc;
    @Autowired private DatosPrueba datos;
    @Autowired private RelojPrueba reloj;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private BorradoDatosService borrado;

    private Organizacion org;
    private ClienteApi api;
    private long compId;

    @BeforeEach
    void preparar() throws Exception {
        reloj.fijar(Instant.parse("2027-06-12T10:00:00Z"));
        org = datos.crearOrganizacion("bonobo");
        api = new ClienteApi(mvc, datos.token(datos.crearUsuario(org, Rol.ORGANIZADOR, true, "clave")));
        compId = api.crearCompeticion("San Granito 2027");
        api.abrirInscripcionCon(compId, 6, 4, ClienteApi.PUNTOS_SAN_GRANITO_MAPA).andExpect(status().isOk());
    }

    @AfterEach
    void devolverElReloj() {
        reloj.fijar(Instant.now().truncatedTo(ChronoUnit.SECONDS));
    }

    // --- utilidades ---

    private static JsonNode leer(ResultActions r) throws Exception {
        return JSON.readTree(r.andReturn().getResponse().getContentAsString());
    }

    private JsonNode borradoDatos() throws Exception {
        return leer(api.detalle(compId).andExpect(status().isOk())).get("borradoDatos");
    }

    private void finalizar() throws Exception {
        api.estado(compId, "EN_CURSO").andExpect(status().isOk());
        reloj.fijar(FIN);
        api.estado(compId, "FINALIZADA").andExpect(status().isOk());
    }

    private void ponerFechaEvento(String fecha) {
        jdbc.update("UPDATE competicion SET fecha_evento = ?::date WHERE id = ?", fecha, compId);
    }

    private JsonNode filaDeLaLista() throws Exception {
        JsonNode lista = leer(api.enviar(HttpMethod.GET, "/api/competiciones", null)
                .andExpect(status().isOk()));
        for (JsonNode fila : lista) {
            if (fila.get("id").asLong() == compId) {
                return fila;
            }
        }
        throw new AssertionError("La competición no está en la lista");
    }

    // --- el detalle ---

    @Test
    void enBorradorOCursoNoHayPlazoNiAviso() throws Exception {
        JsonNode b = borradoDatos();
        assertThat(b.get("ultimoDia").isNull()).isTrue();
        assertThat(b.get("diaBorrado").isNull()).isTrue();
        assertThat(b.get("atrasado").asBoolean()).isFalse();
        assertThat(b.get("sinFinalizar").asBoolean()).isFalse();
    }

    @Test
    void finalizadaTraeElUltimoDiaYSinBorrado() throws Exception {
        finalizar();
        JsonNode b = borradoDatos();
        assertThat(b.get("ultimoDia").asText()).isEqualTo("2027-06-27");
        assertThat(b.get("diaBorrado").isNull()).isTrue();
        assertThat(b.get("atrasado").asBoolean()).isFalse();
        assertThat(b.get("sinFinalizar").asBoolean()).isFalse();
    }

    @Test
    void tras_el_borrado_trae_el_dia_de_madrid_del_borrado() throws Exception {
        finalizar();
        reloj.fijar(CIERRE.plusSeconds(30 * 60));   // 00:30 del 28/06 en Madrid
        assertThat(borrado.ejecutarPendientes()).isGreaterThanOrEqualTo(1);   // puede haber otras de tests anteriores
        JsonNode b = borradoDatos();
        assertThat(b.get("ultimoDia").asText()).isEqualTo("2027-06-27");
        assertThat(b.get("diaBorrado").asText()).isEqualTo("2027-06-28");
        assertThat(b.get("atrasado").asBoolean()).isFalse();
    }

    @Test
    void atrasadoSoloPasadaUnaHoraDelCierreSinBorrado() throws Exception {
        finalizar();
        reloj.fijar(CIERRE.plusSeconds(3599));   // 00:59:59
        assertThat(borradoDatos().get("atrasado").asBoolean()).isFalse();
        reloj.fijar(CIERRE.plusSeconds(3601));   // 01:00:01
        assertThat(borradoDatos().get("atrasado").asBoolean()).isTrue();
    }

    @Test
    void sinFechaFinElUltimoDiaEsNuloYNuncaEstaAtrasado() throws Exception {
        finalizar();
        jdbc.update("UPDATE competicion SET fecha_fin = NULL WHERE id = ?", compId);
        reloj.fijar(CIERRE.plusSeconds(3 * 3600));
        JsonNode b = borradoDatos();
        assertThat(b.get("ultimoDia").isNull()).isTrue();
        assertThat(b.get("atrasado").asBoolean()).isFalse();
    }

    @Test
    void sinFinalizarEnInscripcionAbiertaDesdeElDia16() throws Exception {
        ponerFechaEvento("2027-06-12");
        reloj.fijar(Instant.parse("2027-06-27T21:59:59Z"));
        assertThat(borradoDatos().get("sinFinalizar").asBoolean()).isFalse();
        reloj.fijar(CIERRE);
        assertThat(borradoDatos().get("sinFinalizar").asBoolean()).isTrue();
    }

    @Test
    void sinFinalizarEnCursoDesdeElDia16() throws Exception {
        api.estado(compId, "EN_CURSO").andExpect(status().isOk());
        ponerFechaEvento("2027-06-12");
        reloj.fijar(Instant.parse("2027-06-27T21:59:59Z"));
        assertThat(borradoDatos().get("sinFinalizar").asBoolean()).isFalse();
        reloj.fijar(CIERRE);
        assertThat(borradoDatos().get("sinFinalizar").asBoolean()).isTrue();
    }

    @Test
    void finalizadaNuncaEstaSinFinalizar() throws Exception {
        finalizar();
        ponerFechaEvento("2027-06-12");
        reloj.fijar(CIERRE.minusSeconds(1));
        assertThat(borradoDatos().get("sinFinalizar").asBoolean()).isFalse();
    }

    @Test
    void unMonitorNoVeElDetalleComoHastaAhora() throws Exception {
        Usuario uxia = datos.crearMonitor(org, "uxia" + UUID.randomUUID().toString().substring(0, 8));
        new ClienteApi(mvc, datos.token(uxia)).detalle(compId)
                .andExpect(status().isForbidden())
                .andExpect(content().string("{\"codigos\":[\"NO_AUTORIZADO\"]}"));
    }

    // --- la lista ---

    @Test
    void laListaTraeSinFinalizarSoloEnCursoOInscripcionDesdeElDia16() throws Exception {
        ponerFechaEvento("2027-06-12");
        reloj.fijar(Instant.parse("2027-06-27T21:59:59Z"));
        assertThat(filaDeLaLista().get("sinFinalizar").asBoolean()).isFalse();
        reloj.fijar(CIERRE);
        assertThat(filaDeLaLista().get("sinFinalizar").asBoolean()).isTrue();   // INSCRIPCION_ABIERTA
        api.estado(compId, "EN_CURSO").andExpect(status().isOk());
        assertThat(filaDeLaLista().get("sinFinalizar").asBoolean()).isTrue();   // EN_CURSO
        api.estado(compId, "FINALIZADA").andExpect(status().isOk());
        assertThat(filaDeLaLista().get("sinFinalizar").asBoolean()).isFalse();  // FINALIZADA
    }
}
