package com.klasifika;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.klasifika.config.LimpiezaFlywayTest;
import com.klasifika.entity.Categoria;
import com.klasifika.entity.Competicion;
import com.klasifika.entity.Organizacion;
import com.klasifika.entity.Rol;
import com.klasifika.entity.Equipo;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

/** RF14 y RF15 en el listado: solo las de mi organización, de la más reciente a la más antigua. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({LimpiezaFlywayTest.class, DatosPrueba.class})
class ListadoCompeticionesIT {

    @Autowired private MockMvc mvc;
    @Autowired private DatosPrueba datos;

    private Equipo equipo(Competicion c, Categoria cat, String nombre) {
        return datos.crearEquipoDirecto(c, cat, nombre, datos.codigoUnico());
    }

    @Test
    void soloListaLasDeLaOrganizacionDelTokenOrdenadasPorFechaDescendente() throws Exception {
        Organizacion bonobo = datos.crearOrganizacion("bonobo");
        Organizacion otra = datos.crearOrganizacion("otra");
        Competicion vieja = datos.crearCompeticion(bonobo, "San Granito 2026", LocalDate.of(2026, 6, 20));
        Competicion nueva = datos.crearCompeticion(bonobo, "San Granito 2027", LocalDate.of(2027, 6, 19));
        Competicion media = datos.crearCompeticion(bonobo, "Copa de invierno", LocalDate.of(2026, 12, 5));
        datos.crearCompeticion(otra, "Competición ajena", LocalDate.of(2030, 1, 1));
        String token = datos.token(datos.crearUsuario(bonobo, Rol.ORGANIZADOR, true, "clave"));

        mvc.perform(get("/api/competiciones").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[0].id").value(nueva.getId()))
                .andExpect(jsonPath("$[1].id").value(media.getId()))
                .andExpect(jsonPath("$[2].id").value(vieja.getId()))
                .andExpect(jsonPath("$[0].nombre").value(nueva.getNombre()))
                .andExpect(jsonPath("$[0].fechaEvento").value("2027-06-19"))
                .andExpect(jsonPath("$[0].estado").value("BORRADOR"))
                .andExpect(jsonPath("$[0].personasPorEquipo").value(2));
    }

    @Test
    void cadaFilaDicePersonasPorEquipoDeSuModalidad() throws Exception {
        Organizacion org = datos.crearOrganizacion("bonobo");
        Competicion parejas = datos.crearCompeticion(org, "San Granito 2027", LocalDate.of(2027, 6, 19));
        Competicion individual = datos.crearCompeticion(org, "Bloque de iniciación", LocalDate.of(2027, 1, 5));
        datos.ponerModalidad(individual, 1);
        String token = datos.token(datos.crearUsuario(org, Rol.ORGANIZADOR, true, "clave"));

        mvc.perform(get("/api/competiciones").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(jsonPath("$[0].id").value(parejas.getId()))
                .andExpect(jsonPath("$[0].personasPorEquipo").value(2))
                .andExpect(jsonPath("$[1].id").value(individual.getId()))
                .andExpect(jsonPath("$[1].personasPorEquipo").value(1));
    }

    @Test
    void unaOrganizacionSinCompeticionesRecibeUnaListaVacia() throws Exception {
        Organizacion org = datos.crearOrganizacion("vacia");
        String token = datos.token(datos.crearUsuario(org, Rol.ORGANIZADOR, true, "clave"));

        mvc.perform(get("/api/competiciones").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    // --- Cifras para el diálogo de eliminar (RF3, PQ3-a) ---

    @Test
    void unaCompeticionSinEquiposTieneCeroEquiposYCeroParticipantes() throws Exception {
        Organizacion org = datos.crearOrganizacion("bonobo");
        datos.crearCompeticion(org, "Proba Bonobo", DatosPrueba.fechaFutura());
        String token = datos.token(datos.crearUsuario(org, Rol.ORGANIZADOR, true, "clave"));

        mvc.perform(get("/api/competiciones").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].totalEquipos").value(0))
                .andExpect(jsonPath("$[0].totalParticipantes").value(0));
    }

    @Test
    void croquisConUnaPersonaYRocainomanasConDosDanDosEquiposYTresParticipantes() throws Exception {
        Organizacion org = datos.crearOrganizacion("bonobo");
        Competicion comp = datos.crearCompeticion(org, "Proba Bonobo", DatosPrueba.fechaFutura());
        Categoria mixta = datos.crearCategoria(comp, "Mixta");
        Equipo croquis = equipo(comp, mixta, "Croquis");
        Equipo rocainomanas = equipo(comp, mixta, "Rocainómanas");
        datos.crearParticipanteDirecto(croquis, "Lucía", "4827");
        datos.crearParticipanteDirecto(rocainomanas, "Marta", "8901");
        datos.crearParticipanteDirecto(rocainomanas, "Noa", "3718");
        String token = datos.token(datos.crearUsuario(org, Rol.ORGANIZADOR, true, "clave"));

        mvc.perform(get("/api/competiciones").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].totalEquipos").value(2))
                .andExpect(jsonPath("$[0].totalParticipantes").value(3));
    }

    @Test
    void unEquipoSinParticipantesCuentaComoEquipoPeroNoSumaParticipantes() throws Exception {
        Organizacion org = datos.crearOrganizacion("bonobo");
        Competicion comp = datos.crearCompeticion(org, "Proba Bonobo", DatosPrueba.fechaFutura());
        equipo(comp, datos.crearCategoria(comp, "Mixta"), "Croquis");
        String token = datos.token(datos.crearUsuario(org, Rol.ORGANIZADOR, true, "clave"));

        mvc.perform(get("/api/competiciones").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(jsonPath("$[0].totalEquipos").value(1))
                .andExpect(jsonPath("$[0].totalParticipantes").value(0));
    }

    @Test
    void lasCifrasDeCadaCompeticionYDeOtraOrganizacionNoSeMezclan() throws Exception {
        Organizacion bonobo = datos.crearOrganizacion("bonobo");
        Organizacion otra = datos.crearOrganizacion("otra");
        Competicion grande = datos.crearCompeticion(bonobo, "Proba Bonobo", LocalDate.of(2090, 6, 19));
        Competicion chica = datos.crearCompeticion(bonobo, "Copa de invierno", LocalDate.of(2090, 1, 5));
        Competicion ajena = datos.crearCompeticion(otra, "Competición ajena", LocalDate.of(2090, 3, 1));
        Categoria mixta = datos.crearCategoria(grande, "Mixta");
        Equipo croquis = equipo(grande, mixta, "Croquis");
        datos.crearParticipanteDirecto(croquis, "Lucía", "4827");
        datos.crearParticipanteDirecto(croquis, "Marta", "8901");
        Equipo pesDeGato = equipo(chica, datos.crearCategoria(chica, "Mixta"), "Pés de Gato");
        datos.crearParticipanteDirecto(pesDeGato, "Noa", "3718");
        Equipo ajeno = equipo(ajena, datos.crearCategoria(ajena, "Mixta"), "Ajenos");
        datos.crearParticipanteDirecto(ajeno, "Ana", "1234");
        datos.crearParticipanteDirecto(ajeno, "Eva", "5678");
        String token = datos.token(datos.crearUsuario(bonobo, Rol.ORGANIZADOR, true, "clave"));

        // orden por fecha descendente: "Proba Bonobo" (junio) y después "Copa de invierno" (enero)
        mvc.perform(get("/api/competiciones").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].id").value(grande.getId()))
                .andExpect(jsonPath("$[0].totalEquipos").value(1))
                .andExpect(jsonPath("$[0].totalParticipantes").value(2))
                .andExpect(jsonPath("$[1].id").value(chica.getId()))
                .andExpect(jsonPath("$[1].totalEquipos").value(1))
                .andExpect(jsonPath("$[1].totalParticipantes").value(1));
    }
}
