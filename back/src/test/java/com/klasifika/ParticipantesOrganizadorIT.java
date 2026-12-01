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
import com.klasifika.entity.TallaCamiseta;
import com.klasifika.repository.ParticipanteRepository;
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

/** RF22, RF31 y RF32: el organizador corrige y elimina participantes de sus equipos. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({LimpiezaFlywayTest.class, DatosPrueba.class})
class ParticipantesOrganizadorIT {

    private static final ObjectMapper JSON = new ObjectMapper();

    @Autowired private MockMvc mvc;
    @Autowired private DatosPrueba datos;
    @Autowired private ParticipanteRepository participantes;

    private Organizacion org;
    private ClienteApi api;
    private Competicion comp;
    private Categoria mixta;
    private Equipo equipo;
    private String codigo;
    private ClienteParticipante cliente;
    private long idLucia;
    private long idMarta;
    private String tokenLucia;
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
        JsonNode lucia = leer(cliente.unirse(codigo, "Lucía", "M", "4827").andExpect(status().isCreated()));
        idLucia = lucia.get("participante").get("participanteId").asLong();
        tokenLucia = lucia.get("tokenSesion").asText();
        JsonNode marta = leer(cliente.unirse(codigo, "Marta", null, "8901").andExpect(status().isCreated()));
        idMarta = marta.get("participante").get("participanteId").asLong();
        tokenMarta = marta.get("tokenSesion").asText();
    }

    private static String error(String codigo) {
        return "{\"codigos\":[\"" + codigo + "\"]}";
    }

    private static JsonNode leer(ResultActions r) throws Exception {
        return JSON.readTree(r.andReturn().getResponse().getContentAsString());
    }

    private static String cuerpo(String nombre, String talla) {
        return JSON.createObjectNode().put("nombre", nombre).put("tallaCamiseta", talla).toString();
    }

    private Participante marta() {
        return participantes.findById(idMarta).orElseThrow();
    }

    private ResultActions editarMarta(String nombre, String talla) throws Exception {
        return api.editarParticipante(comp.getId(), equipo.getId(), idMarta, cuerpo(nombre, talla));
    }

    // --- editar (RF31) ---

    @Test
    void elOrganizadorCorrigeNombreYTallaDeMartaSinCerrarSuSesionNiCambiarSuPin() throws Exception {
        String hashPin = marta().getHashPin();
        String sesion = marta().getHashTokenSesion();

        editarMarta("Marta P.", "L").andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(idMarta))
                .andExpect(jsonPath("$.nombre").value("Marta P."))
                .andExpect(jsonPath("$.tallaCamiseta").value("L"));

        Participante p = marta();
        assertThat(p.getNombre()).isEqualTo("Marta P.");
        assertThat(p.getTallaCamiseta()).isEqualTo(TallaCamiseta.L);
        assertThat(p.getHashPin()).isEqualTo(hashPin);
        assertThat(p.isPinTemporal()).isFalse();
        assertThat(p.getHashTokenSesion()).isEqualTo(sesion);
        cliente.yo(tokenMarta).andExpect(status().isOk()).andExpect(jsonPath("$.nombre").value("Marta P."));
    }

    @Test
    void tambienSePuedeCorregirEnEnCursoSinCerrarLaSesion() throws Exception {
        datos.ponerEstado(comp, EstadoCompeticion.EN_CURSO);

        editarMarta("Marta P.", "S").andExpect(status().isOk());

        assertThat(marta().getNombre()).isEqualTo("Marta P.");
        cliente.yo(tokenMarta).andExpect(status().isOk());
    }

    @Test
    void enBorradorYFinalizadaEditarYEliminarSonInscripcionCerrada() throws Exception {
        for (EstadoCompeticion estado : List.of(EstadoCompeticion.BORRADOR, EstadoCompeticion.FINALIZADA)) {
            datos.ponerEstado(comp, estado);
            editarMarta("Marta P.", "S").andExpect(status().isConflict())
                    .andExpect(content().json(error("INSCRIPCION_CERRADA")));
            api.eliminarParticipante(comp.getId(), equipo.getId(), idMarta).andExpect(status().isConflict())
                    .andExpect(content().json(error("INSCRIPCION_CERRADA")));
        }
        assertThat(marta().getNombre()).isEqualTo("Marta");
    }

    @Test
    void validaNombreTallaYDuplicado() throws Exception {
        editarMarta("   ", "M").andExpect(status().isBadRequest())
                .andExpect(content().json(error("NOMBRE_PARTICIPANTE_VACIO")));
        editarMarta("L".repeat(51), "M").andExpect(status().isBadRequest())
                .andExpect(content().json(error("NOMBRE_PARTICIPANTE_DEMASIADO_LARGO")));
        editarMarta("Marta", "XXXL").andExpect(status().isBadRequest())
                .andExpect(content().json(error("TALLA_INVALIDA")));
        editarMarta("Marta", "m").andExpect(status().isBadRequest())
                .andExpect(content().json(error("TALLA_INVALIDA")));
        editarMarta(" lucía ", "M").andExpect(status().isConflict())
                .andExpect(content().json(error("NOMBRE_PARTICIPANTE_DUPLICADO")));

        assertThat(marta().getNombre()).isEqualTo("Marta");
        assertThat(marta().getTallaCamiseta()).isNull();
    }

    @Test
    void elPropioNombreNoEsDuplicadoYLaTallaPuedeQuedarVacia() throws Exception {
        editarMarta("MARTA", "XS").andExpect(status().isOk()).andExpect(jsonPath("$.nombre").value("MARTA"));
        editarMarta("Marta", null).andExpect(status().isOk())
                .andExpect(jsonPath("$.tallaCamiseta").doesNotExist());
        editarMarta("Marta", "").andExpect(status().isOk());

        assertThat(marta().getTallaCamiseta()).isNull();
    }

    @Test
    void laTallaDeLuciaSigueIntactaCuandoSeEditaAMarta() throws Exception {
        editarMarta("Marta P.", "XL").andExpect(status().isOk());

        assertThat(participantes.findById(idLucia).orElseThrow().getTallaCamiseta()).isEqualTo(TallaCamiseta.M);
        cliente.yo(tokenLucia).andExpect(status().isOk()).andExpect(jsonPath("$.tallaCamiseta").value("M"));
    }

    // --- eliminar (RF22) ---

    @Test
    void eliminarAMartaLiberaLaPlazaCierraSuSesionYOtraMartaPuedeUnirse() throws Exception {
        cliente.consultar(codigo).andExpect(jsonPath("$.plazasLibres").value(0));

        api.eliminarParticipante(comp.getId(), equipo.getId(), idMarta).andExpect(status().isNoContent());

        assertThat(participantes.findById(idMarta)).isEmpty();
        cliente.yo(tokenMarta).andExpect(status().isUnauthorized())
                .andExpect(content().json(error("SESION_NO_VALIDA")));
        cliente.yo(tokenLucia).andExpect(status().isOk());
        cliente.consultar(codigo).andExpect(jsonPath("$.plazasLibres").value(1))
                .andExpect(jsonPath("$.integrantes.length()").value(1));
        new ClienteParticipante(mvc).unirse(codigo, "Marta", null, "3718").andExpect(status().isCreated());
        assertThat(participantes.countByEquipoId(equipo.getId())).isEqualTo(2);
    }

    // --- no encontrados, otra organización, rol y token ---

    @Test
    void unParticipanteOUnEquipoInexistenteSonNoEncontrados() throws Exception {
        api.editarParticipante(comp.getId(), equipo.getId(), 999_999_999L, cuerpo("X", null))
                .andExpect(status().isNotFound()).andExpect(content().json(error("PARTICIPANTE_NO_ENCONTRADO")));
        api.eliminarParticipante(comp.getId(), equipo.getId(), 999_999_999L)
                .andExpect(status().isNotFound()).andExpect(content().json(error("PARTICIPANTE_NO_ENCONTRADO")));
        api.editarParticipante(comp.getId(), 999_999_999L, idMarta, cuerpo("X", null))
                .andExpect(status().isNotFound()).andExpect(content().json(error("EQUIPO_NO_ENCONTRADO")));
        api.eliminarParticipante(comp.getId(), "abc", idMarta)
                .andExpect(status().isNotFound()).andExpect(content().json(error("EQUIPO_NO_ENCONTRADO")));
        api.eliminarParticipante(comp.getId(), equipo.getId(), "abc")
                .andExpect(status().isNotFound()).andExpect(content().json(error("PARTICIPANTE_NO_ENCONTRADO")));
    }

    @Test
    void unParticipanteDeOtroEquipoDeLaMismaCompeticionEsNoEncontrado() throws Exception {
        Equipo croquis = datos.crearEquipoDirecto(comp, mixta, "Croquis", datos.codigoUnico());
        Participante noa = datos.crearParticipanteDirecto(croquis, "Noa", "4827");

        api.editarParticipante(comp.getId(), equipo.getId(), noa.getId(), cuerpo("Otra", null))
                .andExpect(status().isNotFound()).andExpect(content().json(error("PARTICIPANTE_NO_ENCONTRADO")));
        api.eliminarParticipante(comp.getId(), equipo.getId(), noa.getId())
                .andExpect(status().isNotFound());

        assertThat(participantes.findById(noa.getId()).orElseThrow().getNombre()).isEqualTo("Noa");
    }

    @Test
    void otraOrganizacionNoVeLaCompeticion() throws Exception {
        Organizacion otraOrg = datos.crearOrganizacion("otra");
        ClienteApi ajeno = new ClienteApi(mvc,
                datos.token(datos.crearUsuario(otraOrg, Rol.ORGANIZADOR, true, "clave")));

        ajeno.editarParticipante(comp.getId(), equipo.getId(), idMarta, cuerpo("X", null))
                .andExpect(status().isNotFound()).andExpect(content().json(error("COMPETICION_NO_ENCONTRADA")));
        ajeno.eliminarParticipante(comp.getId(), equipo.getId(), idMarta)
                .andExpect(status().isNotFound()).andExpect(content().json(error("COMPETICION_NO_ENCONTRADA")));
        ajeno.restablecerPin(comp.getId(), equipo.getId(), idMarta)
                .andExpect(status().isNotFound()).andExpect(content().json(error("COMPETICION_NO_ENCONTRADA")));

        assertThat(marta().getNombre()).isEqualTo("Marta");
    }

    @Test
    void unMonitorEsNoAutorizadoYSinTokenEsNoAutenticado() throws Exception {
        ClienteApi monitor = new ClienteApi(mvc,
                datos.token(datos.crearUsuario(org, Rol.MONITOR, true, "clave")));

        {
            ClienteApi c = monitor;
            c.editarParticipante(comp.getId(), equipo.getId(), idMarta, cuerpo("X", null))
                    .andExpect(status().isForbidden()).andExpect(content().json(error("NO_AUTORIZADO")));
            c.eliminarParticipante(comp.getId(), equipo.getId(), idMarta)
                    .andExpect(status().isForbidden()).andExpect(content().json(error("NO_AUTORIZADO")));
            c.restablecerPin(comp.getId(), equipo.getId(), idMarta)
                    .andExpect(status().isForbidden()).andExpect(content().json(error("NO_AUTORIZADO")));
        }
        mvc.perform(post("/api/competiciones/" + comp.getId() + "/equipos/" + equipo.getId()
                + "/participantes/" + idMarta + "/restablecer-pin"))
                .andExpect(status().isUnauthorized()).andExpect(content().json(error("NO_AUTENTICADO")));
        assertThat(marta().isPinTemporal()).isFalse();
    }
}
