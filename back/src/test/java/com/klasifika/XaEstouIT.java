package com.klasifika;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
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
import java.time.Instant;
import java.time.LocalDate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** RF36 y RF37: "Xa estou no equipo", sesión única y bloqueos del PIN (con reloj simulado). */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({LimpiezaFlywayTest.class, DatosPrueba.class, RelojPrueba.Config.class})
class XaEstouIT {

    private static final ObjectMapper JSON = new ObjectMapper();
    private static final Duration QUINCE_MINUTOS = Duration.ofMinutes(15);
    /** PIN de Marta: 8901, no trivial. PIN_MALO es cualquier otro. */
    private static final String PIN_MARTA = "8901";
    private static final String PIN_MALO = "0852";

    @Autowired private MockMvc mvc;
    @Autowired private DatosPrueba datos;
    @Autowired private RelojPrueba reloj;
    @Autowired private ParticipanteRepository participantes;

    private ClienteApi api;
    private Competicion comp;
    private Categoria mixta;
    private Equipo equipo;
    private String codigo;
    private ClienteParticipante cliente;
    private long idLucia;
    private long idMarta;
    private String tokenMarta;

    @BeforeEach
    void preparar() throws Exception {
        Organizacion org = datos.crearOrganizacion("bonobo");
        api = new ClienteApi(mvc, datos.token(datos.crearUsuario(org, Rol.ORGANIZADOR, true, "clave")));
        comp = datos.crearCompeticion(org, "San Granito 2027", LocalDate.of(2027, 6, 19));
        mixta = datos.crearCategoria(comp, "Mixta");
        datos.ponerEstado(comp, EstadoCompeticion.INSCRIPCION_ABIERTA);
        codigo = datos.codigoUnico();
        equipo = datos.crearEquipoDirecto(comp, mixta, "Rocainómanas", codigo);
        cliente = new ClienteParticipante(mvc);
        JsonNode lucia = leer(cliente.unirse(codigo, "Lucía", "M", "4827").andExpect(status().isCreated()));
        idLucia = lucia.get("participante").get("participanteId").asLong();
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

    /** Un intento con el PIN erróneo desde un origen distinto cada vez (RF39 no interviene). */
    private ResultActions fallo() throws Exception {
        return new ClienteParticipante(mvc).xaEstou(codigo, idMarta, PIN_MALO);
    }

    private void cuatroFallos() throws Exception {
        for (int i = 0; i < 4; i++) {
            fallo().andExpect(status().isUnauthorized()).andExpect(content().json(error("PIN_INCORRECTO")));
        }
    }

    /** Cinco fallos seguidos: cuatro PIN_INCORRECTO y el quinto devuelve el bloqueo. */
    private ResultActions provocarBloqueo() throws Exception {
        cuatroFallos();
        return fallo();
    }

    private static Instant reintentarDesde(ResultActions r) throws Exception {
        return Instant.parse(leer(r).get("reintentarDesde").asText());
    }

    // --- entrada y sesión única (RF36) ---

    @Test
    void martaEntraEnOtroMovilConSuPinYSusDatosQuedanIgualesPeroLaSesionCambia() throws Exception {
        Participante antes = marta();
        String sesionAntes = antes.getHashTokenSesion();
        String hashPin = antes.getHashPin();
        Instant alta = antes.getFechaAlta();

        ClienteParticipante otroMovil = new ClienteParticipante(mvc);
        JsonNode r = leer(otroMovil.xaEstou(codigo, idMarta, PIN_MARTA).andExpect(status().isOk())
                .andExpect(jsonPath("$.debeElegirPin").value(false))
                .andExpect(jsonPath("$.participante.nombre").value("Marta"))
                .andExpect(jsonPath("$.participante.participanteId").value(idMarta)));
        String tokenNuevo = r.get("tokenSesion").asText();

        assertThat(tokenNuevo).hasSize(43).isNotEqualTo(tokenMarta);
        Participante despues = marta();
        assertThat(despues.getNombre()).isEqualTo("Marta");
        assertThat(despues.getTallaCamiseta()).isNull();
        assertThat(despues.getFechaAlta()).isEqualTo(alta);
        assertThat(despues.getHashPin()).isEqualTo(hashPin);
        assertThat(despues.isPinTemporal()).isFalse();
        assertThat(despues.getHashTokenSesion()).matches("^[0-9a-f]{64}$").isNotEqualTo(sesionAntes);

        // el primer móvil pierde la sesión; el nuevo la tiene
        cliente.yo(tokenMarta).andExpect(status().isUnauthorized())
                .andExpect(content().json(error("SESION_NO_VALIDA")));
        otroMovil.yo(tokenNuevo).andExpect(status().isOk()).andExpect(jsonPath("$.nombre").value("Marta"));
    }

    @Test
    void entrarDespuesEnUnTercerMovilDejaSoloEseValido() throws Exception {
        String segundo = leer(new ClienteParticipante(mvc).xaEstou(codigo, idMarta, PIN_MARTA)
                .andExpect(status().isOk())).get("tokenSesion").asText();
        String tercero = leer(new ClienteParticipante(mvc).xaEstou(codigo, idMarta, PIN_MARTA)
                .andExpect(status().isOk())).get("tokenSesion").asText();

        cliente.yo(tokenMarta).andExpect(status().isUnauthorized());
        cliente.yo(segundo).andExpect(status().isUnauthorized())
                .andExpect(content().json(error("SESION_NO_VALIDA")));
        cliente.yo(tercero).andExpect(status().isOk());
    }

    @Test
    void elCodigoSeAceptaEscritoEnMinusculasYConEspacio() throws Exception {
        String escrito = (codigo.substring(0, 3) + " " + codigo.substring(3)).toLowerCase();

        new ClienteParticipante(mvc).xaEstou(escrito, idMarta, PIN_MARTA).andExpect(status().isOk());
    }

    // --- contadores y bloqueos (RF37) ---

    @Test
    void cuatroFallosSeguidosYUnAciertoDejanElContadorACero() throws Exception {
        cuatroFallos();
        assertThat(marta().getIntentosPinFallidos()).isEqualTo((short) 4);

        new ClienteParticipante(mvc).xaEstou(codigo, idMarta, PIN_MARTA).andExpect(status().isOk());

        assertThat(marta().getIntentosPinFallidos()).isZero();
        assertThat(marta().getBloqueosPinSeguidos()).isZero();
    }

    @Test
    void cadaFalloQuedaGuardadoAunqueLaRespuestaSeaUnError() throws Exception {
        for (int esperado = 1; esperado <= 4; esperado++) {
            fallo().andExpect(status().isUnauthorized());
            assertThat(marta().getIntentosPinFallidos()).isEqualTo((short) esperado);
        }
    }

    @Test
    void elQuintoFalloBloqueaDuranteQuinceMinutosConLaHoraDeReintento() throws Exception {
        Instant inicio = reloj.instant();

        ResultActions quinto = provocarBloqueo().andExpect(status().isLocked())
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.codigos[0]").value("PIN_BLOQUEADO"));

        assertThat(reintentarDesde(quinto)).isEqualTo(inicio.plus(QUINCE_MINUTOS));
        Participante p = marta();
        assertThat(p.getBloqueosPinSeguidos()).isEqualTo((short) 1);
        assertThat(p.getIntentosPinFallidos()).isZero();
        assertThat(p.getFechaBloqueoPin()).isEqualTo(inicio);
    }

    @Test
    void duranteElBloqueoElPinCorrectoDaLaMismaHoraYNoCuenta() throws Exception {
        Instant inicio = reloj.instant();
        provocarBloqueo().andExpect(status().isLocked());
        reloj.avanzar(Duration.ofMinutes(5));

        ResultActions conPinCorrecto = new ClienteParticipante(mvc).xaEstou(codigo, idMarta, PIN_MARTA)
                .andExpect(status().isLocked()).andExpect(jsonPath("$.codigos[0]").value("PIN_BLOQUEADO"));
        ResultActions conPinMalo = fallo().andExpect(status().isLocked());

        assertThat(reintentarDesde(conPinCorrecto)).isEqualTo(inicio.plus(QUINCE_MINUTOS));
        assertThat(reintentarDesde(conPinMalo)).isEqualTo(inicio.plus(QUINCE_MINUTOS));
        Participante p = marta();
        assertThat(p.getIntentosPinFallidos()).isZero();
        assertThat(p.getBloqueosPinSeguidos()).isEqualTo((short) 1);
        assertThat(p.getFechaBloqueoPin()).isEqualTo(inicio);
    }

    @Test
    void tras15MinutosVuelvenAHaberCincoIntentosYElSiguienteBloqueoSumaUno() throws Exception {
        provocarBloqueo().andExpect(status().isLocked());
        reloj.avanzar(QUINCE_MINUTOS);

        // otra vez 4 PIN_INCORRECTO y el quinto bloquea de nuevo
        provocarBloqueo().andExpect(status().isLocked())
                .andExpect(jsonPath("$.codigos[0]").value("PIN_BLOQUEADO"));

        assertThat(marta().getBloqueosPinSeguidos()).isEqualTo((short) 2);
    }

    @Test
    void tresBloqueosSeguidosSonDefinitivosSinHoraAunqueSePongaElPinCorrectoDiasDespues() throws Exception {
        provocarBloqueo().andExpect(status().isLocked());
        reloj.avanzar(QUINCE_MINUTOS);
        provocarBloqueo().andExpect(status().isLocked()).andExpect(jsonPath("$.reintentarDesde").exists());
        reloj.avanzar(QUINCE_MINUTOS);

        // el tercer bloqueo ya es definitivo: sin hora de reintento
        provocarBloqueo().andExpect(status().isLocked())
                .andExpect(jsonPath("$.codigos[0]").value("PIN_BLOQUEADO_DEFINITIVO"))
                .andExpect(jsonPath("$.reintentarDesde").doesNotExist());
        assertThat(marta().getBloqueosPinSeguidos()).isEqualTo((short) 3);

        for (int dias : new int[] {0, 1, 10}) {
            reloj.avanzar(Duration.ofDays(dias));
            new ClienteParticipante(mvc).xaEstou(codigo, idMarta, PIN_MARTA).andExpect(status().isLocked())
                    .andExpect(jsonPath("$.codigos[0]").value("PIN_BLOQUEADO_DEFINITIVO"))
                    .andExpect(jsonPath("$.reintentarDesde").doesNotExist());
            fallo().andExpect(status().isLocked())
                    .andExpect(jsonPath("$.codigos[0]").value("PIN_BLOQUEADO_DEFINITIVO"));
        }
        // los intentos durante el bloqueo definitivo no cuentan
        assertThat(marta().getIntentosPinFallidos()).isZero();
        assertThat(marta().getBloqueosPinSeguidos()).isEqualTo((short) 3);
    }

    @Test
    void unAciertoEntreBloqueosPoneLosDosContadoresACero() throws Exception {
        provocarBloqueo().andExpect(status().isLocked());
        reloj.avanzar(QUINCE_MINUTOS);
        provocarBloqueo().andExpect(status().isLocked());
        reloj.avanzar(QUINCE_MINUTOS);
        assertThat(marta().getBloqueosPinSeguidos()).isEqualTo((short) 2);

        new ClienteParticipante(mvc).xaEstou(codigo, idMarta, PIN_MARTA).andExpect(status().isOk());

        Participante p = marta();
        assertThat(p.getBloqueosPinSeguidos()).isZero();
        assertThat(p.getIntentosPinFallidos()).isZero();
        assertThat(p.getFechaBloqueoPin()).isNull();
        // y el siguiente bloqueo es el primero, no el tercero
        provocarBloqueo().andExpect(jsonPath("$.codigos[0]").value("PIN_BLOQUEADO"));
        assertThat(marta().getBloqueosPinSeguidos()).isEqualTo((short) 1);
    }

    @Test
    void unPinMalFormadoCuentaComoFalloYNoSeConfundeConPinInvalido() throws Exception {
        ClienteParticipante otro = new ClienteParticipante(mvc);
        for (String pin : new String[] {"12a4", "123", "", "12345"}) {
            otro.xaEstou(codigo, idMarta, pin).andExpect(status().isUnauthorized())
                    .andExpect(content().json(error("PIN_INCORRECTO")));
        }
        assertThat(marta().getIntentosPinFallidos()).isEqualTo((short) 4);

        // el quinto, sin PIN en el JSON, bloquea
        otro.xaEstou(codigo, idMarta, null).andExpect(status().isLocked())
                .andExpect(jsonPath("$.codigos[0]").value("PIN_BLOQUEADO"));
    }

    @Test
    void losFallosNoCierranLaSesionVigenteDeMartaNiAfectanALucia() throws Exception {
        provocarBloqueo().andExpect(status().isLocked());

        // Marta bloqueada, pero su móvil sigue dentro
        cliente.yo(tokenMarta).andExpect(status().isOk());
        // Lucía no se entera
        new ClienteParticipante(mvc).xaEstou(codigo, idLucia, "4827").andExpect(status().isOk());
        Participante lucia = participantes.findById(idLucia).orElseThrow();
        assertThat(lucia.getIntentosPinFallidos()).isZero();
        assertThat(lucia.getBloqueosPinSeguidos()).isZero();
        assertThat(lucia.getFechaBloqueoPin()).isNull();
        // un PIN de Lucía equivocado solo cuenta para Lucía
        new ClienteParticipante(mvc).xaEstou(codigo, idLucia, PIN_MALO).andExpect(status().isUnauthorized());
        assertThat(marta().getIntentosPinFallidos()).isZero();
    }

    // --- participante inexistente, de otro equipo o eliminado (RF36) ---

    @Test
    void participanteDeOtroEquipoInexistenteOEliminadoDaLaMismaRespuesta() throws Exception {
        Equipo otro = datos.crearEquipoDirecto(comp, mixta, "Croquis", datos.codigoUnico());
        Participante ajeno = datos.crearParticipanteDirecto(otro, "Noa", "4827");
        participantes.deleteById(idLucia);
        ClienteParticipante c = new ClienteParticipante(mvc);

        String deOtroEquipo = c.xaEstou(codigo, ajeno.getId(), "4827").andExpect(status().isNotFound())
                .andExpect(content().json(error("PARTICIPANTE_NO_ENCONTRADO")))
                .andReturn().getResponse().getContentAsString();
        String inexistente = c.xaEstou(codigo, 999_999_999L, "4827").andExpect(status().isNotFound())
                .andReturn().getResponse().getContentAsString();
        String eliminado = c.xaEstou(codigo, idLucia, "4827").andExpect(status().isNotFound())
                .andReturn().getResponse().getContentAsString();
        String sinId = c.xaEstou(codigo, null, "4827").andExpect(status().isNotFound())
                .andReturn().getResponse().getContentAsString();

        assertThat(inexistente).isEqualTo(deOtroEquipo);
        assertThat(eliminado).isEqualTo(deOtroEquipo);
        assertThat(sinId).isEqualTo(deOtroEquipo);
        // no se ha tocado a quien pertenecía a otro equipo
        assertThat(participantes.findById(ajeno.getId()).orElseThrow().getIntentosPinFallidos()).isZero();
    }

    @Test
    void unIdentificadorQueNoEsUnNumeroEsParticipanteNoEncontrado() throws Exception {
        mvc.perform(post("/api/entrada/xa-estou").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"codigo\":\"" + codigo + "\",\"participanteId\":\"abc\",\"pin\":\"4827\"}"))
                .andExpect(status().isNotFound())
                .andExpect(content().json(error("PARTICIPANTE_NO_ENCONTRADO")));
    }

