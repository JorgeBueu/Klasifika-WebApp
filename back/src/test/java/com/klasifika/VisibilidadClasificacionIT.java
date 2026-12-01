package com.klasifika;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.klasifika.config.LimpiezaFlywayTest;
import com.klasifika.entity.Competicion;
import com.klasifika.entity.Organizacion;
import com.klasifika.entity.Rol;
import com.klasifika.entity.Usuario;
import com.klasifika.repository.CategoriaRepository;
import com.klasifika.repository.CompeticionRepository;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Spec 010, T1 (RF22, RF25 en el servidor; D41, D43, D58, D59, D62 a D65): el interruptor
 * "Mostrar clasificación", "Publicar clasificación" y la casilla de "Finalizar".
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({LimpiezaFlywayTest.class, DatosPrueba.class})
class VisibilidadClasificacionIT {

    private static final ObjectMapper JSON = new ObjectMapper();

    @Autowired private MockMvc mvc;
    @Autowired private DatosPrueba datos;
    @Autowired private CompeticionRepository competiciones;
    @Autowired private CategoriaRepository categorias;

    private Organizacion org;
    private Usuario organizador;
    private ClienteApi api;

    @BeforeEach
    void preparar() {
        org = datos.crearOrganizacion("bonobo");
        organizador = datos.crearUsuario(org, Rol.ORGANIZADOR, true, "clave");
        api = new ClienteApi(mvc, datos.token(organizador));
    }

    // --- utilidades ---

    private static String error(String codigo) {
        return "{\"codigos\":[\"" + codigo + "\"]}";
    }

    private int contador;

    /** Los nombres de competición son únicos en la organización: cada una lleva un número. */
    private long borrador() throws Exception {
        return api.crearCompeticion("San Granito " + (++contador));
    }

    private long inscripcionAbierta() throws Exception {
        long id = borrador();
        api.abrirInscripcionCon(id, 6, 4, ClienteApi.PUNTOS_SAN_GRANITO_MAPA).andExpect(status().isOk());
        return id;
    }

    private long enCurso() throws Exception {
        long id = inscripcionAbierta();
        api.estado(id, "EN_CURSO").andExpect(status().isOk());
        return id;
    }

    private JsonNode detalle(long id) throws Exception {
        return JSON.readTree(api.detalle(id).andExpect(status().isOk()).andReturn().getResponse()
                .getContentAsString());
    }

    private boolean oculta(long id) throws Exception {
        return detalle(id).get("clasificacionOculta").asBoolean();
    }

    // --- interruptor ---

    @Test
    void elInterruptorFuncionaEnBorradorInscripcionAbiertaYEnCursoSinTocarLaVersion() throws Exception {
        for (long id : new long[] {borrador(), inscripcionAbierta(), enCurso()}) {
            String estado = detalle(id).get("estado").asText();
            long version = api.version(id);

            api.ocultar(id, true).andExpect(status().isOk())
                    .andExpect(jsonPath("$.estadoCompeticion").value(estado))
                    .andExpect(jsonPath("$.clasificacionOculta").value(true));
            assertThat(oculta(id)).as(estado).isTrue();
            assertThat(api.version(id)).as("la versión no cambia en " + estado).isEqualTo(version);

            api.ocultar(id, false).andExpect(status().isOk())
                    .andExpect(jsonPath("$.clasificacionOculta").value(false));
            assertThat(oculta(id)).isFalse();
            assertThat(api.version(id)).isEqualTo(version);
        }
    }

    @Test
    void pedirElValorQueYaTieneEsUn200SinCambios() throws Exception {
        long id = enCurso();
        long version = api.version(id);

        api.ocultar(id, false).andExpect(status().isOk()).andExpect(jsonPath("$.clasificacionOculta").value(false));
        api.ocultar(id, true).andExpect(status().isOk());
        api.ocultar(id, true).andExpect(status().isOk()).andExpect(jsonPath("$.clasificacionOculta").value(true));

        assertThat(api.version(id)).isEqualTo(version);
    }

    @Test
    void tocarElInterruptorNoHaceQueGardarConLaVersionVistaDeCompeticionModificada() throws Exception {
        // BORRADOR: el cuerpo se prepara con la versión actual, se toca el interruptor y se guarda después
        long id = borrador();
        String config = api.configActual(id, 6, 4, ClienteApi.PUNTOS_SAN_GRANITO_MAPA);
        api.ocultar(id, true).andExpect(status().isOk());
        api.gardarBorrador(id, config).andExpect(status().isOk());
        assertThat(oculta(id)).as("guardar no toca la visibilidad").isTrue();

        // INSCRIPCION_ABIERTA: igual con "Gardar"
        long abierta = inscripcionAbierta();
        String config2 = api.configActual(abierta, 6, 4, ClienteApi.PUNTOS_SAN_GRANITO_MAPA);
        api.ocultar(abierta, true).andExpect(status().isOk());
        api.gardarEdicion(abierta, config2).andExpect(status().isOk());
    }

