package com.klasifika;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.klasifika.config.LimpiezaFlywayTest;
import com.klasifika.entity.Categoria;
import com.klasifika.entity.Competicion;
import com.klasifika.entity.Equipo;
import com.klasifika.entity.EstadoCompeticion;
import com.klasifika.entity.Organizacion;
import com.klasifika.entity.Participante;
import com.klasifika.entity.TallaCamiseta;
import com.klasifika.repository.ParticipanteRepository;
import java.time.LocalDate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

/** RF30 y RF34: el participante corrige su nombre y su talla. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({LimpiezaFlywayTest.class, DatosPrueba.class})
class EdicionParticipanteIT {

    private static final ObjectMapper JSON = new ObjectMapper();

    @Autowired private MockMvc mvc;
    @Autowired private DatosPrueba datos;
    @Autowired private ParticipanteRepository participantes;

    private Competicion comp;
    private Equipo equipo;
    private ClienteParticipante cliente;
    private String tokenLucia;

    @BeforeEach
    void preparar() throws Exception {
        Organizacion org = datos.crearOrganizacion("bonobo");
        comp = datos.crearCompeticion(org, "San Granito 2027", LocalDate.of(2027, 6, 19));
        Categoria mixta = datos.crearCategoria(comp, "Mixta");
        datos.ponerEstado(comp, EstadoCompeticion.INSCRIPCION_ABIERTA);
        String codigo = datos.codigoUnico();
        equipo = datos.crearEquipoDirecto(comp, mixta, "Rocainómanas", codigo);
        cliente = new ClienteParticipante(mvc);
        tokenLucia = JSON.readTree(cliente.unirse(codigo, "Lucía", "M", "4827")
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString())
                .get("tokenSesion").asText();
        cliente.unirse(codigo, "Marta", null, "8901").andExpect(status().isCreated());
    }

    private static String error(String codigo) {
        return "{\"codigos\":[\"" + codigo + "\"]}";
    }

    private static String cuerpo(String nombre, String talla) {
        return JSON.createObjectNode().put("nombre", nombre).put("tallaCamiseta", talla).toString();
    }

    private Participante lucia() {
        return participantes.findByEquipoIdOrderByFechaAltaAscIdAsc(equipo.getId()).get(0);
    }

    @Test
    void luciaCambiaSuTallaDeMAYSuNombreAUnoNuevo() throws Exception {
        cliente.corregirYo(tokenLucia, cuerpo("Lucía R.", "S")).andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").value("Lucía R."))
                .andExpect(jsonPath("$.tallaCamiseta").value("S"))
                .andExpect(jsonPath("$.edicionPermitida").value(true))
                .andExpect(jsonPath("$.integrantes[0].nombre").value("Lucía R."));

        assertThat(lucia().getNombre()).isEqualTo("Lucía R.");
        assertThat(lucia().getTallaCamiseta()).isEqualTo(TallaCamiseta.S);
        cliente.yo(tokenLucia).andExpect(jsonPath("$.nombre").value("Lucía R."));
    }

    @Test
    void corregirNoCambiaElPinNiLaSesion() throws Exception {
        String hashAntes = lucia().getHashPin();
        String sesionAntes = lucia().getHashTokenSesion();

        cliente.corregirYo(tokenLucia, cuerpo("Lucía R.", "S")).andExpect(status().isOk());

        assertThat(lucia().getHashPin()).isEqualTo(hashAntes);
        assertThat(lucia().getHashTokenSesion()).isEqualTo(sesionAntes);
        cliente.yo(tokenLucia).andExpect(status().isOk());
    }

    @Test
    void elNombreDeOtroParticipanteDelEquipoSinMayusculasEsDuplicado() throws Exception {
        cliente.corregirYo(tokenLucia, cuerpo("marta", "M")).andExpect(status().isConflict())
                .andExpect(content().json(error("NOMBRE_PARTICIPANTE_DUPLICADO")));
        assertThat(lucia().getNombre()).isEqualTo("Lucía");
    }

    @Test
    void conservarOCambiarSoloLasMayusculasDelPropioNombreNoEsDuplicado() throws Exception {
        cliente.corregirYo(tokenLucia, cuerpo("Lucía", "M")).andExpect(status().isOk());
        cliente.corregirYo(tokenLucia, cuerpo("LUCÍA", "M")).andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").value("LUCÍA"));
    }

    @Test
    void dejarLaTallaVaciaEstaPermitido() throws Exception {
        cliente.corregirYo(tokenLucia, cuerpo("Lucía", null)).andExpect(status().isOk())
                .andExpect(jsonPath("$.tallaCamiseta").doesNotExist());
        assertThat(lucia().getTallaCamiseta()).isNull();

        cliente.corregirYo(tokenLucia, cuerpo("Lucía", "L")).andExpect(status().isOk());
        cliente.corregirYo(tokenLucia, cuerpo("Lucía", "")).andExpect(status().isOk());
        assertThat(lucia().getTallaCamiseta()).isNull();
    }

    @Test
    void validaElNombreYLaTalla() throws Exception {
        cliente.corregirYo(tokenLucia, cuerpo("   ", "M")).andExpect(status().isBadRequest())
                .andExpect(content().json(error("NOMBRE_PARTICIPANTE_VACIO")));
        cliente.corregirYo(tokenLucia, cuerpo("L".repeat(51), "M")).andExpect(status().isBadRequest())
                .andExpect(content().json(error("NOMBRE_PARTICIPANTE_DEMASIADO_LARGO")));
        cliente.corregirYo(tokenLucia, cuerpo("Lucía", "XXXL")).andExpect(status().isBadRequest())
                .andExpect(content().json(error("TALLA_INVALIDA")));
        cliente.corregirYo(tokenLucia, cuerpo("Lucía", "m")).andExpect(status().isBadRequest())
                .andExpect(content().json(error("TALLA_INVALIDA")));
        assertThat(lucia().getNombre()).isEqualTo("Lucía");
        assertThat(lucia().getTallaCamiseta()).isEqualTo(TallaCamiseta.M);
    }

    @Test
    void enEnCursoNoSePuedeEditarYLosDatosSonDeSoloLectura() throws Exception {
        datos.ponerEstado(comp, EstadoCompeticion.EN_CURSO);

        cliente.corregirYo(tokenLucia, cuerpo("Lucía R.", "S")).andExpect(status().isConflict())
                .andExpect(content().json(error("EDICION_PARTICIPANTE_CERRADA")));
        assertThat(lucia().getNombre()).isEqualTo("Lucía");
        cliente.yo(tokenLucia).andExpect(status().isOk())
                .andExpect(jsonPath("$.edicionPermitida").value(false))
                .andExpect(jsonPath("$.estadoCompeticion").value("EN_CURSO"));
    }

    @Test
    void enFinalizadaLaSesionYaNoVale() throws Exception {
        datos.ponerEstado(comp, EstadoCompeticion.FINALIZADA);

        cliente.corregirYo(tokenLucia, cuerpo("Lucía R.", "S")).andExpect(status().isUnauthorized())
                .andExpect(content().json(error("SESION_FINALIZADA")));
        assertThat(lucia().getNombre()).isEqualTo("Lucía");
    }

    @Test
    void unaSesionSustituidaNoPuedeEditar() throws Exception {
        // otro móvil ha abierto una sesión nueva: el resumen guardado ya no es el de este token
        Participante p = lucia();
        p.abrirSesion("f".repeat(64));
        participantes.saveAndFlush(p);

        cliente.corregirYo(tokenLucia, cuerpo("Lucía R.", "S")).andExpect(status().isUnauthorized())
                .andExpect(content().json(error("SESION_NO_VALIDA")));
    }

    @Test
    void sinSesionNoSeEditaNada() throws Exception {
        cliente.corregirYo(null, cuerpo("Lucía R.", "S")).andExpect(status().isUnauthorized())
                .andExpect(content().json(error("SESION_NO_VALIDA")));
    }

    // --- orden de RF34 en las operaciones del participante ---

    @Test
    void siFallanVariasCondicionesSaleSoloLaPrimeraDelOrden() throws Exception {
        // SESION_NO_VALIDA antes que cualquier validación
        cliente.corregirYo("A".repeat(43), cuerpo("", "XXXL")).andExpect(status().isUnauthorized())
                .andExpect(content().json(error("SESION_NO_VALIDA")));

        // nombre vacío + talla mala -> NOMBRE_PARTICIPANTE_VACIO
        cliente.corregirYo(tokenLucia, cuerpo("", "XXXL")).andExpect(status().isBadRequest())
                .andExpect(content().json(error("NOMBRE_PARTICIPANTE_VACIO")));
        // talla mala + nombre duplicado -> TALLA_INVALIDA
        cliente.corregirYo(tokenLucia, cuerpo("Marta", "XXXL")).andExpect(status().isBadRequest())
                .andExpect(content().json(error("TALLA_INVALIDA")));

        // EN_CURSO + datos malos -> EDICION_PARTICIPANTE_CERRADA
        datos.ponerEstado(comp, EstadoCompeticion.EN_CURSO);
        cliente.corregirYo(tokenLucia, cuerpo("", "XXXL")).andExpect(status().isConflict())
                .andExpect(content().json(error("EDICION_PARTICIPANTE_CERRADA")));

        // FINALIZADA + datos malos -> SESION_FINALIZADA
        datos.ponerEstado(comp, EstadoCompeticion.FINALIZADA);
        cliente.corregirYo(tokenLucia, cuerpo("", "XXXL")).andExpect(status().isUnauthorized())
                .andExpect(content().json(error("SESION_FINALIZADA")));
    }
}
