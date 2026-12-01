package com.klasifika;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.klasifika.config.LimpiezaFlywayTest;
import com.klasifika.entity.Competicion;
import com.klasifika.entity.Organizacion;
import com.klasifika.entity.Rol;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/**
 * RF7 y RF8: la fecha del evento no puede ser anterior a hoy, contando el día en Europe/Madrid
 * según el reloj del servidor. El reloj se fija a "hoy = 12/11/2026" para no depender de la fecha
 * en que se ejecuta el test.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({LimpiezaFlywayTest.class, DatosPrueba.class, RelojPrueba.Config.class})
class FechaEventoIT {

    private static final String PASADA = "{\"codigos\":[\"FECHA_EVENTO_PASADA\"]}";
    /** 12/11/2026 a mediodía en Madrid (invierno, UTC+1). */
    private static final Instant MEDIODIA_12_11 = Instant.parse("2026-11-12T11:00:00Z");

    @Autowired private MockMvc mvc;
    @Autowired private DatosPrueba datos;
    @Autowired private RelojPrueba reloj;
    @Autowired private JdbcTemplate jdbc;

    private Organizacion org;
    private ClienteApi api;
    private String token;

    @BeforeEach
    void preparar() {
        reloj.fijar(MEDIODIA_12_11);
        org = datos.crearOrganizacion("bonobo");
        token = datos.token(datos.crearUsuario(org, Rol.ORGANIZADOR, true, "clave"));
        api = new ClienteApi(mvc, token);
    }

    @AfterEach
    void devolverElRelojAlReal() {
        // el contexto se comparte con otros IT: no se les deja el reloj en 2026 (y se trunca a segundos
        // como el reloj original, porque PostgreSQL guarda microsegundos y los tests comparan instantes)
        reloj.fijar(Instant.now().truncatedTo(ChronoUnit.SECONDS));
    }

    private ResultActions crear(String nombre, String fecha) throws Exception {
        return mvc.perform(post("/api/competiciones")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"nombre\":\"" + nombre + "\",\"fechaEvento\":\"" + fecha + "\"}"));
    }

    private String cuerpo(Competicion c, String fecha, String nombre) throws Exception {
        return ClienteApi.config(nombre == null ? c.getNombre() : nombre, fecha, 2, 6, 4,
                ClienteApi.PUNTOS_SAN_GRANITO_MAPA, api.version(c.getId()));
    }

    // --- Crear (RF7) ---

    @Test
    void crearConHoyOUnaFechaFuturaSeAceptaYConAyerSeRechaza() throws Exception {
        crear("Hoy", "2026-11-12").andExpect(status().isCreated());
        crear("Ayer", "2026-11-11").andExpect(status().isBadRequest())
                .andExpect(content().json(PASADA));
        crear("San Granito 2027", "2027-06-13").andExpect(status().isCreated());
    }

    @Test
    void cuentaElDiaDeMadridAunqueEnUtcSigaSiendoElDiaAnterior() throws Exception {
        // 23:30 UTC del 12/11 son las 00:30 del 13/11 en Madrid
        reloj.fijar(Instant.parse("2026-11-12T23:30:00Z"));
        crear("Manana", "2026-11-13").andExpect(status().isCreated());
        crear("Hoy de UTC", "2026-11-12").andExpect(status().isBadRequest())
                .andExpect(content().json(PASADA));
    }

    @Test
    void crearConFechaPasadaYNombreVacioDevuelveLosDosCodigos() throws Exception {
        crear("", "2026-11-11").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigos[0]").value("NOMBRE_COMPETICION_VACIO"))
                .andExpect(jsonPath("$.codigos[1]").value("FECHA_EVENTO_PASADA"));
    }

    // --- Guardar (RF8) ---

    @Test
    void guardarCambiandoLaFechaAUnaPasadaSeRechaza() throws Exception {
        Competicion c = datos.crearCompeticion(org, "Copa", LocalDate.of(2027, 6, 13));
        api.gardarBorrador(c.getId(), cuerpo(c, "2026-11-11", null))
                .andExpect(status().isBadRequest()).andExpect(content().json(PASADA))
                .andExpect(jsonPath("$.campos.fechaEvento").value("FECHA_EVENTO_PASADA"));
        assertThat(jdbc.queryForObject("select fecha_evento::text from competicion where id = ?",
                String.class, c.getId())).isEqualTo("2027-06-13");
    }

    @Test
    void conLaFechaGuardadaYaPasadaSePuedeGuardarElRestoSinTocarla() throws Exception {
        Competicion c = datos.crearCompeticion(org, "Copa", LocalDate.of(2027, 6, 13));
        datos.ponerFechaEvento(c, LocalDate.of(2026, 11, 5));

        // cambia el nombre y los puntos, pero envía la misma fecha pasada
        api.gardarBorrador(c.getId(), cuerpo(c, "2026-11-05", c.getNombre() + " bis"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fechaEvento").value("2026-11-05"))
                .andExpect(jsonPath("$.nombre").value(c.getNombre() + " bis"));
    }

    @Test
    void conLaFechaGuardadaYaPasadaCambiarlaPorOtraPasadaSeRechazaPeroHoySeAcepta() throws Exception {
        Competicion c = datos.crearCompeticion(org, "Copa", LocalDate.of(2027, 6, 13));
        datos.ponerFechaEvento(c, LocalDate.of(2026, 11, 5));

        api.gardarBorrador(c.getId(), cuerpo(c, "2026-11-06", null))
                .andExpect(status().isBadRequest()).andExpect(content().json(PASADA));
        api.gardarBorrador(c.getId(), cuerpo(c, "2026-11-12", null))
                .andExpect(status().isOk()).andExpect(jsonPath("$.fechaEvento").value("2026-11-12"));
    }

    @Test
    void abrirInscripcionSinTocarUnaFechaPasadaSeAcepta() throws Exception {
        Competicion c = datos.crearCompeticion(org, "Copa", LocalDate.of(2027, 6, 13));
        datos.crearCategoria(c, "Mixta");
        datos.ponerFechaEvento(c, LocalDate.of(2026, 11, 5));

        api.abrirInscripcion(c.getId(), cuerpo(c, "2026-11-05", null))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("INSCRIPCION_ABIERTA"));
    }
}