    // --- interruptor en FINALIZADA (D41, D62) ---

    @Test
    void enFinalizadaElInterruptorDaCompeticionFinalizadaSiempreOcultaOPublicada() throws Exception {
        for (boolean ocultaAlFinalizar : new boolean[] {true, false}) {
            long id = enCurso();
            api.estado(id, "FINALIZADA", ocultaAlFinalizar).andExpect(status().isOk());

            for (boolean valor : new boolean[] {true, false}) {
                api.ocultar(id, valor).andExpect(status().isConflict())
                        .andExpect(content().json(error("COMPETICION_FINALIZADA")));
            }
            assertThat(oculta(id)).isEqualTo(ocultaAlFinalizar);
        }
    }

    // --- datos no válidos (D64) y credenciales ---

    @Test
    void sinValorOConUnValorQueNoEsBooleanoDaPeticionInvalidaYNoCambiaNada() throws Exception {
        long id = enCurso();
        for (String cuerpo : new String[] {null, "{}", "[]", "{\"oculta\":\"si\"}", "{\"oculta\":\"true\"}",
                "{\"oculta\":1}", "{\"oculta\":null}", "{\"otra\":true}"}) {
            api.visibilidad(id, cuerpo).andExpect(status().isBadRequest())
                    .andExpect(content().json(error("PETICION_INVALIDA")));
        }
        assertThat(oculta(id)).isFalse();
    }

    @Test
    void peticionInvalidaVaAntesQueCompeticionNoEncontrada() throws Exception {
        api.visibilidad(987654321L, "{\"oculta\":\"si\"}").andExpect(status().isBadRequest())
                .andExpect(content().json(error("PETICION_INVALIDA")));
        api.ocultar(987654321L, true).andExpect(status().isNotFound())
                .andExpect(content().json(error("COMPETICION_NO_ENCONTRADA")));
    }

    @Test
    void credencialesDelInterruptorYDePublicar() throws Exception {
        long id = enCurso();
        Usuario monitor = datos.crearMonitor(org, "uxia" + UUID.randomUUID().toString().substring(0, 8));
        String cuerpo = "{\"oculta\":true}";

        // sin token
        mvc.perform(put("/api/competiciones/" + id + "/visibilidad-clasificacion")
                .contentType(MediaType.APPLICATION_JSON).content(cuerpo)).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/competiciones/" + id + "/publicar-clasificacion")).andExpect(status().isUnauthorized());
        // un monitor
        ClienteApi comoMonitor = new ClienteApi(mvc, datos.token(monitor));
        comoMonitor.ocultar(id, true).andExpect(status().isForbidden())
                .andExpect(content().json(error("NO_AUTORIZADO")));
        comoMonitor.publicar(id).andExpect(status().isForbidden()).andExpect(content().json(error("NO_AUTORIZADO")));
        // otra organización
        ClienteApi otra = new ClienteApi(mvc, datos.token(
                datos.crearUsuario(datos.crearOrganizacion("otra"), Rol.ORGANIZADOR, true, "clave")));
        otra.ocultar(id, true).andExpect(status().isNotFound())
                .andExpect(content().json(error("COMPETICION_NO_ENCONTRADA")));
        otra.publicar(id).andExpect(status().isNotFound())
                .andExpect(content().json(error("COMPETICION_NO_ENCONTRADA")));
        assertThat(oculta(id)).isFalse();
    }

    @Test
    void unParticipanteRecibeNoAutorizado() throws Exception {
        long id = inscripcionAbierta();
        Competicion c = competiciones.findById(id).orElseThrow();
        String codigo = datos.codigoUnico();
        datos.crearEquipoDirecto(c, categorias.findByCompeticionIdOrderByIdAsc(id).get(0), "Rocainómanas", codigo);
        String token = JSON.readTree(new ClienteParticipante(mvc).unirse(codigo, "Marta", null, "8901")
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString())
                .get("tokenSesion").asText();

        new ClienteApi(mvc, token).ocultar(id, true).andExpect(status().isForbidden())
                .andExpect(content().json(error("NO_AUTORIZADO")));
    }

    // --- Publicar clasificación (D63, D59) ---

    @Test
    void publicarEnFinalizadaOcultaLaDejaVisibleSinTocarLaVersion() throws Exception {
        long id = enCurso();
        api.estado(id, "FINALIZADA", true).andExpect(status().isOk());
        long version = api.version(id);

        api.publicar(id).andExpect(status().isOk())
                .andExpect(jsonPath("$.estadoCompeticion").value("FINALIZADA"))
                .andExpect(jsonPath("$.clasificacionOculta").value(false));

        assertThat(oculta(id)).isFalse();
        assertThat(api.version(id)).isEqualTo(version);
    }

