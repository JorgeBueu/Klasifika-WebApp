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
import com.klasifika.service.ReglasPin;
import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** RF38 y RF40: "Restablecer PIN" del organizador y los dos pasos de la entrada con PIN temporal. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({LimpiezaFlywayTest.class, DatosPrueba.class, RelojPrueba.Config.class})
class RestablecerPinIT {

    private static final ObjectMapper JSON = new ObjectMapper();
    private static final String PIN_MARTA = "8901";
    private static final String PIN_MALO = "0852";

    @Autowired private MockMvc mvc;
    @Autowired private DatosPrueba datos;
    @Autowired private RelojPrueba reloj;
    @Autowired private ParticipanteRepository participantes;

    private Organizacion org;
    private ClienteApi api;
    private Competicion comp;
    private Categoria mixta;
    private Equipo equipo;
    private String codigo;
    private ClienteParticipante cliente;
    private long idMarta;
    private String tokenMarta;

    @BeforeEach
    void preparar() throws Exception {
        org = datos.crearOrganizacion("bonobo");
        api = new ClienteApi(mvc, datos.token(datos.crearUsuario(org, Rol.ORGANIZADOR, true, "clave")));
        comp = datos.crearCompeticion(org, "San Granito 2027", LocalDate.of(2027, 6, 19));
        mixta = datos.crearCategoria(comp, "Mixta");
        datos.ponerEstado(comp, EstadoCompeticion.INSCRIPCION_ABIERTA);
        codigo = datos.codigoUnico();
        equipo = datos.crearEquipoDirecto(comp, mixta, "Rocainómanas", codigo);
        cliente = new ClienteParticipante(mvc);
        cliente.unirse(codigo, "Lucía", "M", "4827").andExpect(status().isCreated());
        JsonNode marta = leer(cliente.unirse(codigo, "Marta", null, PIN_MARTA).andExpect(status().isCreated()));
        idMarta = marta.get("participante").get("participanteId").asLong();
        tokenMarta = marta.get("tokenSesion").asText();
    }

    private static String error(String codigo) {
        return "{\"codigos\":[\"" + codigo + "\"]}";
    }

    private static JsonNode leer(ResultActions r) throws Exception {
        return JSON.readTree(r.andReturn().getResponse().getContentAsString());
    }

    private Participante marta() {
        return participantes.findById(idMarta).orElseThrow();
    }

    /** "Restablecer PIN" por la API del organizador; devuelve el PIN temporal. */
    private String restablecer() throws Exception {
        return leer(api.restablecerPin(comp.getId(), equipo.getId(), idMarta)
                .andExpect(status().isOk())).get("pinTemporal").asText();
    }

    private ResultActions xaEstou(String pin) throws Exception {
        return new ClienteParticipante(mvc).xaEstou(codigo, idMarta, pin);
    }

    private ResultActions pinNovo(String actual, String nuevo) throws Exception {
        return new ClienteParticipante(mvc).pinNovo(codigo, idMarta, actual, nuevo);
    }

    private void bloquearDefinitivamente() throws Exception {
        for (int bloqueo = 0; bloqueo < 3; bloqueo++) {
            for (int i = 0; i < 5; i++) {
                xaEstou(PIN_MALO);
            }
            reloj.avanzar(Duration.ofMinutes(15));
        }
        assertThat(marta().getBloqueosPinSeguidos()).isEqualTo((short) 3);
    }

    // --- Restablecer PIN (RF40) ---

    @Test
    void restablecerDevuelveUnPinDeCuatroCifrasNoTrivialYCierraLaSesion() throws Exception {
        String hashAntes = marta().getHashPin();

        String pin = restablecer();

        assertThat(ReglasPin.bienFormado(pin)).isTrue();
        assertThat(ReglasPin.esTrivial(pin)).isFalse();
        cliente.yo(tokenMarta).andExpect(status().isUnauthorized())
                .andExpect(content().json(error("SESION_NO_VALIDA")));
        Participante p = marta();
        assertThat(p.getHashPin()).isNotEqualTo(hashAntes).startsWith("$2a$");
        assertThat(p.isPinTemporal()).isTrue();
        assertThat(p.getHashTokenSesion()).isNull();
        assertThat(p.getIntentosPinFallidos()).isZero();
        assertThat(p.getBloqueosPinSeguidos()).isZero();
        assertThat(p.getFechaBloqueoPin()).isNull();
    }

    @Test
    void restablecerQuitaElBloqueoDefinitivo() throws Exception {
        bloquearDefinitivamente();
        xaEstou(PIN_MARTA).andExpect(status().isLocked())
                .andExpect(jsonPath("$.codigos[0]").value("PIN_BLOQUEADO_DEFINITIVO"));

        String pin = restablecer();

        Participante p = marta();
        assertThat(p.getBloqueosPinSeguidos()).isZero();
        assertThat(p.getFechaBloqueoPin()).isNull();
        xaEstou(pin).andExpect(status().isOk()).andExpect(jsonPath("$.debeElegirPin").value(true));
    }

