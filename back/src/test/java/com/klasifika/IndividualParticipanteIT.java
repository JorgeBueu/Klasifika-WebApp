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

/**
 * Spec 004, modalidad individual desde el participante: RF10, RF12 y RF13 en el servidor. El
 * código es de una persona ("Lucía"): el nombre que escribe quien entra se ignora y las reglas de
 * la 002 (una plaza, PIN, sesión) siguen valiendo.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({LimpiezaFlywayTest.class, DatosPrueba.class})
class IndividualParticipanteIT {

    private static final ObjectMapper JSON = new ObjectMapper();

    @Autowired private MockMvc mvc;
    @Autowired private DatosPrueba datos;
    @Autowired private ParticipanteRepository participantes;

    private ClienteParticipante cliente;
    private Competicion comp;
    private Equipo lucia;
    private String codigo;

    @BeforeEach
    void preparar() {
        Organizacion org = datos.crearOrganizacion("bonobo");
        datos.crearUsuario(org, Rol.ORGANIZADOR, true, "clave");
        comp = datos.crearCompeticion(org, "Bloque de iniciación", LocalDate.of(2027, 6, 19));
        datos.ponerModalidad(comp, 1);
        Categoria feminina = datos.crearCategoria(comp, "Feminina");
        datos.ponerEstado(comp, EstadoCompeticion.INSCRIPCION_ABIERTA);
        codigo = datos.codigoUnico();
        lucia = datos.crearEquipoDirecto(comp, feminina, "Lucía", codigo);
        cliente = new ClienteParticipante(mvc);
    }

    private static String error(String codigo) {
        return "{\"codigos\":[\"" + codigo + "\"]}";
    }

    private static JsonNode leer(ResultActions r) throws Exception {
        return JSON.readTree(r.andReturn().getResponse().getContentAsString());
    }

    private List<Participante> delEquipo() {
        return participantes.findByEquipoIdOrderByFechaAltaAscIdAsc(lucia.getId());
    }

    @Test
    void laConsultaDiceQueEsIndividualYQueQuedaUnaPlaza() throws Exception {
        cliente.consultar(codigo).andExpect(status().isOk())
                .andExpect(jsonPath("$.personasPorEquipo").value(1))
                .andExpect(jsonPath("$.equipoNombre").value("Lucía"))
                .andExpect(jsonPath("$.plazasLibres").value(1));
    }

    @Test
    void unirseIgnoraElNombreEscritoYUsaElDeLaInscripcion() throws Exception {
        cliente.unirse(codigo, "Pepe", "M", "4827").andExpect(status().isCreated())
                .andExpect(jsonPath("$.participante.nombre").value("Lucía"))
                .andExpect(jsonPath("$.participante.tallaCamiseta").value("M"))
                .andExpect(jsonPath("$.participante.personasPorEquipo").value(1));
        assertThat(delEquipo()).extracting(Participante::getNombre).containsExactly("Lucía");
        assertThat(delEquipo().get(0).getTallaCamiseta()).isEqualTo(TallaCamiseta.M);
    }

    @Test
    void unirseSinNombreOConNombreVacioTambienFunciona() throws Exception {
        cliente.unirse(codigo, null, "M", "4827").andExpect(status().isCreated())
                .andExpect(jsonPath("$.participante.nombre").value("Lucía"));
    }

    @Test
    void unirseConNombreVacioEsValido() throws Exception {
        // el nombre no se mira en individual: "" no da NOMBRE_PARTICIPANTE_VACIO
        cliente.unirse(codigo, "", "S", "4827").andExpect(status().isCreated())
                .andExpect(jsonPath("$.participante.nombre").value("Lucía"));
    }

    @Test
    void unSegundoUnirseConSuCodigoEsEquipoCompleto() throws Exception {
        cliente.unirse(codigo, null, "M", "4827").andExpect(status().isCreated());

        cliente.unirse(codigo, null, null, "8901").andExpect(status().isConflict())
                .andExpect(content().json(error("EQUIPO_COMPLETO")));
        cliente.unirse(codigo, "Pepe", null, "8901").andExpect(status().isConflict())
                .andExpect(content().json(error("EQUIPO_COMPLETO")));
        assertThat(delEquipo()).hasSize(1);
    }

    @Test
    void xaEstouConSuIdYPinAbreSesion() throws Exception {
        JsonNode e = leer(cliente.unirse(codigo, null, "M", "4827").andExpect(status().isCreated()));
        long id = e.get("participante").get("participanteId").asLong();

        cliente.xaEstou(codigo, id, "4827").andExpect(status().isOk())
                .andExpect(jsonPath("$.tokenSesion").isString())
                .andExpect(jsonPath("$.participante.nombre").value("Lucía"))
                .andExpect(jsonPath("$.participante.personasPorEquipo").value(1));
    }

    @Test
    void corregirYoConOtroNombreSoloCambiaLaTalla() throws Exception {
        JsonNode e = leer(cliente.unirse(codigo, null, "M", "4827").andExpect(status().isCreated()));
        String token = e.get("tokenSesion").asText();

        cliente.corregirYo(token, "{\"nombre\":\"Pepe\",\"tallaCamiseta\":\"S\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").value("Lucía"))
                .andExpect(jsonPath("$.tallaCamiseta").value("S"))
                .andExpect(jsonPath("$.personasPorEquipo").value(1));

        Participante p = delEquipo().get(0);
        assertThat(p.getNombre()).isEqualTo("Lucía");
        assertThat(p.getTallaCamiseta()).isEqualTo(TallaCamiseta.S);
    }

    @Test
    void corregirYoConNombreVacioYTallaVaciaDejaSinTalla() throws Exception {
        JsonNode e = leer(cliente.unirse(codigo, null, "M", "4827").andExpect(status().isCreated()));
        String token = e.get("tokenSesion").asText();

        cliente.corregirYo(token, "{\"nombre\":\"\",\"tallaCamiseta\":\"\"}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.nombre").value("Lucía"));

        assertThat(delEquipo().get(0).getTallaCamiseta()).isNull();
    }

    @Test
    void laBienvenidaTraePersonasPorEquipoUno() throws Exception {
        JsonNode e = leer(cliente.unirse(codigo, null, "M", "4827").andExpect(status().isCreated()));

        cliente.yo(e.get("tokenSesion").asText()).andExpect(status().isOk())
                .andExpect(jsonPath("$.personasPorEquipo").value(1));
    }
}
