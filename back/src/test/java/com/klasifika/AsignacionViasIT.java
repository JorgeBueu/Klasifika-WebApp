package com.klasifika;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.klasifika.config.LimpiezaFlywayTest;
import com.klasifika.entity.Organizacion;
import com.klasifika.entity.Prueba;
import com.klasifika.entity.Rol;
import com.klasifika.entity.TipoPrueba;
import com.klasifika.entity.Usuario;
import com.klasifika.repository.PruebaRepository;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

/**
 * RF5 y RF6 (y el orden de errores de RF33): asignar, cambiar y quitar el monitor de una vía, al
 * momento y sin tocar la versión de la competición, también en EN_CURSO y nunca en FINALIZADA.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({LimpiezaFlywayTest.class, DatosPrueba.class})
class AsignacionViasIT {

    private static final String NO_AUTORIZADO = "{\"codigos\":[\"NO_AUTORIZADO\"]}";

    @Autowired private MockMvc mvc;
    @Autowired private DatosPrueba datos;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private PruebaRepository pruebas;

    private Organizacion org;
    private ClienteApi api;
    private Usuario uxia;
    private Usuario brais;

    @BeforeEach
    void preparar() {
        org = datos.crearOrganizacion("bonobo");
        api = new ClienteApi(mvc, datos.token(datos.crearUsuario(org, Rol.ORGANIZADOR, true, "clave")));
        uxia = datos.crearMonitor(org, "uxia" + UUID.randomUUID().toString().substring(0, 8));
        brais = datos.crearMonitor(org, "brais" + UUID.randomUUID().toString().substring(0, 8));
    }

    // --- preparación ---

    private long competicionEn(String estado) throws Exception {
        long id = api.crearCompeticion("San Granito " + UUID.randomUUID().toString().substring(0, 6));
        if (estado.equals("BORRADOR")) {
            // en borrador las pruebas nacen al guardar la configuración
            api.gardarBorrador(id, api.configActual(id, 4, 3, ClienteApi.PUNTOS_SAN_GRANITO_MAPA))
                    .andExpect(status().isOk());
            return id;
        }
        api.abrirInscripcionCon(id, 4, 3, ClienteApi.PUNTOS_SAN_GRANITO_MAPA).andExpect(status().isOk());
        if (estado.equals("INSCRIPCION_ABIERTA")) {
            return id;
        }
        api.estado(id, "EN_CURSO").andExpect(status().isOk());
        if (estado.equals("EN_CURSO")) {
            return id;
        }
        api.estado(id, "FINALIZADA").andExpect(status().isOk());
        return id;
    }

    private Prueba via(long compId, int numero) {
        return pruebas.findByCompeticionIdAndTipoOrderByNumeroAsc(compId, TipoPrueba.VIA).get(numero - 1);
    }

    private Prueba bloque(long compId, int numero) {
        return pruebas.findByCompeticionIdAndTipoOrderByNumeroAsc(compId, TipoPrueba.BLOQUE).get(numero - 1);
    }

    private Long monitorDe(Prueba p) {
        return jdbc.queryForObject("select monitor_id from prueba where id = ?", Long.class, p.getId());
    }

    // --- RF5 y RF6 ---

    @Test
    void asignarCambiarYQuitarEnBorradorInscripcionAbiertaYEnCursoSinCambiarLaVersion() throws Exception {
        for (String estado : List.of("BORRADOR", "INSCRIPCION_ABIERTA", "EN_CURSO")) {
            long id = competicionEn(estado);
            Prueba v2 = via(id, 2);
            long version = api.version(id);

            api.asignarVia(id, v2.getId(), uxia.getId()).andExpect(status().isOk())
                    .andExpect(jsonPath("$.length()").value(3))
                    .andExpect(jsonPath("$[1].pruebaId").value(v2.getId()))
                    .andExpect(jsonPath("$[1].numero").value(2))
                    .andExpect(jsonPath("$[1].monitorId").value(uxia.getId()))
                    .andExpect(jsonPath("$[1].monitorNombre").value(uxia.getNombreCompleto()))
                    .andExpect(jsonPath("$[0].monitorId").doesNotExist());
            assertThat(monitorDe(v2)).as(estado).isEqualTo(uxia.getId());

            // otro monitor sustituye al anterior: como máximo uno por vía
            api.asignarVia(id, v2.getId(), brais.getId()).andExpect(status().isOk())
                    .andExpect(jsonPath("$[1].monitorId").value(brais.getId()));
            assertThat(monitorDe(v2)).isEqualTo(brais.getId());

            // un monitor puede tener varias vías
            api.asignarVia(id, via(id, 3).getId(), brais.getId()).andExpect(status().isOk());

            api.asignarVia(id, v2.getId(), null).andExpect(status().isOk())
                    .andExpect(jsonPath("$[1].monitorId").doesNotExist())
                    .andExpect(jsonPath("$[1].monitorNombre").doesNotExist());
            assertThat(monitorDe(v2)).isNull();
            assertThat(monitorDe(via(id, 3))).isEqualTo(brais.getId());

            assertThat(api.version(id)).as("la asignación no cambia la versión").isEqualTo(version);
        }
    }

    @Test
    void enEnCursoElRestoDeLaConfiguracionSigueBloqueado() throws Exception {
        long id = competicionEn("EN_CURSO");
        api.asignarVia(id, via(id, 1).getId(), uxia.getId()).andExpect(status().isOk());

        // cambiar los puntos con la misma petición de siempre sigue dando CONFIGURACION_BLOQUEADA
        String cambioDePuntos = api.configActual(id, 4, 3, "{\"BLOQUE_INTENTO_1\":12}");
        api.gardarEdicion(id, cambioDePuntos).andExpect(status().isConflict())
                .andExpect(content().json("{\"codigos\":[\"CONFIGURACION_BLOQUEADA\"]}"));
    }

    @Test
    void enFinalizadaLaAsignacionYElQuitarDanConfiguracionBloqueada() throws Exception {
        long id = competicionEn("FINALIZADA");
        Prueba v1 = datos.asignarVia(via(id, 1), uxia);

        api.asignarVia(id, v1.getId(), brais.getId()).andExpect(status().isConflict())
                .andExpect(content().json("{\"codigos\":[\"CONFIGURACION_BLOQUEADA\"]}"));
        api.asignarVia(id, v1.getId(), null).andExpect(status().isConflict())
                .andExpect(content().json("{\"codigos\":[\"CONFIGURACION_BLOQUEADA\"]}"));
        assertThat(monitorDe(v1)).isEqualTo(uxia.getId());
    }

    @Test
    void unBloqueDaPruebaNoEsViaYNoCambiaNada() throws Exception {
        long id = competicionEn("EN_CURSO");
        Prueba b2 = bloque(id, 2);

        api.asignarVia(id, b2.getId(), uxia.getId()).andExpect(status().isBadRequest())
                .andExpect(content().json("{\"codigos\":[\"PRUEBA_NO_ES_VIA\"]}"));
        assertThat(monitorDe(b2)).isNull();
    }

    @Test
    void unOrganizadorUnMonitorDeOtraOrganizacionOUnIdInexistenteDanMonitorNoEncontrado() throws Exception {
        long id = competicionEn("EN_CURSO");
        Prueba v1 = datos.asignarVia(via(id, 1), uxia);
        Usuario ajeno = datos.crearMonitor(datos.crearOrganizacion("otra"), "ajeno" + UUID.randomUUID());
        Usuario organizador = datos.crearUsuario(org, Rol.ORGANIZADOR, true, "clave");

        for (Long monitorId : new Long[] {ajeno.getId(), organizador.getId(), Long.MAX_VALUE}) {
            api.asignarVia(id, v1.getId(), monitorId).andExpect(status().isNotFound())
                    .andExpect(content().json("{\"codigos\":[\"MONITOR_NO_ENCONTRADO\"]}"));
        }
        assertThat(monitorDe(v1)).as("la asignación anterior no cambia").isEqualTo(uxia.getId());
    }

    @Test
    void laListaDeViasTraeElMonitorDeCadaUna() throws Exception {
        long id = competicionEn("EN_CURSO");
        datos.asignarVia(via(id, 2), uxia);

        api.vias(id).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[0].numero").value(1))
                .andExpect(jsonPath("$[0].monitorId").doesNotExist())
                .andExpect(jsonPath("$[1].monitorId").value(uxia.getId()))
                .andExpect(jsonPath("$[1].monitorNombre").value(uxia.getNombreCompleto()))
                .andExpect(jsonPath("$[2].numero").value(3));
        // también se puede leer en FINALIZADA
        long fin = competicionEn("FINALIZADA");
        api.vias(fin).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(3));
    }

    // --- orden de errores (RF33) ---

    @Test
    void ordenDeErroresDeLaAsignacion() throws Exception {
        long finalizada = competicionEn("FINALIZADA");
        long enCurso = competicionEn("EN_CURSO");
        Prueba bloqueFinalizada = bloque(finalizada, 1);
        Prueba bloqueEnCurso = bloque(enCurso, 1);
        Prueba viaEnCurso = via(enCurso, 1);
        Prueba viaOtra = via(finalizada, 1);
        long otraOrganizacion = new ClienteApi(mvc, datos.token(datos.crearUsuario(
                datos.crearOrganizacion("otra"), Rol.ORGANIZADOR, true, "clave"))).crearCompeticion("Ajena");
        long malo = Long.MAX_VALUE;

        // 1) sin token: 401; con un monitor: 403 (aunque todo lo demás esté mal)
        mvc.perform(put("/api/competiciones/" + enCurso + "/vias/" + viaEnCurso.getId() + "/monitor")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"monitorId\":null}"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().string("{\"codigos\":[\"NO_AUTENTICADO\"]}"));
        mvc.perform(get("/api/competiciones/" + enCurso + "/vias")).andExpect(status().isUnauthorized());
        new ClienteApi(mvc, datos.token(uxia)).asignarVia(enCurso, viaEnCurso.getId(), malo)
                .andExpect(status().isForbidden()).andExpect(content().string(NO_AUTORIZADO));
        new ClienteApi(mvc, datos.token(uxia)).vias(enCurso).andExpect(status().isForbidden());

        // 2) competición de otra organización: COMPETICION_NO_ENCONTRADA, con prueba y monitor malos
        api.asignarVia(otraOrganizacion, malo, malo).andExpect(status().isNotFound())
                .andExpect(content().json("{\"codigos\":[\"COMPETICION_NO_ENCONTRADA\"]}"));
        api.vias(otraOrganizacion).andExpect(status().isNotFound())
                .andExpect(content().json("{\"codigos\":[\"COMPETICION_NO_ENCONTRADA\"]}"));

        // 3) prueba que no existe o es de otra competición: PRUEBA_NO_ENCONTRADA, aunque sea FINALIZADA
        api.asignarVia(finalizada, malo, malo).andExpect(status().isNotFound())
                .andExpect(content().json("{\"codigos\":[\"PRUEBA_NO_ENCONTRADA\"]}"));
        api.asignarVia(enCurso, viaOtra.getId(), uxia.getId()).andExpect(status().isNotFound())
                .andExpect(content().json("{\"codigos\":[\"PRUEBA_NO_ENCONTRADA\"]}"));
        api.asignarVia(enCurso, "abc", uxia.getId()).andExpect(status().isNotFound())
                .andExpect(content().json("{\"codigos\":[\"PRUEBA_NO_ENCONTRADA\"]}"));

        // 4) FINALIZADA antes que "es un bloque" y que el monitor
        api.asignarVia(finalizada, bloqueFinalizada.getId(), malo).andExpect(status().isConflict())
                .andExpect(content().json("{\"codigos\":[\"CONFIGURACION_BLOQUEADA\"]}"));

        // 5) bloque antes que monitor inexistente
        api.asignarVia(enCurso, bloqueEnCurso.getId(), malo).andExpect(status().isBadRequest())
                .andExpect(content().json("{\"codigos\":[\"PRUEBA_NO_ES_VIA\"]}"));

        // 6) por último, el monitor
        api.asignarVia(enCurso, viaEnCurso.getId(), malo).andExpect(status().isNotFound())
                .andExpect(content().json("{\"codigos\":[\"MONITOR_NO_ENCONTRADO\"]}"));
    }

    @Test
    void sinCuerpoValidoDa400PeticionInvalida() throws Exception {
        long id = competicionEn("EN_CURSO");
        api.enviar(HttpMethod.PUT, "/api/competiciones/" + id + "/vias/" + via(id, 1).getId() + "/monitor",
                "no es json").andExpect(status().isBadRequest())
                .andExpect(content().json("{\"codigos\":[\"PETICION_INVALIDA\"]}"));
    }
}