    @Test
    void conElPinTemporalXaEstouDaDebeElegirPinSinTokenNiSesion() throws Exception {
        String pin = restablecer();

        xaEstou(pin).andExpect(status().isOk())
                .andExpect(jsonPath("$.debeElegirPin").value(true))
                .andExpect(jsonPath("$.tokenSesion").doesNotExist())
                .andExpect(jsonPath("$.participante").doesNotExist());

        Participante p = marta();
        assertThat(p.getHashTokenSesion()).isNull();
        assertThat(p.isPinTemporal()).isTrue();
    }

    @Test
    void elPinTemporalCorrectoPoneLosContadoresACeroSinAbrirSesion() throws Exception {
        String pin = restablecer();
        xaEstou(PIN_MALO).andExpect(status().isUnauthorized());
        xaEstou(PIN_MALO).andExpect(status().isUnauthorized());
        assertThat(marta().getIntentosPinFallidos()).isEqualTo((short) 2);

        xaEstou(pin).andExpect(status().isOk());

        assertThat(marta().getIntentosPinFallidos()).isZero();
    }

    @Test
    void laConsultaDelCodigoEsIdenticaAntesYDespuesDelRestablecimiento() throws Exception {
        String antes = cliente.consultar(codigo).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        restablecer();

        String despues = cliente.consultar(codigo).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(despues).isEqualTo(antes);
    }

    // --- paso 2: elegir el PIN nuevo (RF38) ---

    @Test
    void elegirElPinNuevoIgualAlTemporalEsPinIgualAlTemporal() throws Exception {
        String pin = restablecer();

        pinNovo(pin, pin).andExpect(status().isBadRequest())
                .andExpect(content().json(error("PIN_IGUAL_AL_TEMPORAL")));

        assertThat(marta().isPinTemporal()).isTrue();
    }

    @Test
    void unPinNuevoTrivialOMalFormadoSeRechazaYElAciertoDelTemporalQuedaGuardado() throws Exception {
        String pin = restablecer();
        xaEstou(PIN_MALO).andExpect(status().isUnauthorized());
        xaEstou(PIN_MALO).andExpect(status().isUnauthorized());

        pinNovo(pin, "1234").andExpect(status().isBadRequest())
                .andExpect(content().json(error("PIN_DEMASIADO_FACIL")));
        assertThat(marta().getIntentosPinFallidos()).as("el acierto del temporal se guarda").isZero();
        pinNovo(pin, "12a4").andExpect(status().isBadRequest())
                .andExpect(content().json(error("PIN_INVALIDO")));

        Participante p = marta();
        assertThat(p.isPinTemporal()).isTrue();
        assertThat(p.getHashTokenSesion()).isNull();
    }

    @Test
    void unTemporalErroneoConPinNuevoTrivialEsPinIncorrectoYCuentaComoFallo() throws Exception {
        restablecer();

        pinNovo(PIN_MALO, "1234").andExpect(status().isUnauthorized())
                .andExpect(content().json(error("PIN_INCORRECTO")));

        assertThat(marta().getIntentosPinFallidos()).isEqualTo((short) 1);
    }

    @Test
    void conUnPinNuevoValidoEntraYElTemporalYaNoVale() throws Exception {
        String pin = restablecer();
        String hashTemporal = marta().getHashPin();

        JsonNode r = leer(pinNovo(pin, "3718").andExpect(status().isOk())
                .andExpect(jsonPath("$.debeElegirPin").value(false))
                .andExpect(jsonPath("$.participante.nombre").value("Marta")));

        Participante p = marta();
        assertThat(p.isPinTemporal()).isFalse();
        assertThat(p.getHashPin()).isNotEqualTo(hashTemporal).startsWith("$2a$");
        assertThat(p.getHashTokenSesion()).matches("^[0-9a-f]{64}$");
        cliente.yo(r.get("tokenSesion").asText()).andExpect(status().isOk());
        // el temporal ya no sirve; el PIN nuevo sí
        xaEstou(pin).andExpect(status().isUnauthorized()).andExpect(content().json(error("PIN_INCORRECTO")));
        xaEstou("3718").andExpect(status().isOk()).andExpect(jsonPath("$.debeElegirPin").value(false));
    }

    @Test
    void elTemporalSigueValiendoTrasAdelantarElRelojDias() throws Exception {
        String pin = restablecer();
        reloj.avanzar(Duration.ofDays(10));

        xaEstou(pin).andExpect(status().isOk()).andExpect(jsonPath("$.debeElegirPin").value(true));
        pinNovo(pin, "3718").andExpect(status().isOk());
    }

