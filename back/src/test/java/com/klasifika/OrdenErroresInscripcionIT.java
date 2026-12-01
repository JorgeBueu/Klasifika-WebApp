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
import com.klasifika.entity.Equipo;
import com.klasifika.entity.EstadoCompeticion;
import com.klasifika.entity.Organizacion;
import com.klasifika.entity.Participante;
import com.klasifika.entity.Rol;
import com.klasifika.repository.ParticipanteRepository;
import java.time.Duration;
import java.time.LocalDate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/**
 * RF34: cuando fallan varias condiciones a la vez sale solo la primera del orden. Una petición
 * por cada par de condiciones consecutivas, en las operaciones del organizador, en "Xa estou no
 * equipo" y en la elección del PIN nuevo.
 *
 * <p>Orden del organizador: competición -> equipo -> participante -> INSCRIPCION_CERRADA ->
 * nombre -> talla -> duplicado. Orden de la entrada: límite de códigos -> código -> ENTRADA_CERRADA
 * -> participante -> bloqueo definitivo -> bloqueo temporal -> PIN incorrecto -> (solo en el paso
 * 2) CAMBIO_PIN_NO_PERMITIDO -> PIN_INVALIDO -> PIN_DEMASIADO_FACIL -> PIN_IGUAL_AL_TEMPORAL.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({LimpiezaFlywayTest.class, DatosPrueba.class, RelojPrueba.Config.class})
class OrdenErroresInscripcionIT {

    private static final ObjectMapper JSON = new ObjectMapper();
    private static final String PIN_MARTA = "8901";
    private static final String PIN_MALO = "0852";
    private static final long NO_EXISTE = 999_999_999L;

    @Autowired private MockMvc mvc;
    @Autowired private DatosPrueba datos;
    @Autowired private RelojPrueba reloj;
    @Autowired private ParticipanteRepository participantes;

    private Organizacion org;
    private ClienteApi api;
    private ClienteApi ajeno;
    private Competicion comp;
    private Equipo equipo;
    private String codigo;
    private long idMarta;

    @BeforeEach
    void preparar() throws Exception {
        org = datos.crearOrganizacion("bonobo");
        api = new ClienteApi(mvc, datos.token(datos.crearUsuario(org, Rol.ORGANIZADOR, true, "clave")));
        ajeno = new ClienteApi(mvc, datos.token(datos.crearUsuario(
                datos.crearOrganizacion("otra"), Rol.ORGANIZADOR, true, "clave")));
        comp = datos.crearCompeticion(org, "San Granito 2027", LocalDate.of(2027, 6, 19));
        Categoria mixta = datos.crearCategoria(comp, "Mixta");
        datos.ponerEstado(comp, EstadoCompeticion.INSCRIPCION_ABIERTA);
        codigo = datos.codigoUnico();
        equipo = datos.crearEquipoDirecto(comp, mixta, "Rocainómanas", codigo);
        ClienteParticipante alta = new ClienteParticipante(mvc);
        alta.unirse(codigo, "Lucía", "M", "4827").andExpect(status().isCreated());
        JsonNode marta = JSON.readTree(alta.unirse(codigo, "Marta", null, PIN_MARTA)
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString());
        idMarta = marta.get("participante").get("participanteId").asLong();
    }

    private static String error(String codigo) {
        return "{\"codigos\":[\"" + codigo + "\"]}";
    }

    private static String cuerpo(String nombre, String talla) {
        return JSON.createObjectNode().put("nombre", nombre).put("tallaCamiseta", talla).toString();
    }

    private Participante marta() {
        return participantes.findById(idMarta).orElseThrow();
    }

    // --- organizador: editar participante ---

    @Test
    void organizadorCompeticionAntesQueEquipo() throws Exception {
        ajeno.editarParticipante(comp.getId(), NO_EXISTE, NO_EXISTE, cuerpo("", "XXXL"))
                .andExpect(status().isNotFound()).andExpect(content().json(error("COMPETICION_NO_ENCONTRADA")));
        ajeno.eliminarParticipante(comp.getId(), NO_EXISTE, NO_EXISTE)
                .andExpect(status().isNotFound()).andExpect(content().json(error("COMPETICION_NO_ENCONTRADA")));
        ajeno.restablecerPin(comp.getId(), NO_EXISTE, NO_EXISTE)
                .andExpect(status().isNotFound()).andExpect(content().json(error("COMPETICION_NO_ENCONTRADA")));
    }

    @Test
    void organizadorEquipoAntesQueParticipante() throws Exception {
        api.editarParticipante(comp.getId(), NO_EXISTE, NO_EXISTE, cuerpo("", "XXXL"))
                .andExpect(status().isNotFound()).andExpect(content().json(error("EQUIPO_NO_ENCONTRADO")));
        api.eliminarParticipante(comp.getId(), NO_EXISTE, NO_EXISTE)
                .andExpect(status().isNotFound()).andExpect(content().json(error("EQUIPO_NO_ENCONTRADO")));
        api.restablecerPin(comp.getId(), NO_EXISTE, NO_EXISTE)
                .andExpect(status().isNotFound()).andExpect(content().json(error("EQUIPO_NO_ENCONTRADO")));
    }

    @Test
    void organizadorParticipanteAntesQueInscripcionCerrada() throws Exception {
        datos.ponerEstado(comp, EstadoCompeticion.FINALIZADA);

        api.editarParticipante(comp.getId(), equipo.getId(), NO_EXISTE, cuerpo("", "XXXL"))
                .andExpect(status().isNotFound())
                .andExpect(content().json(error("PARTICIPANTE_NO_ENCONTRADO")));
        api.eliminarParticipante(comp.getId(), equipo.getId(), NO_EXISTE)
                .andExpect(status().isNotFound())
                .andExpect(content().json(error("PARTICIPANTE_NO_ENCONTRADO")));
        api.restablecerPin(comp.getId(), equipo.getId(), NO_EXISTE)
                .andExpect(status().isNotFound())
                .andExpect(content().json(error("PARTICIPANTE_NO_ENCONTRADO")));
    }

    @Test
    void organizadorInscripcionCerradaAntesQueLaValidacion() throws Exception {
        datos.ponerEstado(comp, EstadoCompeticion.FINALIZADA);

        api.editarParticipante(comp.getId(), equipo.getId(), idMarta, cuerpo("", "XXXL"))
                .andExpect(status().isConflict()).andExpect(content().json(error("INSCRIPCION_CERRADA")));
    }

    @Test
    void organizadorNombreAntesQueTalla() throws Exception {
        api.editarParticipante(comp.getId(), equipo.getId(), idMarta, cuerpo("", "XXXL"))
                .andExpect(status().isBadRequest()).andExpect(content().json(error("NOMBRE_PARTICIPANTE_VACIO")));
        api.editarParticipante(comp.getId(), equipo.getId(), idMarta, cuerpo("L".repeat(51), "XXXL"))
                .andExpect(status().isBadRequest())
                .andExpect(content().json(error("NOMBRE_PARTICIPANTE_DEMASIADO_LARGO")));
    }

    @Test
    void organizadorTallaAntesQueDuplicado() throws Exception {
        api.editarParticipante(comp.getId(), equipo.getId(), idMarta, cuerpo("Lucía", "XXXL"))
                .andExpect(status().isBadRequest()).andExpect(content().json(error("TALLA_INVALIDA")));
    }

    // --- Xa estou no equipo ---

    /** Treinta códigos fallidos desde el mismo origen: el siguiente (31.º) ya es 429. */
    private ClienteParticipante origenBloqueado() throws Exception {
        ClienteParticipante c = new ClienteParticipante(mvc);
        for (int i = 0; i < 30; i++) {
            c.consultar(datos.codigoUnico()).andExpect(status().isNotFound());
        }
        return c;
    }

    @Test
    void xaEstouLimiteDeCodigosAntesQueCodigo() throws Exception {
        origenBloqueado().xaEstou(datos.codigoUnico(), NO_EXISTE, PIN_MALO)
                .andExpect(status().isTooManyRequests())
                .andExpect(content().contentType("application/json"))
                .andExpect(jsonPath("$.codigos[0]").value("DEMASIADOS_INTENTOS_CODIGO"));
    }

    @Test
    void xaEstouCodigoAntesQueEntradaCerrada() throws Exception {
        datos.ponerEstado(comp, EstadoCompeticion.FINALIZADA);

        new ClienteParticipante(mvc).xaEstou(datos.codigoUnico(), NO_EXISTE, PIN_MALO)
                .andExpect(status().isNotFound()).andExpect(content().json(error("CODIGO_NO_VALIDO")));
    }

    @Test
    void xaEstouEntradaCerradaAntesQueParticipante() throws Exception {
        datos.ponerEstado(comp, EstadoCompeticion.FINALIZADA);

        new ClienteParticipante(mvc).xaEstou(codigo, NO_EXISTE, PIN_MALO)
                .andExpect(status().isConflict()).andExpect(content().json(error("ENTRADA_CERRADA")));
    }

    @Test
    void xaEstouParticipanteAntesQueElPin() throws Exception {
        new ClienteParticipante(mvc).xaEstou(codigo, NO_EXISTE, PIN_MALO)
                .andExpect(status().isNotFound()).andExpect(content().json(error("PARTICIPANTE_NO_ENCONTRADO")));
    }

    @Test
    void xaEstouBloqueoDefinitivoAntesQueBloqueoTemporalYQueElPin() throws Exception {
        bloquearTresVecesSinEsperarAlUltimo();

        // el tercer bloqueo acaba de empezar: es a la vez "definitivo" y "dentro de los 15 minutos"
        new ClienteParticipante(mvc).xaEstou(codigo, idMarta, PIN_MARTA).andExpect(status().isLocked())
                .andExpect(jsonPath("$.codigos[0]").value("PIN_BLOQUEADO_DEFINITIVO"))
                .andExpect(jsonPath("$.reintentarDesde").doesNotExist());
    }

    @Test
    void xaEstouBloqueoTemporalAntesQueElPinIncorrecto() throws Exception {
        cincoFallos();
        short bloqueos = marta().getBloqueosPinSeguidos();

        ResultActions r = new ClienteParticipante(mvc).xaEstou(codigo, idMarta, PIN_MALO);

        r.andExpect(status().isLocked()).andExpect(jsonPath("$.codigos[0]").value("PIN_BLOQUEADO"));
        assertThat(marta().getBloqueosPinSeguidos()).isEqualTo(bloqueos);
        assertThat(marta().getIntentosPinFallidos()).isZero();
    }

    // --- elegir el PIN nuevo ---

    @Test
    void pinNovoLimiteAntesQueCodigo() throws Exception {
        origenBloqueado().pinNovo(datos.codigoUnico(), NO_EXISTE, PIN_MALO, "1234")
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.codigos[0]").value("DEMASIADOS_INTENTOS_CODIGO"));
    }

    @Test
    void pinNovoCodigoAntesQueEntradaCerrada() throws Exception {
        datos.ponerEstado(comp, EstadoCompeticion.FINALIZADA);

        new ClienteParticipante(mvc).pinNovo(datos.codigoUnico(), NO_EXISTE, PIN_MALO, "1234")
                .andExpect(status().isNotFound()).andExpect(content().json(error("CODIGO_NO_VALIDO")));
    }

    @Test
    void pinNovoEntradaCerradaAntesQueParticipante() throws Exception {
        datos.ponerEstado(comp, EstadoCompeticion.FINALIZADA);

        new ClienteParticipante(mvc).pinNovo(codigo, NO_EXISTE, PIN_MALO, "1234")
                .andExpect(status().isConflict()).andExpect(content().json(error("ENTRADA_CERRADA")));
    }

    @Test
    void pinNovoParticipanteAntesQueElBloqueoYElPin() throws Exception {
        new ClienteParticipante(mvc).pinNovo(codigo, NO_EXISTE, PIN_MALO, "1234")
                .andExpect(status().isNotFound()).andExpect(content().json(error("PARTICIPANTE_NO_ENCONTRADO")));
    }

    @Test
    void pinNovoBloqueoDefinitivoAntesQueBloqueoTemporal() throws Exception {
        bloquearTresVecesSinEsperarAlUltimo();

        new ClienteParticipante(mvc).pinNovo(codigo, idMarta, PIN_MARTA, "3718")
                .andExpect(status().isLocked())
                .andExpect(jsonPath("$.codigos[0]").value("PIN_BLOQUEADO_DEFINITIVO"));
    }

    @Test
    void pinNovoBloqueoTemporalAntesQueElPinIncorrecto() throws Exception {
        cincoFallos();

        new ClienteParticipante(mvc).pinNovo(codigo, idMarta, PIN_MALO, "1234")
                .andExpect(status().isLocked()).andExpect(jsonPath("$.codigos[0]").value("PIN_BLOQUEADO"));
    }

    @Test
    void pinNovoPinIncorrectoAntesQueCambioNoPermitido() throws Exception {
        // sin PIN temporal pendiente y con un PIN nuevo trivial: manda el PIN incorrecto
        new ClienteParticipante(mvc).pinNovo(codigo, idMarta, PIN_MALO, "1234")
                .andExpect(status().isUnauthorized()).andExpect(content().json(error("PIN_INCORRECTO")));
    }

    @Test
    void pinNovoCambioNoPermitidoAntesQueLaValidacionDelPinNuevo() throws Exception {
        new ClienteParticipante(mvc).pinNovo(codigo, idMarta, PIN_MARTA, "12a4")
                .andExpect(status().isConflict()).andExpect(content().json(error("CAMBIO_PIN_NO_PERMITIDO")));
        new ClienteParticipante(mvc).pinNovo(codigo, idMarta, PIN_MARTA, "1234")
                .andExpect(status().isConflict()).andExpect(content().json(error("CAMBIO_PIN_NO_PERMITIDO")));
    }

    @Test
    void pinNovoInvalidoAntesQueFacilYFacilAntesQueIgualAlTemporal() throws Exception {
        String temporal = JSON.readTree(api.restablecerPin(comp.getId(), equipo.getId(), idMarta)
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString())
                .get("pinTemporal").asText();
        ClienteParticipante c = new ClienteParticipante(mvc);

        c.pinNovo(codigo, idMarta, temporal, "12a4").andExpect(status().isBadRequest())
                .andExpect(content().json(error("PIN_INVALIDO")));
        c.pinNovo(codigo, idMarta, temporal, "1234").andExpect(status().isBadRequest())
                .andExpect(content().json(error("PIN_DEMASIADO_FACIL")));
        // el temporal nunca es trivial, así que "fácil + igual al temporal" no puede darse a la vez;
        // se comprueba que el último del orden sale cuando solo falla esa condición
        c.pinNovo(codigo, idMarta, temporal, temporal).andExpect(status().isBadRequest())
                .andExpect(content().json(error("PIN_IGUAL_AL_TEMPORAL")));
    }

    // --- apoyo ---

    private void cincoFallos() throws Exception {
        for (int i = 0; i < 5; i++) {
            new ClienteParticipante(mvc).xaEstou(codigo, idMarta, PIN_MALO);
        }
        assertThat(marta().getBloqueosPinSeguidos()).isPositive();
    }

    /** Tres bloqueos seguidos, esperando 15 minutos entre ellos pero no tras el último. */
    private void bloquearTresVecesSinEsperarAlUltimo() throws Exception {
        for (int bloqueo = 0; bloqueo < 3; bloqueo++) {
            cincoFallos();
            if (bloqueo < 2) {
                reloj.avanzar(Duration.ofMinutes(15));
            }
        }
        assertThat(marta().getBloqueosPinSeguidos()).isEqualTo((short) 3);
    }
}
