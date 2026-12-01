package com.klasifika;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.klasifika.config.LimpiezaFlywayTest;
import com.klasifika.entity.Categoria;
import com.klasifika.entity.Competicion;
import com.klasifika.entity.Equipo;
import com.klasifika.entity.EstadoCompeticion;
import com.klasifika.entity.Organizacion;
import com.klasifika.entity.Rol;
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

/** RF24 y RF25: qué cambios de la configuración impiden los equipos ya inscritos. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({LimpiezaFlywayTest.class, DatosPrueba.class})
class EfectoInscripcionIT {

    @Autowired private MockMvc mvc;
    @Autowired private DatosPrueba datos;

    private Organizacion org;
    private ClienteApi api;
    private Competicion comp;
    private Categoria mixta;

    @BeforeEach
    void preparar() {
        org = datos.crearOrganizacion("bonobo");
        api = new ClienteApi(mvc, datos.token(datos.crearUsuario(org, Rol.ORGANIZADOR, true, "clave")));
        comp = datos.crearCompeticion(org, "San Granito 2027", LocalDate.of(2027, 6, 19));
        mixta = datos.crearCategoria(comp, "Mixta");
        datos.ponerEstado(comp, EstadoCompeticion.INSCRIPCION_ABIERTA);
    }

    private static String error(String codigo) {
        return "{\"codigos\":[\"" + codigo + "\"]}";
    }

    private ResultActions borrarCategoria(Categoria c) throws Exception {
        return api.enviar(HttpMethod.DELETE,
                "/api/competiciones/" + comp.getId() + "/categorias/" + c.getId(), null);
    }

    private ResultActions renombrarCategoria(Categoria c, String nombre) throws Exception {
        return api.enviar(HttpMethod.PUT, "/api/competiciones/" + comp.getId() + "/categorias/" + c.getId(),
                "{\"nombre\":\"" + nombre + "\"}");
    }

    private ResultActions cambiarModalidad(int personas) throws Exception {
        // guardado único (RF11): todos los datos de la competición, la modalidad nueva y la versión actual
        return api.gardarEdicion(comp.getId(), ClienteApi.config(comp.getNombre(),
                comp.getFechaEvento().toString(), personas, 0, 0, ClienteApi.puntosCompletos(null),
                api.version(comp.getId())));
    }

    private Equipo equipo(String nombre, String codigo) {
        return datos.crearEquipoDirecto(comp, mixta, nombre, codigo);
    }

    // --- RF24 ---

    @Test
    void borrarUnaCategoriaConEquiposEsCategoriaConEquipos() throws Exception {
        api.crearEquipo(comp.getId(), "Rocainómanas", mixta.getId()).andExpect(status().isCreated());

        borrarCategoria(mixta).andExpect(status().isConflict())
                .andExpect(content().json(error("CATEGORIA_CON_EQUIPOS")));
    }

    @Test
    void borrarUnaCategoriaSinEquiposSigueFuncionando() throws Exception {
        Categoria masculina = datos.crearCategoria(comp, "Masculina");
        api.crearEquipo(comp.getId(), "Rocainómanas", mixta.getId()).andExpect(status().isCreated());

        borrarCategoria(masculina).andExpect(status().isNoContent());
    }

    @Test
    void renombrarUnaCategoriaConEquiposEstaPermitido() throws Exception {
        api.crearEquipo(comp.getId(), "Rocainómanas", mixta.getId()).andExpect(status().isCreated());

        renombrarCategoria(mixta, "Open").andExpect(status().isOk());
    }

    @Test
    void enEnCursoElBorradoDaConfiguracionBloqueadaYNoCategoriaConEquipos() throws Exception {
        api.crearEquipo(comp.getId(), "Rocainómanas", mixta.getId()).andExpect(status().isCreated());
        datos.ponerEstado(comp, EstadoCompeticion.EN_CURSO);

        borrarCategoria(mixta).andExpect(status().isConflict())
                .andExpect(content().json(error("CONFIGURACION_BLOQUEADA")));
    }

    // --- RF25 ---

    @Test
    void pasarAIndividualConUnEquipoDeDosEsModalidadConEquipos() throws Exception {
        Equipo e = equipo("Rocainómanas", datos.codigoUnico());
        datos.crearParticipanteDirecto(e, "Lucía", "4827");
        datos.crearParticipanteDirecto(e, "Marta", "8901");

        cambiarModalidad(1).andExpect(status().isConflict())
                .andExpect(content().json(error("MODALIDAD_CON_EQUIPOS")));
    }

    @Test
    void volverAParejasEstaPermitido() throws Exception {
        cambiarModalidad(1).andExpect(status().isOk());
        cambiarModalidad(2).andExpect(status().isOk());
    }

}
