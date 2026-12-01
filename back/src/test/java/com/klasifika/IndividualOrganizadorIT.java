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
import com.klasifika.entity.TallaCamiseta;
import com.klasifika.repository.EquipoRepository;
import com.klasifika.repository.ParticipanteRepository;
import java.time.LocalDate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpMethod;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/**
 * Spec 004, modalidad individual desde el organizador: RF5, RF6 y RF8 en el servidor. Una
 * inscripción es una persona: "Editar" cambia nombre, categoría y talla a la vez, y las acciones
 * sobre el participante suelto (editar y eliminar) no existen.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({LimpiezaFlywayTest.class, DatosPrueba.class})
class IndividualOrganizadorIT {

    private static final ObjectMapper JSON = new ObjectMapper();

    @Autowired private MockMvc mvc;
    @Autowired private DatosPrueba datos;
    @Autowired private EquipoRepository equipos;
    @Autowired private ParticipanteRepository participantes;

    private Organizacion org;
    private ClienteApi api;
    private ClienteParticipante cliente;
    private Competicion comp;
    private Categoria feminina;
    private Categoria masculina;

    @BeforeEach
    void preparar() {
        org = datos.crearOrganizacion("bonobo");
        api = new ClienteApi(mvc, datos.token(datos.crearUsuario(org, Rol.ORGANIZADOR, true, "clave")));
        cliente = new ClienteParticipante(mvc);
        comp = datos.crearCompeticion(org, "Bloque de iniciación", LocalDate.of(2027, 6, 19));
        datos.ponerModalidad(comp, 1);
        feminina = datos.crearCategoria(comp, "Feminina");
        masculina = datos.crearCategoria(comp, "Masculina");
        datos.ponerEstado(comp, EstadoCompeticion.INSCRIPCION_ABIERTA);
    }

    private static String error(String codigo) {
        return "{\"codigos\":[\"" + codigo + "\"]}";
    }

    private static JsonNode leer(ResultActions r) throws Exception {
        return JSON.readTree(r.andReturn().getResponse().getContentAsString());
    }

    private JsonNode alta(String nombre, Categoria categoria) throws Exception {
        return leer(api.crearEquipo(comp.getId(), nombre, categoria.getId())
                .andExpect(status().isCreated()));
    }

    /** Lucía ya entró: equipo, código, participante y token de su sesión. */
    private record Lucia(long equipoId, String codigo, long participanteId, String token) { }

    /** Alta de Lucía (Feminina) y su entrada con talla M y PIN 4827. */
    private Lucia luciaDentro() throws Exception {
        JsonNode a = alta("Lucía", feminina);
        String codigo = a.get("codigo").asText();
        JsonNode e = leer(cliente.unirse(codigo, null, "M", "4827").andExpect(status().isCreated()));
        return new Lucia(a.get("id").asLong(), codigo,
                e.get("participante").get("participanteId").asLong(), e.get("tokenSesion").asText());
    }

    private Participante participante(long id) {
        return participantes.findById(id).orElseThrow();
    }

    // --- alta (RF6) ---

    @Test
    void altaDeLuciaEnInscripcionAbiertaYDeAntonEnEnCursoDaCodigoYElMismoNombreEsDuplicado()
            throws Exception {
        assertThat(alta("Lucía", feminina).get("codigo").asText()).hasSize(6);
        api.crearEquipo(comp.getId(), "lucía ", feminina.getId()).andExpect(status().isConflict())
                .andExpect(content().json(error("EQUIPO_DUPLICADO")));

        datos.ponerEstado(comp, EstadoCompeticion.EN_CURSO);
        assertThat(alta("Antón", masculina).get("codigo").asText()).hasSize(6);
    }

    // --- "Editar" (RF8) ---

    @Test
    void editarALuciaCambiaEquipoYParticipanteSinTocarSuSesionNiSuPin() throws Exception {
        Lucia lucia = luciaDentro();
        String hashAntes = participante(lucia.participanteId()).getHashPin();

        api.editarEquipo(comp.getId(), lucia.equipoId(), "Lucía R.", masculina.getId(), "S")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").value("Lucía R."))
                .andExpect(jsonPath("$.categoriaNombre").value("Masculina"))
                .andExpect(jsonPath("$.participantes[0].nombre").value("Lucía R."))
                .andExpect(jsonPath("$.participantes[0].tallaCamiseta").value("S"));

        Equipo e = equipos.findById(lucia.equipoId()).orElseThrow();
        assertThat(e.getNombre()).isEqualTo("Lucía R.");
        assertThat(e.getCategoria().getId()).isEqualTo(masculina.getId());
        Participante p = participante(lucia.participanteId());
        assertThat(p.getNombre()).isEqualTo("Lucía R.");
        assertThat(p.getTallaCamiseta()).isEqualTo(TallaCamiseta.S);
        assertThat(p.getHashPin()).isEqualTo(hashAntes);
        cliente.yo(lucia.token()).andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").value("Lucía R."));
    }

    @Test
    void conElNombreDeOtraPersonaOUnaTallaMalaNoCambiaNadaNiLaTalla() throws Exception {
        Lucia lucia = luciaDentro();
        alta("Marta", feminina);

        api.editarEquipo(comp.getId(), lucia.equipoId(), "marta", masculina.getId(), "S")
                .andExpect(status().isConflict()).andExpect(content().json(error("EQUIPO_DUPLICADO")));
        api.editarEquipo(comp.getId(), lucia.equipoId(), "Lucía R.", masculina.getId(), "m")
                .andExpect(status().isBadRequest()).andExpect(content().json(error("TALLA_INVALIDA")));

        Equipo e = equipos.findById(lucia.equipoId()).orElseThrow();
        assertThat(e.getNombre()).isEqualTo("Lucía");
        assertThat(e.getCategoria().getId()).isEqualTo(feminina.getId());
        Participante p = participante(lucia.participanteId());
        assertThat(p.getNombre()).isEqualTo("Lucía");
        assertThat(p.getTallaCamiseta()).isEqualTo(TallaCamiseta.M);
    }

    @Test
    void conLaTallaVaciaLuciaQuedaSinTalla() throws Exception {
        Lucia lucia = luciaDentro();

        api.editarEquipo(comp.getId(), lucia.equipoId(), "Lucía", feminina.getId(), "")
                .andExpect(status().isOk());

        assertThat(participante(lucia.participanteId()).getTallaCamiseta()).isNull();
    }

    @Test
    void antonPendienteNoAdmiteTallaPeroSiNombreYCategoria() throws Exception {
        long anton = alta("Antón", masculina).get("id").asLong();

        api.editarEquipo(comp.getId(), anton, "Antón P.", masculina.getId(), "L")
                .andExpect(status().isConflict()).andExpect(content().json(error("PARTICIPANTE_PENDIENTE")));
        assertThat(equipos.findById(anton).orElseThrow().getNombre()).isEqualTo("Antón");

        api.editarEquipo(comp.getId(), anton, "Antón P.", feminina.getId(), null)
                .andExpect(status().isOk()).andExpect(jsonPath("$.nombre").value("Antón P."))
                .andExpect(jsonPath("$.participantes.length()").value(0));
        assertThat(equipos.findById(anton).orElseThrow().getNombre()).isEqualTo("Antón P.");
    }

    // --- acciones sobre el participante suelto ---

    @Test
    void editarYEliminarElParticipanteDeLuciaDanAccionNoPermitidaYNoCambianNada() throws Exception {
        Lucia lucia = luciaDentro();
        String conflicto = error("ACCION_NO_PERMITIDA_INDIVIDUAL");

        api.editarParticipante(comp.getId(), lucia.equipoId(), lucia.participanteId(),
                "{\"nombre\":\"Pepe\",\"tallaCamiseta\":\"L\"}")
                .andExpect(status().isConflict()).andExpect(content().json(conflicto));
        api.editarParticipante(comp.getId(), lucia.equipoId(), lucia.participanteId(),
                "{\"tallaCamiseta\":\"L\"}")
                .andExpect(status().isConflict()).andExpect(content().json(conflicto));
        api.eliminarParticipante(comp.getId(), lucia.equipoId(), lucia.participanteId())
                .andExpect(status().isConflict()).andExpect(content().json(conflicto));

        Participante p = participante(lucia.participanteId());
        assertThat(p.getNombre()).isEqualTo("Lucía");
        assertThat(p.getTallaCamiseta()).isEqualTo(TallaCamiseta.M);
    }

    @Test
    void conParticipanteInexistenteOFinalizadaVanAntesQueAccionNoPermitida() throws Exception {
        Lucia lucia = luciaDentro();

        api.editarParticipante(comp.getId(), lucia.equipoId(), 999999, "{\"nombre\":\"Pepe\"}")
                .andExpect(status().isNotFound())
                .andExpect(content().json(error("PARTICIPANTE_NO_ENCONTRADO")));
        api.eliminarParticipante(comp.getId(), lucia.equipoId(), 999999)
                .andExpect(status().isNotFound())
                .andExpect(content().json(error("PARTICIPANTE_NO_ENCONTRADO")));

        datos.ponerEstado(comp, EstadoCompeticion.FINALIZADA);
        api.editarParticipante(comp.getId(), lucia.equipoId(), lucia.participanteId(),
                "{\"nombre\":\"Pepe\"}")
                .andExpect(status().isConflict()).andExpect(content().json(error("INSCRIPCION_CERRADA")));
        api.eliminarParticipante(comp.getId(), lucia.equipoId(), lucia.participanteId())
                .andExpect(status().isConflict()).andExpect(content().json(error("INSCRIPCION_CERRADA")));
    }

    @Test
    void restablecerElPinDeLuciaSigueFuncionando() throws Exception {
        Lucia lucia = luciaDentro();

        api.restablecerPin(comp.getId(), lucia.equipoId(), lucia.participanteId())
                .andExpect(status().isOk()).andExpect(jsonPath("$.pinTemporal").isString());
    }

    @Test
    void eliminarLaInscripcionDeLuciaBorraSuCodigoYSuSesion() throws Exception {
        Lucia lucia = luciaDentro();

        api.eliminarEquipo(comp.getId(), lucia.equipoId()).andExpect(status().isNoContent());

        cliente.consultar(lucia.codigo()).andExpect(status().isNotFound())
                .andExpect(content().json(error("CODIGO_NO_VALIDO")));
        cliente.yo(lucia.token()).andExpect(status().isUnauthorized())
                .andExpect(content().json(error("SESION_NO_VALIDA")));
        assertThat(participantes.findById(lucia.participanteId())).isEmpty();
    }

    // --- parejas: nada cambia ---

    @Test
    void enParejasEditarYEliminarParticipanteSiguenFuncionandoYLaTallaDeEditarSeIgnora() throws Exception {
        datos.ponerModalidad(comp, 2);
        JsonNode a = alta("Rocainómanas", feminina);
        long equipoId = a.get("id").asLong();
        JsonNode e = leer(cliente.unirse(a.get("codigo").asText(), "Marta", "M", "8901")
                .andExpect(status().isCreated()));
        long marta = e.get("participante").get("participanteId").asLong();

        api.editarEquipo(comp.getId(), equipoId, "Rocainómanas B", masculina.getId(), "XL")
                .andExpect(status().isOk()).andExpect(jsonPath("$.nombre").value("Rocainómanas B"))
                .andExpect(jsonPath("$.participantes[0].nombre").value("Marta"))
                .andExpect(jsonPath("$.participantes[0].tallaCamiseta").value("M"));

        api.editarParticipante(comp.getId(), equipoId, marta,
                "{\"nombre\":\"Marta G.\",\"tallaCamiseta\":\"L\"}").andExpect(status().isOk());
        assertThat(participante(marta).getNombre()).isEqualTo("Marta G.");
        api.eliminarParticipante(comp.getId(), equipoId, marta).andExpect(status().isNoContent());
        assertThat(participantes.findById(marta)).isEmpty();
    }

    // --- listado (RF5) ---

    @Test
    void elListadoDeCompeticionesDicePersonasPorEquipoUno() throws Exception {
        api.enviar(HttpMethod.GET, "/api/competiciones", null)
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].personasPorEquipo").value(1));
    }
}
