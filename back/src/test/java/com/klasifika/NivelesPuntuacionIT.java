package com.klasifika;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.klasifika.config.LimpiezaFlywayTest;
import com.klasifika.entity.Rol;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/**
 * Spec 004, RF15, RF16, RF18, RF19 y RF20: niveles de puntuación configurables (1 a 5 intentos y
 * 1 a 5 zonas) con la clave como identidad del nivel.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({LimpiezaFlywayTest.class, DatosPrueba.class})
class NivelesPuntuacionIT {

    private static final String FECHA = DatosPrueba.fechaFutura().toString();
    private static final String SAN_GRANITO_5 = "{\"BLOQUE_INTENTO_1\":10,\"BLOQUE_INTENTO_2\":8,"
            + "\"BLOQUE_INTENTO_3\":5,\"BLOQUE_INTENTO_4\":40,\"BLOQUE_INTENTO_5\":20}";

    @Autowired private MockMvc mvc;
    @Autowired private DatosPrueba datos;
    @Autowired private JdbcTemplate jdbc;

    private ClienteApi api;
    private long id;

    @BeforeEach
    void preparar() throws Exception {
        var org = datos.crearOrganizacion("bonobo");
        api = new ClienteApi(mvc, datos.token(datos.crearUsuario(org, Rol.ORGANIZADOR, true, "clave")));
        id = api.crearCompeticion("Proba Bonobo");
    }

    // --- utilidades ---

    /** Cuerpo del guardado con el número de niveles dado; {@code parcial}: puntos (el resto a 0). */
    private String cuerpo(int bloques, int vias, Integer intentos, Integer zonas, String parcial)
            throws Exception {
        String puntos = ClienteApi.puntosCompletos(parcial, intentos == null ? 3 : intentos,
                zonas == null ? 3 : zonas);
        return ClienteApi.configNiveles("Proba Bonobo", FECHA, 2, bloques, vias, intentos, zonas, puntos,
                api.version(id));
    }

    private ResultActions borrador(int intentos, int zonas, String parcial) throws Exception {
        return api.gardarBorrador(id, cuerpo(6, 4, intentos, zonas, parcial));
    }

    /** Cuerpo con el mapa de puntos tal cual (sin completar). */
    private String cuerpoConPuntos(Integer intentos, Integer zonas, String puntosJson) throws Exception {
        return ClienteApi.configNiveles("Proba Bonobo", FECHA, 2, 6, 4, intentos, zonas, puntosJson,
                api.version(id));
    }

    private static String error(String... codigos) {
        StringBuilder sb = new StringBuilder("{\"codigos\":[");
        for (int i = 0; i < codigos.length; i++) {
            sb.append(i == 0 ? "" : ",").append('"').append(codigos[i]).append('"');
        }
        return sb.append("]}").toString();
    }

    private List<Map<String, Object>> filas(String tipo) {
        return jdbc.queryForList("select id, etiqueta, puntos, orden from puntuacion"
                + " where competicion_id = ? and tipo_prueba = ? order by orden", id, tipo);
    }

    private List<Object> etiquetas(String tipo) {
        return filas(tipo).stream().map(f -> f.get("etiqueta")).toList();
    }

    private Map<String, Object> fila(String etiqueta) {
        return jdbc.queryForMap("select id, etiqueta, puntos, orden from puntuacion"
                + " where competicion_id = ? and etiqueta = ?", id, etiqueta);
    }

    private long totalFilas() {
        return jdbc.queryForObject("select count(*) from puntuacion where competicion_id = ?",
                Long.class, id);
    }

    // --- RF16: una competición nueva ---

    @Test
    void unaCompeticionNuevaTieneTresNivelesDeBloqueYCuatroDeViaA0() throws Exception {
        assertThat(etiquetas("BLOQUE")).containsExactly(
                "BLOQUE_INTENTO_1", "BLOQUE_INTENTO_2", "BLOQUE_INTENTO_3");
        assertThat(etiquetas("VIA")).containsExactly(
                "VIA_ZONA_1", "VIA_ZONA_2", "VIA_ZONA_3", "VIA_SIN_ZONA");
        assertThat(filas("BLOQUE")).extracting(f -> f.get("orden")).containsExactly(1, 2, 3);
        assertThat(filas("VIA")).extracting(f -> f.get("orden")).containsExactly(1, 2, 3, 4);
        assertThat(jdbc.queryForObject("select sum(puntos) from puntuacion where competicion_id = ?",
                Long.class, id)).isZero();

        api.detalle(id).andExpect(status().isOk())
                .andExpect(jsonPath("$.numIntentos").value(3))
                .andExpect(jsonPath("$.numZonas").value(3));
    }

    // --- RF18: cambiar el número de intentos ---

    @Test
    void subirACincoIntentosConservaLaFilaDelTercerYCreaLasQueFaltan() throws Exception {
        borrador(3, 3, ClienteApi.PUNTOS_SAN_GRANITO_MAPA).andExpect(status().isOk());
        Object idTercero = fila("BLOQUE_INTENTO_3").get("id");

        borrador(5, 3, SAN_GRANITO_5).andExpect(status().isOk())
                .andExpect(jsonPath("$.numIntentos").value(5))
                .andExpect(jsonPath("$.numZonas").value(3));

        assertThat(etiquetas("BLOQUE")).containsExactly("BLOQUE_INTENTO_1", "BLOQUE_INTENTO_2",
                "BLOQUE_INTENTO_3", "BLOQUE_INTENTO_4", "BLOQUE_INTENTO_5");
        assertThat(filas("BLOQUE")).extracting(f -> f.get("orden")).containsExactly(1, 2, 3, 4, 5);
        assertThat(filas("BLOQUE")).extracting(f -> f.get("puntos")).containsExactly(10, 8, 5, 40, 20);
        // la misma fila, no una nueva: la clave es la identidad del nivel
        assertThat(fila("BLOQUE_INTENTO_3").get("id")).isEqualTo(idTercero);
    }

    @Test
    void bajarDeCincoATresIntentosBorraLosDosUltimosYElTerceroConservaSuId() throws Exception {
        borrador(5, 3, SAN_GRANITO_5).andExpect(status().isOk());
        Object idTercero = fila("BLOQUE_INTENTO_3").get("id");

        borrador(3, 3, ClienteApi.PUNTOS_SAN_GRANITO_MAPA).andExpect(status().isOk())
                .andExpect(jsonPath("$.numIntentos").value(3));

        assertThat(etiquetas("BLOQUE")).containsExactly(
                "BLOQUE_INTENTO_1", "BLOQUE_INTENTO_2", "BLOQUE_INTENTO_3");
        assertThat(fila("BLOQUE_INTENTO_3").get("id")).isEqualTo(idTercero);
        assertThat(fila("BLOQUE_INTENTO_3").get("puntos")).isEqualTo(5);
    }

    @Test
    void conUnSoloIntentoQuedaUnaSolaFilaDeBloque() throws Exception {
        borrador(1, 3, "{\"BLOQUE_INTENTO_1\":10}").andExpect(status().isOk())
                .andExpect(jsonPath("$.numIntentos").value(1));

        assertThat(etiquetas("BLOQUE")).containsExactly("BLOQUE_INTENTO_1");
        assertThat(fila("BLOQUE_INTENTO_1").get("puntos")).isEqualTo(10);
    }

    // --- RF18: cambiar el número de zonas ---

    @Test
    void senZonaSigueSiendoLaMismaFilaYCambiaDeOrdenAlCambiarElNumeroDeZonas() throws Exception {
        borrador(3, 3, "{\"VIA_SIN_ZONA\":2}").andExpect(status().isOk());
        Object idSenZona = fila("VIA_SIN_ZONA").get("id");
        assertThat(fila("VIA_SIN_ZONA").get("orden")).isEqualTo(4);

        borrador(3, 5, "{\"VIA_SIN_ZONA\":2}").andExpect(status().isOk())
                .andExpect(jsonPath("$.numZonas").value(5));
        assertThat(fila("VIA_SIN_ZONA").get("id")).isEqualTo(idSenZona);
        assertThat(fila("VIA_SIN_ZONA").get("orden")).isEqualTo(6);
        assertThat(fila("VIA_SIN_ZONA").get("puntos")).isEqualTo(2);
        assertThat(etiquetas("VIA")).containsExactly(
                "VIA_ZONA_1", "VIA_ZONA_2", "VIA_ZONA_3", "VIA_ZONA_4", "VIA_ZONA_5", "VIA_SIN_ZONA");

        borrador(3, 1, "{\"VIA_SIN_ZONA\":2}").andExpect(status().isOk())
                .andExpect(jsonPath("$.numZonas").value(1));
        assertThat(fila("VIA_SIN_ZONA").get("id")).isEqualTo(idSenZona);
        assertThat(fila("VIA_SIN_ZONA").get("orden")).isEqualTo(2);
        assertThat(etiquetas("VIA")).containsExactly("VIA_ZONA_1", "VIA_SIN_ZONA");

        borrador(3, 2, "{\"VIA_SIN_ZONA\":2}").andExpect(status().isOk());
        assertThat(etiquetas("VIA")).containsExactly("VIA_ZONA_1", "VIA_ZONA_2", "VIA_SIN_ZONA");
    }

    @Test
    void sinBloquesSePuedenGuardarDosIntentosYSinViasCuatroZonas() throws Exception {
        api.gardarBorrador(id, cuerpo(0, 4, 2, 3, "{\"BLOQUE_INTENTO_1\":10,\"BLOQUE_INTENTO_2\":8}"))
                .andExpect(status().isOk());
        assertThat(etiquetas("BLOQUE")).containsExactly("BLOQUE_INTENTO_1", "BLOQUE_INTENTO_2");

        api.gardarBorrador(id, cuerpo(6, 0, 3, 4, null)).andExpect(status().isOk());
        assertThat(filas("VIA")).hasSize(5);
        assertThat(etiquetas("VIA")).endsWith("VIA_ZONA_4", "VIA_SIN_ZONA");
    }

    // --- RF18: números inválidos ---

    @Test
    void unNumeroDeIntentosOZonasFueraDeRangoOAusenteOMalTipadoEsNumeroNivelesInvalido()
            throws Exception {
        api.gardarBorrador(id, cuerpo(6, 4, 6, 3, null)).andExpect(status().isBadRequest())
                .andExpect(content().json(error("NUMERO_NIVELES_INVALIDO")))
                .andExpect(jsonPath("$.campos.numIntentos").value("NUMERO_NIVELES_INVALIDO"))
                .andExpect(jsonPath("$.campos.numZonas").doesNotExist());
        api.gardarBorrador(id, cuerpo(6, 4, 3, 0, null)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.numZonas").value("NUMERO_NIVELES_INVALIDO"))
                .andExpect(jsonPath("$.campos.numIntentos").doesNotExist());
        // ausente
        api.gardarBorrador(id, cuerpo(6, 4, null, 3, null)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.numIntentos").value("NUMERO_NIVELES_INVALIDO"));
        // un texto "3" no es un entero
        String conTexto = cuerpo(6, 4, 3, 3, null).replace("\"numIntentos\":3", "\"numIntentos\":\"3\"");
        api.gardarBorrador(id, conTexto).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.numIntentos").value("NUMERO_NIVELES_INVALIDO"));

        // nada se ha guardado
        assertThat(totalFilas()).isEqualTo(7);
        assertThat(api.version(id)).isZero();
    }

    @Test
    void conUnNumeroInvalidoNoSeMiranLosPuntosDeEseTipoPeroSiLasClavesQueNoSonDeNingunNivel()
            throws Exception {
        // BLOQUE_INTENTO_9 no es de ningún nivel posible, pero como los intentos son inválidos se ignora...
        String conIntento9 = "{\"BLOQUE_INTENTO_9\":1,\"VIA_ZONA_1\":5,\"VIA_ZONA_2\":10,\"VIA_ZONA_3\":20,"
                + "\"VIA_SIN_ZONA\":0}";
        api.gardarBorrador(id, cuerpoConPuntos(6, 3, conIntento9)).andExpect(status().isBadRequest())
                .andExpect(content().json(error("NUMERO_NIVELES_INVALIDO")));
        // ... en cambio una clave que no es ni siquiera BLOQUE_INTENTO_n sí es desconocida
        String conXyz = "{\"XYZ\":1,\"VIA_ZONA_1\":5,\"VIA_ZONA_2\":10,\"VIA_ZONA_3\":20,\"VIA_SIN_ZONA\":0}";
        api.gardarBorrador(id, cuerpoConPuntos(6, 3, conXyz)).andExpect(status().isBadRequest())
                .andExpect(content().json(error("NUMERO_NIVELES_INVALIDO", "NIVEL_PUNTUACION_DESCONOCIDO")));
        // los puntos del tipo con número inválido faltan o sobran: no se comprueban
        api.gardarBorrador(id, cuerpoConPuntos(3, 6,
                        "{\"BLOQUE_INTENTO_1\":1,\"BLOQUE_INTENTO_2\":1,\"BLOQUE_INTENTO_3\":1}"))
                .andExpect(status().isBadRequest()).andExpect(content().json(error("NUMERO_NIVELES_INVALIDO")));
        assertThat(totalFilas()).isEqualTo(7);
    }

    @Test
    void juntoAMasDe50ViasSalenLosDosCodigosYNoSeGuardaNada() throws Exception {
        api.gardarBorrador(id, cuerpo(6, 51, 6, 3, null)).andExpect(status().isBadRequest())
                .andExpect(content().json(error("NUMERO_PRUEBAS_EXCEDE_MAXIMO", "NUMERO_NIVELES_INVALIDO")))
                .andExpect(jsonPath("$.campos.numVias").value("NUMERO_PRUEBAS_EXCEDE_MAXIMO"))
                .andExpect(jsonPath("$.campos.numIntentos").value("NUMERO_NIVELES_INVALIDO"));
        assertThat(totalFilas()).isEqualTo(7);
        assertThat(jdbc.queryForObject("select count(*) from prueba where competicion_id = ?",
                Long.class, id)).isZero();
        assertThat(api.version(id)).isZero();
    }

    // --- RF18: claves y valores de los puntos ---

    @Test
    void unaClaveDeUnNivelQueNoExisteConEseNumeroEsNivelPuntuacionDesconocido() throws Exception {
        // 3 intentos con BLOQUE_INTENTO_4
        String conCuarto = ClienteApi.puntosCompletos(null, 3, 3).replace("{", "{\"BLOQUE_INTENTO_4\":1,");
        api.gardarBorrador(id, cuerpoConPuntos(3, 3, conCuarto)).andExpect(status().isBadRequest())
                .andExpect(content().json(error("NIVEL_PUNTUACION_DESCONOCIDO")))
                .andExpect(jsonPath("$.campos.puntos").value("NIVEL_PUNTUACION_DESCONOCIDO"));
        // 2 zonas con VIA_ZONA_3
        String conZona3 = ClienteApi.puntosCompletos(null, 3, 2).replace("{", "{\"VIA_ZONA_3\":1,");
        api.gardarBorrador(id, cuerpoConPuntos(3, 2, conZona3)).andExpect(status().isBadRequest())
                .andExpect(content().json(error("NIVEL_PUNTUACION_DESCONOCIDO")));
        // la clave antigua
        String antigua = ClienteApi.puntosCompletos(null, 3, 3).replace("BLOQUE_INTENTO_3",
                "BLOQUE_INTENTO_3_O_MAS");
        api.gardarBorrador(id, cuerpoConPuntos(3, 3, antigua)).andExpect(status().isBadRequest())
                .andExpect(content().json(error("NIVEL_PUNTUACION_DESCONOCIDO")));
        assertThat(jdbc.queryForObject("select sum(puntos) from puntuacion where competicion_id = ?",
                Long.class, id)).isZero();
    }

    @Test
    void faltaUnNivelEsperadoOUnValorNegativoEsPuntosInvalidos() throws Exception {
        String sinSegundo = ClienteApi.puntosCompletos(null, 3, 3).replace("\"BLOQUE_INTENTO_2\":0,", "");
        api.gardarBorrador(id, cuerpoConPuntos(3, 3, sinSegundo)).andExpect(status().isBadRequest())
                .andExpect(content().json(error("PUNTOS_INVALIDOS")))
                .andExpect(jsonPath("$.campos.puntos").value("PUNTOS_INVALIDOS"));
        String negativo = ClienteApi.puntosCompletos(null, 3, 3).replace("\"VIA_ZONA_2\":0", "\"VIA_ZONA_2\":-1");
        api.gardarBorrador(id, cuerpoConPuntos(3, 3, negativo)).andExpect(status().isBadRequest())
                .andExpect(content().json(error("PUNTOS_INVALIDOS")));
        // con 5 intentos, los puntos de solo 3 no bastan
        api.gardarBorrador(id, cuerpoConPuntos(5, 3, ClienteApi.puntosCompletos(null, 3, 3)))
                .andExpect(status().isBadRequest()).andExpect(content().json(error("PUNTOS_INVALIDOS")));
        assertThat(totalFilas()).isEqualTo(7);
    }

    @Test
    void masPuntosAlCuartoIntentoQueAlPrimeroSeAcepta() throws Exception {
        borrador(5, 3, SAN_GRANITO_5).andExpect(status().isOk());
        assertThat(fila("BLOQUE_INTENTO_4").get("puntos")).isEqualTo(40);
    }

    // --- RF19: versión y bloqueo ---

    @Test
    void conUnaVersionViejaQueCambiaElNumeroDeNivelesEsCompeticionModificadaYNoCambiaNada()
            throws Exception {
        borrador(3, 3, ClienteApi.PUNTOS_SAN_GRANITO_MAPA).andExpect(status().isOk());
        long version = api.version(id);
        String viejo = ClienteApi.configNiveles("Proba Bonobo", FECHA, 2, 6, 4, 5, 3,
                ClienteApi.puntosCompletos(SAN_GRANITO_5, 5, 3), version - 1);

        api.gardarBorrador(id, viejo).andExpect(status().isConflict())
                .andExpect(content().json(error("COMPETICION_MODIFICADA")));

        assertThat(etiquetas("BLOQUE")).hasSize(3);
        assertThat(api.version(id)).isEqualTo(version);
    }

    @Test
    void unGuardadoAceptadoQueSoloCambiaElNumeroDeNivelesSubeLaVersionUna() throws Exception {
        long antes = api.version(id);

        borrador(4, 3, null).andExpect(status().isOk());

        assertThat(api.version(id)).isEqualTo(antes + 1);
        assertThat(etiquetas("BLOQUE")).hasSize(4);
    }

    @Test
    void enCursoYFinalizadaNoPermitenCambiarElNumeroDeNiveles() throws Exception {
        api.categoria(id, "Mixta").andExpect(status().isCreated());
        api.abrirInscripcion(id, cuerpo(6, 4, 3, 3, ClienteApi.PUNTOS_SAN_GRANITO_MAPA))
                .andExpect(status().isOk());
        api.estado(id, "EN_CURSO").andExpect(status().isOk());

        long version = api.version(id);
        api.gardarEdicion(id, cuerpo(6, 4, 4, 3, ClienteApi.PUNTOS_SAN_GRANITO_MAPA))
                .andExpect(status().isConflict()).andExpect(content().json(error("CONFIGURACION_BLOQUEADA")));
        assertThat(etiquetas("BLOQUE")).hasSize(3);
        assertThat(api.version(id)).isEqualTo(version);

        api.estado(id, "FINALIZADA").andExpect(status().isOk());
        long versionFin = api.version(id);
        api.gardarEdicion(id, cuerpo(6, 4, 4, 3, ClienteApi.PUNTOS_SAN_GRANITO_MAPA))
                .andExpect(status().isConflict()).andExpect(content().json(error("CONFIGURACION_BLOQUEADA")));
        assertThat(etiquetas("BLOQUE")).hasSize(3);
        assertThat(api.version(id)).isEqualTo(versionFin);
    }

    // --- RF20: "Empezar" con otro número de niveles ---

    /** Deja la inscripción abierta con los niveles y las pruebas indicados. */
    private void abierta(int bloques, int vias, int intentos, int zonas, String parcial) throws Exception {
        api.categoria(id, "Mixta").andExpect(status().isCreated());
        api.abrirInscripcion(id, cuerpo(bloques, vias, intentos, zonas, parcial)).andExpect(status().isOk());
    }

    @Test
    void conCincoIntentosBastaQueElQuintoTengaPuntosParaEmpezar() throws Exception {
        abierta(6, 0, 5, 3, "{\"BLOQUE_INTENTO_5\":2}");
        api.estado(id, "EN_CURSO").andExpect(status().isOk());
    }

    @Test
    void conUnIntentoA0ConBloquesNoSePuedeEmpezar() throws Exception {
        abierta(6, 0, 1, 3, null);
        api.estado(id, "EN_CURSO").andExpect(status().isConflict())
                .andExpect(content().json(error("PUNTOS_A_CERO_BLOQUE")));
    }

    @Test
    void conUnaZonaYSenZonaA0ConViasNoSePuedeEmpezar() throws Exception {
        abierta(0, 10, 3, 1, "{\"VIA_ZONA_1\":0,\"VIA_SIN_ZONA\":0}");
        api.estado(id, "EN_CURSO").andExpect(status().isConflict())
                .andExpect(content().json(error("PUNTOS_A_CERO_VIA")));
    }

    @Test
    void conCincoZonasBastaQueSenZonaTengaPuntosParaEmpezar() throws Exception {
        abierta(0, 10, 3, 5, "{\"VIA_SIN_ZONA\":1}");
        api.estado(id, "EN_CURSO").andExpect(status().isOk());
    }
}
