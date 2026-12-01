package com.klasifika;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.klasifika.config.LimpiezaFlywayTest;
import com.klasifika.entity.Organizacion;
import com.klasifika.entity.Rol;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpMethod;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

/** RF18 a RF21: secuencia de estados, requisitos para empezar y fechas de inicio y fin. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({LimpiezaFlywayTest.class, DatosPrueba.class})
class EstadosIT {

    private static final String TRANSICION = "{\"codigos\":[\"TRANSICION_NO_PERMITIDA\"]}";

    @Autowired private MockMvc mvc;
    @Autowired private DatosPrueba datos;
    @Autowired private JdbcTemplate jdbc;

    private ClienteApi api;
    private long id;

    @BeforeEach
    void preparar() throws Exception {
        Organizacion org = datos.crearOrganizacion("bonobo");
        api = new ClienteApi(mvc, datos.token(datos.crearUsuario(org, Rol.ORGANIZADOR, true, "clave")));
        id = api.crearCompeticion("San Granito 2027");
    }

    /** Estado guardado en la base de datos. */
    private String estadoGuardado() {
        return jdbc.queryForObject("select estado from competicion where id = ?", String.class, id);
    }

    /**
     * Deja la competición en INSCRIPCION_ABIERTA con una categoría y las pruebas indicadas, con
     * "Abrir inscricións" (único camino desde BORRADOR, RF21). {@code puntos} es un objeto con
     * solo algunos niveles (el resto va a 0) o null (todos a 0).
     */
    private void inscripcionAbierta(int bloques, int vias, String puntos) throws Exception {
        api.categoria(id, "Mixta").andExpect(status().isCreated());
        api.abrirInscripcionCon(id, bloques, vias, puntos).andExpect(status().isOk());
    }

    /**
     * INSCRIPCION_ABIERTA sin categorías: por la API ya no se puede abrir así (RF1), se abre con
     * una y se borra por base de datos (solo para preparar el caso).
     */
    private void abiertaSinCategorias(int bloques, int vias, String puntos) throws Exception {
        inscripcionAbierta(bloques, vias, puntos);
        jdbc.update("delete from categoria where competicion_id = ?", id);
    }

    // --- Secuencia y transiciones ---

    @Test
    void laSecuenciaCompletaAvanzaYRegistraLasFechas() throws Exception {
        inscripcionAbierta(16, 10, ClienteApi.PUNTOS_SAN_GRANITO_MAPA);
        assertThat(jdbc.queryForObject("select fecha_inicio from competicion where id = ?",
                Object.class, id)).isNull();

        // Sin restricción de fecha: el evento es en 2027 y se empieza hoy
        api.estado(id, "EN_CURSO").andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("EN_CURSO"))
                .andExpect(jsonPath("$.fechaInicio").isNotEmpty())
                .andExpect(jsonPath("$.fechaFin").isEmpty());

        api.estado(id, "FINALIZADA").andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("FINALIZADA"))
                .andExpect(jsonPath("$.fechaInicio").isNotEmpty())
                .andExpect(jsonPath("$.fechaFin").isNotEmpty());
        assertThat(estadoGuardado()).isEqualTo("FINALIZADA");
    }

    @Test
    void abrirLaInscripcionNoExigeNadaDeLaConfiguracion() throws Exception {
        // 0 bloques, 0 vías y puntos a 0 (solo hace falta una categoría, RF1 de la 004; el apoyo crea "Mixta")
        api.abrirInscripcionCon(id, 0, 0, null).andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("INSCRIPCION_ABIERTA"));
    }

    @Test
    void elCambioDeEstadoSimpleNoAbreLaInscripcion() throws Exception {
        api.estado(id, "INSCRIPCION_ABIERTA").andExpect(status().isConflict())
                .andExpect(content().json(TRANSICION));
        assertThat(estadoGuardado()).isEqualTo("BORRADOR");
    }

    @Test
    void saltarseUnEstadoSeRechaza() throws Exception {
        api.estado(id, "EN_CURSO").andExpect(status().isConflict())
                .andExpect(content().json(TRANSICION));
        api.estado(id, "FINALIZADA").andExpect(status().isConflict())
                .andExpect(content().json(TRANSICION));
        assertThat(estadoGuardado()).isEqualTo("BORRADOR");
    }

    @Test
    void retrocederOQuedarseEnElMismoEstadoSeRechaza() throws Exception {
        api.estado(id, "BORRADOR").andExpect(status().isConflict())
                .andExpect(content().json(TRANSICION));

        inscripcionAbierta(1, 0, "{\"BLOQUE_INTENTO_1\":10}");
        api.estado(id, "BORRADOR").andExpect(status().isConflict())
                .andExpect(content().json(TRANSICION));
        api.estado(id, "INSCRIPCION_ABIERTA").andExpect(status().isConflict())
                .andExpect(content().json(TRANSICION));

        api.estado(id, "EN_CURSO").andExpect(status().isOk());
        api.estado(id, "INSCRIPCION_ABIERTA").andExpect(status().isConflict())
                .andExpect(content().json(TRANSICION));

        api.estado(id, "FINALIZADA").andExpect(status().isOk());
        for (String destino : new String[] {"BORRADOR", "INSCRIPCION_ABIERTA", "EN_CURSO", "FINALIZADA"}) {
            api.estado(id, destino).andExpect(status().isConflict())
                    .andExpect(content().json(TRANSICION));
        }
        assertThat(estadoGuardado()).isEqualTo("FINALIZADA");
    }

    @Test
    void unEstadoDesconocidoONuloSeRechazaComoTransicion() throws Exception {
        api.estado(id, "INVENTADO").andExpect(status().isConflict())
                .andExpect(content().json(TRANSICION));
        api.enviar(HttpMethod.POST, "/api/competiciones/" + id + "/estado", "{}")
                .andExpect(status().isConflict()).andExpect(content().json(TRANSICION));
    }

    @Test
    void otraOrganizacionRecibe404() throws Exception {
        Organizacion otra = datos.crearOrganizacion("otra");
        ClienteApi ajeno = new ClienteApi(mvc,
                datos.token(datos.crearUsuario(otra, Rol.ORGANIZADOR, true, "clave")));
        ajeno.estado(id, "INSCRIPCION_ABIERTA").andExpect(status().isNotFound())
                .andExpect(content().json("{\"codigos\":[\"COMPETICION_NO_ENCONTRADA\"]}"));
        assertThat(estadoGuardado()).isEqualTo("BORRADOR");
    }

    // --- Requisitos para pasar a EN_CURSO (RF20) ---

    @Test
    void sinCategoriasNiPruebasDaLosDosCodigosAlaVez() throws Exception {
        abiertaSinCategorias(0, 0, null);
        api.estado(id, "EN_CURSO").andExpect(status().isConflict())
                .andExpect(content().json("{\"codigos\":[\"SIN_CATEGORIAS\",\"SIN_PRUEBAS\"]}", true));
        assertThat(estadoGuardado()).isEqualTo("INSCRIPCION_ABIERTA");
    }

    @Test
    void conPruebasPeroTodoACeroDaPuntosACeroDeBloqueYDeVia() throws Exception {
        inscripcionAbierta(16, 10, null);
        api.estado(id, "EN_CURSO").andExpect(status().isConflict())
                .andExpect(content().json(
                        "{\"codigos\":[\"PUNTOS_A_CERO_BLOQUE\",\"PUNTOS_A_CERO_VIA\"]}", true));
        assertThat(estadoGuardado()).isEqualTo("INSCRIPCION_ABIERTA");
    }

    @Test
    void soloFallanLosBloquesSiLasViasTienenPuntos() throws Exception {
        inscripcionAbierta(16, 10, "{\"VIA_ZONA_1\":5}");
        api.estado(id, "EN_CURSO").andExpect(status().isConflict())
                .andExpect(content().json("{\"codigos\":[\"PUNTOS_A_CERO_BLOQUE\"]}", true));
    }

    @Test
    void sinCategoriasPeroConPruebasPuntuadasDaSoloSinCategorias() throws Exception {
        abiertaSinCategorias(16, 10, ClienteApi.PUNTOS_SAN_GRANITO_MAPA);
        api.estado(id, "EN_CURSO").andExpect(status().isConflict())
                .andExpect(content().json("{\"codigos\":[\"SIN_CATEGORIAS\"]}", true));
    }

    @Test
    void cerosViasConBloquesPuntuadosSePuedeEmpezar() throws Exception {
        // Las vías están a 0 en los puntos, pero no hay vías: no cuenta
        inscripcionAbierta(16, 0, "{\"BLOQUE_INTENTO_1\":10,\"BLOQUE_INTENTO_2\":8,"
                + "\"BLOQUE_INTENTO_3\":5}");
        api.estado(id, "EN_CURSO").andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("EN_CURSO"));
    }

    @Test
    void cerosBloquesConViasPuntuadasSePuedeEmpezar() throws Exception {
        inscripcionAbierta(0, 10, "{\"VIA_ZONA_1\":5}");
        api.estado(id, "EN_CURSO").andExpect(status().isOk());
    }

    @Test
    void soloViaSinZonaMayorQueCeroBastaParaEmpezar() throws Exception {
        inscripcionAbierta(16, 10, "{\"BLOQUE_INTENTO_1\":10,\"VIA_SIN_ZONA\":1}");
        api.estado(id, "EN_CURSO").andExpect(status().isOk());
    }

    @Test
    void cualquierBloqueConPuntosBastaParaEmpezarAunqueLosDemasEstenACero() throws Exception {
        inscripcionAbierta(16, 10, "{\"BLOQUE_INTENTO_3\":1,\"VIA_ZONA_3\":20}");
        api.estado(id, "EN_CURSO").andExpect(status().isOk());
    }
}
