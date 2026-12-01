package com.klasifika;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.klasifika.config.LimpiezaFlywayTest;
import com.klasifika.entity.Categoria;
import com.klasifika.entity.Competicion;
import com.klasifika.entity.Equipo;
import com.klasifika.entity.EstadoCompeticion;
import com.klasifika.entity.Organizacion;
import com.klasifika.entity.Rol;
import com.klasifika.repository.EquipoRepository;
import com.klasifika.service.GeneradorCodigoEquipo;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/** RF7 y RF41: colisión de códigos y "Cambiar código", con el generador sustituido por un mock. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({LimpiezaFlywayTest.class, DatosPrueba.class})
class CodigoEquipoIT {

    @Autowired private MockMvc mvc;
    @Autowired private DatosPrueba datos;
    @Autowired private EquipoRepository equipos;
    @MockitoBean private GeneradorCodigoEquipo generador;

    private Organizacion org;
    private ClienteApi api;
    private Competicion comp;
    private Categoria mixta;
    private String primero;
    private String segundo;

    @BeforeEach
    void preparar() {
        primero = datos.codigoUnico();
        segundo = datos.codigoUnico();
        org = datos.crearOrganizacion("bonobo");
        api = new ClienteApi(mvc, datos.token(datos.crearUsuario(org, Rol.ORGANIZADOR, true, "clave")));
        comp = datos.crearCompeticion(org, "San Granito 2027", LocalDate.of(2027, 6, 19));
        mixta = datos.crearCategoria(comp, "Mixta");
        datos.ponerEstado(comp, EstadoCompeticion.INSCRIPCION_ABIERTA);
    }

    private static String error(String codigo) {
        return "{\"codigos\":[\"" + codigo + "\"]}";
    }

    @Test
    void siElGeneradorRepiteUnCodigoDeOtraCompeticionElAltaUsaElSiguienteSinError() throws Exception {
        Competicion otra = datos.crearCompeticion(org, "Copa", LocalDate.of(2027, 7, 1));
        Categoria catOtra = datos.crearCategoria(otra, "Mixta");
        datos.crearEquipoDirecto(otra, catOtra, "Croquis", primero);
        when(generador.nuevo()).thenReturn(primero, segundo);

        api.crearEquipo(comp.getId(), "Rocainómanas", mixta.getId())
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.codigo").value(segundo));

        assertThat(equipos.existsByCodigo(segundo)).isTrue();
    }

    @Test
    void cambiarCodigoDejaUnoNuevoYElAnteriorYaNoEstaEnLaBaseDeDatos() throws Exception {
        when(generador.nuevo()).thenReturn(primero, segundo);
        long id = alta("Rocainómanas");
        assertThat(equipos.existsByCodigo(primero)).isTrue();

        api.cambiarCodigo(comp.getId(), id).andExpect(status().isOk())
                .andExpect(jsonPath("$.codigo").value(segundo));

        assertThat(equipos.existsByCodigo(primero)).isFalse();
        assertThat(equipos.findById(id).orElseThrow().getCodigo()).isEqualTo(segundo);
        api.equipos(comp.getId()).andExpect(jsonPath("$.equipos[0].codigo").value(segundo));
    }

    @Test
    void cambiarCodigoNoTocaElNombreNiLaCategoria() throws Exception {
        when(generador.nuevo()).thenReturn(primero, segundo);
        long id = alta("Rocainómanas");

        api.cambiarCodigo(comp.getId(), id).andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").value("Rocainómanas"))
                .andExpect(jsonPath("$.categoriaNombre").value("Mixta"));
    }

    @Test
    void enBorradorYFinalizadaCambiarCodigoDaInscripcionCerrada() throws Exception {
        when(generador.nuevo()).thenReturn(primero, segundo);
        long id = alta("Rocainómanas");

        for (EstadoCompeticion estado : List.of(EstadoCompeticion.BORRADOR, EstadoCompeticion.FINALIZADA)) {
            datos.ponerEstado(comp, estado);
            api.cambiarCodigo(comp.getId(), id).andExpect(status().isConflict())
                    .andExpect(content().json(error("INSCRIPCION_CERRADA")));
        }
        assertThat(equipos.findById(id).orElseThrow().getCodigo()).isEqualTo(primero);
    }

    @Test
    void unEquipoDeOtraCompeticionEsEquipoNoEncontrado() throws Exception {
        Competicion otra = datos.crearCompeticion(org, "Copa", LocalDate.of(2027, 7, 1));
        Categoria catOtra = datos.crearCategoria(otra, "Mixta");
        Equipo ajeno = datos.crearEquipoDirecto(otra, catOtra, "Croquis", primero);

        api.cambiarCodigo(comp.getId(), ajeno.getId()).andExpect(status().isNotFound())
                .andExpect(content().json(error("EQUIPO_NO_ENCONTRADO")));
        assertThat(equipos.findById(ajeno.getId()).orElseThrow().getCodigo()).isEqualTo(primero);
    }

    private long alta(String nombre) throws Exception {
        String cuerpo = api.crearEquipo(comp.getId(), nombre, mixta.getId()).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return new com.fasterxml.jackson.databind.ObjectMapper().readTree(cuerpo).get("id").asLong();
    }
}