    @Test
    void publicarUnaPublicadaEsUn200SinCambios() throws Exception {
        long id = enCurso();
        api.estado(id, "FINALIZADA", false).andExpect(status().isOk());

        api.publicar(id).andExpect(status().isOk()).andExpect(jsonPath("$.clasificacionOculta").value(false));
        api.publicar(id).andExpect(status().isOk()).andExpect(jsonPath("$.clasificacionOculta").value(false));
    }

    @Test
    void publicarFueraDeFinalizadaDaTransicionNoPermitida() throws Exception {
        for (long id : new long[] {borrador(), inscripcionAbierta(), enCurso()}) {
            api.publicar(id).andExpect(status().isConflict())
                    .andExpect(content().json(error("TRANSICION_NO_PERMITIDA")));
        }
    }

    @Test
    void publicarSigueFuncionandoPasadoElPlazoDeLectura() throws Exception {
        long id = enCurso();
        api.estado(id, "FINALIZADA", true).andExpect(status().isOk());
        datos.ponerFechaFin(competiciones.findById(id).orElseThrow(), Instant.now().minus(Duration.ofDays(30)));

        api.publicar(id).andExpect(status().isOk()).andExpect(jsonPath("$.clasificacionOculta").value(false));
    }

    // --- la casilla de "Finalizar" (D27, D47, D65) ---

    @Test
    void finalizarConLaCasillaMarcadaDejaLaClasificacionOculta() throws Exception {
        long id = enCurso();

        api.estado(id, "FINALIZADA", true).andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("FINALIZADA"))
                .andExpect(jsonPath("$.clasificacionOculta").value(true));
        assertThat(oculta(id)).isTrue();
    }

    @Test
    void finalizarConLaCasillaSinMarcarLaDejaPublicadaAunqueEstuvieraOculta() throws Exception {
        long id = enCurso();
        api.ocultar(id, true).andExpect(status().isOk());

        api.estado(id, "FINALIZADA", false).andExpect(status().isOk())
                .andExpect(jsonPath("$.clasificacionOculta").value(false));
        assertThat(oculta(id)).isFalse();
    }

    @Test
    void sinLaCasillaOConUnValorQueNoEsBooleanoDaPeticionInvalidaYSigueEnCurso() throws Exception {
        long id = enCurso();
        api.ocultar(id, true).andExpect(status().isOk());
        long version = api.version(id);

        for (String cuerpo : new String[] {"{\"estado\":\"FINALIZADA\"}",
                "{\"estado\":\"FINALIZADA\",\"ocultarClasificacion\":\"si\"}",
                "{\"estado\":\"FINALIZADA\",\"ocultarClasificacion\":\"false\"}",
                "{\"estado\":\"FINALIZADA\",\"ocultarClasificacion\":1}",
                "{\"estado\":\"FINALIZADA\",\"ocultarClasificacion\":null}"}) {
            api.estado(id, "FINALIZADA", cuerpo).andExpect(status().isBadRequest())
                    .andExpect(content().json(error("PETICION_INVALIDA")));
        }
        JsonNode d = detalle(id);
        assertThat(d.get("estado").asText()).isEqualTo("EN_CURSO");
        assertThat(d.get("clasificacionOculta").asBoolean()).as("la visibilidad no cambia").isTrue();
        assertThat(d.get("version").asLong()).isEqualTo(version);
    }

    @Test
    void unCuerpoQueNoEsUnObjetoSigueSiendoPeticionInvalida() throws Exception {
        long id = enCurso();

        api.estado(id, "FINALIZADA", "[]").andExpect(status().isBadRequest())
                .andExpect(content().json(error("PETICION_INVALIDA")));
    }

    @Test
    void finalizarSobreFinalizadaSinLaCasillaDaTransicionNoPermitidaAntesQuePeticionInvalida() throws Exception {
        long id = enCurso();
        api.estado(id, "FINALIZADA", false).andExpect(status().isOk());

        api.estado(id, "FINALIZADA", "{\"estado\":\"FINALIZADA\"}").andExpect(status().isConflict())
                .andExpect(content().json(error("TRANSICION_NO_PERMITIDA")));
    }

    @Test
    void empezarLaCompeticionIgnoraLaCasilla() throws Exception {
        long id = inscripcionAbierta();

        api.estado(id, "EN_CURSO").andExpect(status().isOk()).andExpect(jsonPath("$.estado").value("EN_CURSO"));
        long otra = inscripcionAbierta();
        api.estado(otra, "EN_CURSO", "{\"estado\":\"EN_CURSO\",\"ocultarClasificacion\":\"si\"}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.clasificacionOculta").value(false));
    }
}