    @Test
    void unSegundoRestablecimientoInvalidaElPrimero() throws Exception {
        String primero = restablecer();
        String segundo = restablecer();
        // con 9.886 PIN posibles pueden coincidir una de cada ~10.000 veces: se repite si ocurre
        for (int i = 0; i < 5 && segundo.equals(primero); i++) {
            segundo = restablecer();
        }
        assertThat(segundo).isNotEqualTo(primero);

        xaEstou(primero).andExpect(status().isUnauthorized())
                .andExpect(content().json(error("PIN_INCORRECTO")));
        xaEstou(segundo).andExpect(status().isOk()).andExpect(jsonPath("$.debeElegirPin").value(true));
    }

    @Test
    void elegirPinNuevoSinRestablecimientoPendienteConElPinCorrectoEsCambioNoPermitido() throws Exception {
        String hashAntes = marta().getHashPin();

        pinNovo(PIN_MARTA, "3718").andExpect(status().isConflict())
                .andExpect(content().json(error("CAMBIO_PIN_NO_PERMITIDO")));

        assertThat(marta().getHashPin()).isEqualTo(hashAntes);
        xaEstou(PIN_MARTA).andExpect(status().isOk());
        xaEstou("3718").andExpect(status().isUnauthorized());
    }

    @Test
    void elegirPinNuevoSinRestablecimientoPendienteConElPinErroneoEsPinIncorrecto() throws Exception {
        pinNovo(PIN_MALO, "3718").andExpect(status().isUnauthorized())
                .andExpect(content().json(error("PIN_INCORRECTO")));

        assertThat(marta().getIntentosPinFallidos()).isEqualTo((short) 1);
    }

    @Test
    void unParticipanteEliminadoEntreElPaso1YElPaso2EsParticipanteNoEncontrado() throws Exception {
        String pin = restablecer();
        xaEstou(pin).andExpect(status().isOk());

        api.eliminarParticipante(comp.getId(), equipo.getId(), idMarta).andExpect(status().isNoContent());

        pinNovo(pin, "3718").andExpect(status().isNotFound())
                .andExpect(content().json(error("PARTICIPANTE_NO_ENCONTRADO")));
    }

    @Test
    void corregirLaTallaTrasRestablecerNoQuitaElTemporal() throws Exception {
        String pin = restablecer();

        api.editarParticipante(comp.getId(), equipo.getId(), idMarta,
                "{\"nombre\":\"Marta\",\"tallaCamiseta\":\"L\"}").andExpect(status().isOk());

        assertThat(marta().isPinTemporal()).isTrue();
        xaEstou(pin).andExpect(status().isOk()).andExpect(jsonPath("$.debeElegirPin").value(true));
    }

    // --- estados y pertenencia ---

    @Test
    void enBorradorYFinalizadaRestablecerEsInscripcionCerrada() throws Exception {
        String hashAntes = marta().getHashPin();
        for (EstadoCompeticion estado : List.of(EstadoCompeticion.BORRADOR, EstadoCompeticion.FINALIZADA)) {
            datos.ponerEstado(comp, estado);
            api.restablecerPin(comp.getId(), equipo.getId(), idMarta).andExpect(status().isConflict())
                    .andExpect(content().json(error("INSCRIPCION_CERRADA")));
        }
        assertThat(marta().getHashPin()).isEqualTo(hashAntes);
        assertThat(marta().isPinTemporal()).isFalse();
    }

    @Test
    void enEnCursoRestablecerFunciona() throws Exception {
        datos.ponerEstado(comp, EstadoCompeticion.EN_CURSO);

        api.restablecerPin(comp.getId(), equipo.getId(), idMarta).andExpect(status().isOk())
                .andExpect(jsonPath("$.pinTemporal").isString());
    }

    @Test
    void unParticipanteDeOtraCompeticionConElIdDeUnEquipoDeSanGranitoEsParticipanteNoEncontrado()
            throws Exception {
        Competicion copa = datos.crearCompeticion(org, "Copa", LocalDate.of(2027, 7, 1));
        Categoria catCopa = datos.crearCategoria(copa, "Mixta");
        Equipo croquis = datos.crearEquipoDirecto(copa, catCopa, "Croquis", datos.codigoUnico());
        Participante ajeno = datos.crearParticipanteDirecto(croquis, "Noa", "4827");
        String hashAntes = ajeno.getHashPin();

        api.restablecerPin(comp.getId(), equipo.getId(), ajeno.getId()).andExpect(status().isNotFound())
                .andExpect(content().json(error("PARTICIPANTE_NO_ENCONTRADO")));

        assertThat(participantes.findById(ajeno.getId()).orElseThrow().getHashPin()).isEqualTo(hashAntes);
    }

    @Test
    void restablecerNoDejaElPinTemporalEnLaListaDelOrganizador() throws Exception {
        String pin = restablecer();

        String lista = api.equipos(comp.getId()).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertThat(lista).doesNotContain("\"" + pin + "\"", "pinTemporal", "hash", "token");
    }
}