    @Test
    void unCodigoQueNoValeNoDaPasoAunqueElParticipanteExista() throws Exception {
        new ClienteParticipante(mvc).xaEstou(datos.codigoUnico(), idMarta, PIN_MARTA)
                .andExpect(status().isNotFound()).andExpect(content().json(error("CODIGO_NO_VALIDO")));
    }

    @Test
    void elOrganizadorRenombraAMartaYEllaEntraIgualYRecibeElNombreNuevo() throws Exception {
        api.editarParticipante(comp.getId(), equipo.getId(), idMarta,
                "{\"nombre\":\"Marta P.\",\"tallaCamiseta\":\"S\"}").andExpect(status().isOk());

        new ClienteParticipante(mvc).xaEstou(codigo, idMarta, PIN_MARTA).andExpect(status().isOk())
                .andExpect(jsonPath("$.participante.nombre").value("Marta P."))
                .andExpect(jsonPath("$.participante.tallaCamiseta").value("S"));
    }

    @Test
    void enFinalizadaEsEntradaCerrada() throws Exception {
        datos.ponerEstado(comp, EstadoCompeticion.FINALIZADA);

        new ClienteParticipante(mvc).xaEstou(codigo, idMarta, PIN_MARTA).andExpect(status().isConflict())
                .andExpect(content().json(error("ENTRADA_CERRADA")));
        assertThat(marta().getHashTokenSesion()).isNotNull();
    }

    @Test
    void enEnCursoTambienSePuedeEntrar() throws Exception {
        datos.ponerEstado(comp, EstadoCompeticion.EN_CURSO);

        new ClienteParticipante(mvc).xaEstou(codigo, idMarta, PIN_MARTA).andExpect(status().isOk());
    }
}
