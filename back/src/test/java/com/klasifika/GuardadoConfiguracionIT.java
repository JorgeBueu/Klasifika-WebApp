package com.klasifika;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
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
import com.klasifika.entity.TipoPrueba;
import com.klasifika.error.ErrorRespuesta;
import com.klasifika.error.ManejadorErrores;
import com.klasifika.repository.CompeticionRepository;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/**
 * RF11 y RF21: el guardado único de la configuración (PUT /borrador y PUT /configuracion).
 * Reúne los casos que antes estaban en PruebasIT y PuntuacionesIT, ahora por el endpoint nuevo.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({LimpiezaFlywayTest.class, DatosPrueba.class})
class GuardadoConfiguracionIT {

    private static final String PUNTOS = ClienteApi.PUNTOS_SAN_GRANITO_MAPA;

    @Autowired private MockMvc mvc;
    @Autowired private DatosPrueba datos;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private CompeticionRepository competiciones;

    private Organizacion org;
    private ClienteApi api;
    private long id;
    private String fecha;

    @BeforeEach
    void preparar() throws Exception {
        org = datos.crearOrganizacion("bonobo");
        api = new ClienteApi(mvc, datos.token(datos.crearUsuario(org, Rol.ORGANIZADOR, true, "clave")));
        id = api.crearCompeticion("Proba Bonobo");
        fecha = DatosPrueba.fechaFutura().toString();
    }

    // --- utilidades ---

    private String cuerpo(int bloques, int vias) throws Exception {
        return ClienteApi.config("Proba Bonobo", fecha, 2, bloques, vias, PUNTOS, api.version(id));
    }

    private String cuerpoConPuntos(String puntosJson) throws Exception {
        return ClienteApi.config("Proba Bonobo", fecha, 2, 16, 10, puntosJson, api.version(id));
    }

    /** El cuerpo válido de siempre, sustituyendo un campo por JSON crudo (para tipos malos). */
    private String cuerpoCon(String campo, String valorCrudo) throws Exception {
        String base = cuerpo(16, 10);
        return base.replaceAll("\"" + campo + "\":[^,}]+", "\"" + campo + "\":" + valorCrudo);
    }

    private static String error(String... codigos) {
        StringBuilder sb = new StringBuilder("{\"codigos\":[");
        for (int i = 0; i < codigos.length; i++) {
            sb.append(i == 0 ? "" : ",").append('"').append(codigos[i]).append('"');
        }
        return sb.append("]}").toString();
    }

    private List<Integer> numeros(TipoPrueba tipo) {
        return jdbc.queryForList(
                "select numero from prueba where competicion_id = ? and tipo = ? order by numero",
                Integer.class, id, tipo.name());
    }

    private static List<Integer> de1a(int n) {
        return IntStream.rangeClosed(1, n).boxed().toList();
    }

    private Map<String, Integer> puntosGuardados() {
        Map<String, Integer> r = new LinkedHashMap<>();
        jdbc.query("select etiqueta, puntos from puntuacion where competicion_id = ? "
                + "order by tipo_prueba, orden", rs -> {
                    r.put(rs.getString(1), rs.getInt(2));
                }, id);
        return r;
    }

    private String nombreGuardado() {
        return jdbc.queryForObject("select nombre from competicion where id = ?", String.class, id);
    }

    private Competicion competicion() {
        return competiciones.findById(id).orElseThrow();
    }

    // --- Todo válido ---

    @Test
    void todoValidoEnBorradorGuardaTodoSinCambiarElEstado() throws Exception {
        String otraFecha = DatosPrueba.fechaFutura().plusDays(3).toString();
        api.gardarBorrador(id, ClienteApi.config("Copa Bonobo", otraFecha, 1, 12, 8, PUNTOS,
                        api.version(id)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").value("Copa Bonobo"))
                .andExpect(jsonPath("$.fechaEvento").value(otraFecha))
                .andExpect(jsonPath("$.personasPorEquipo").value(1))
                .andExpect(jsonPath("$.numBloques").value(12))
                .andExpect(jsonPath("$.numVias").value(8))
                .andExpect(jsonPath("$.estado").value("BORRADOR"))
                .andExpect(jsonPath("$.puntuaciones[?(@.etiqueta=='BLOQUE_INTENTO_1')].puntos").value(10));

        assertThat(nombreGuardado()).isEqualTo("Copa Bonobo");
        assertThat(competicion().getPersonasPorEquipo()).isEqualTo((short) 1);
        assertThat(competicion().getFechaEvento()).hasToString(otraFecha);
        assertThat(competicion().getEstado()).isEqualTo(EstadoCompeticion.BORRADOR);
        assertThat(numeros(TipoPrueba.BLOQUE)).isEqualTo(de1a(12));
        assertThat(numeros(TipoPrueba.VIA)).isEqualTo(de1a(8));
        assertThat(puntosGuardados()).containsEntry("VIA_ZONA_3", 20);
    }

    @Test
    void renombrarConElPropioNombreEnOtraMayusculaNoEsDuplicado() throws Exception {
        api.gardarBorrador(id, ClienteApi.config("PROBA BONOBO", fecha, 2, 1, 1, PUNTOS, api.version(id)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.nombre").value("PROBA BONOBO"));
    }

    // --- Casos que venían de PruebasIT (número de bloques y vías) ---

    @Test
    void fijaDieciseisBloquesYDiezViasSinMonitor() throws Exception {
        api.gardarBorrador(id, cuerpo(16, 10))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.numBloques").value(16))
                .andExpect(jsonPath("$.numVias").value(10));
        assertThat(numeros(TipoPrueba.BLOQUE)).isEqualTo(de1a(16));
        assertThat(numeros(TipoPrueba.VIA)).isEqualTo(de1a(10));
        assertThat(jdbc.queryForObject(
                "select count(*) from prueba where competicion_id = ? and monitor_id is not null",
                Integer.class, id)).isZero();
    }

    @Test
    void bajarEliminaLasDeNumeroMasAltoYVolverASubirNoDejaHuecos() throws Exception {
        api.gardarBorrador(id, cuerpo(16, 10)).andExpect(status().isOk());

        api.gardarBorrador(id, cuerpo(12, 8)).andExpect(status().isOk());
        assertThat(numeros(TipoPrueba.BLOQUE)).isEqualTo(de1a(12));
        assertThat(numeros(TipoPrueba.VIA)).isEqualTo(de1a(8));

        api.gardarBorrador(id, cuerpo(16, 10)).andExpect(status().isOk());
        assertThat(numeros(TipoPrueba.BLOQUE)).isEqualTo(de1a(16));
        assertThat(numeros(TipoPrueba.VIA)).isEqualTo(de1a(10));
    }

    @Test
    void ceroEliminaTodasLasPruebasDeEseTipo() throws Exception {
        api.gardarBorrador(id, cuerpo(16, 10)).andExpect(status().isOk());
        api.gardarBorrador(id, cuerpo(16, 0)).andExpect(status().isOk())
                .andExpect(jsonPath("$.numVias").value(0));
        assertThat(numeros(TipoPrueba.VIA)).isEmpty();
        assertThat(numeros(TipoPrueba.BLOQUE)).isEqualTo(de1a(16));
    }

    @Test
    void cincuentaSeAceptaYCincuentaYUnoSeRechaza() throws Exception {
        api.gardarBorrador(id, cuerpo(50, 50)).andExpect(status().isOk());
        assertThat(numeros(TipoPrueba.BLOQUE)).hasSize(50);

        api.gardarBorrador(id, cuerpo(51, 10))
                .andExpect(status().isBadRequest())
                .andExpect(content().json(error("NUMERO_PRUEBAS_EXCEDE_MAXIMO")))
                .andExpect(jsonPath("$.campos.numBloques").value("NUMERO_PRUEBAS_EXCEDE_MAXIMO"));
        // Rechazado entero: no se ha tocado nada
        assertThat(numeros(TipoPrueba.BLOQUE)).hasSize(50);
        assertThat(numeros(TipoPrueba.VIA)).hasSize(50);
    }

    @Test
    void negativoAusenteNoEnteroYTextoDanNumeroDePruebasInvalido() throws Exception {
        String invalido = error("NUMERO_PRUEBAS_INVALIDO");
        api.gardarBorrador(id, cuerpoCon("numBloques", "-1"))
                .andExpect(status().isBadRequest()).andExpect(content().json(invalido))
                .andExpect(jsonPath("$.campos.numBloques").value("NUMERO_PRUEBAS_INVALIDO"));
        api.gardarBorrador(id, ClienteApi.config("Proba Bonobo", fecha, 2, null, 10, PUNTOS, api.version(id)))
                .andExpect(status().isBadRequest()).andExpect(content().json(invalido));
        api.gardarBorrador(id, cuerpoCon("numBloques", "2.5"))
                .andExpect(status().isBadRequest()).andExpect(content().json(invalido));
        api.gardarBorrador(id, cuerpoCon("numBloques", "\"abc\""))
                .andExpect(status().isBadRequest()).andExpect(content().json(invalido));
        assertThat(numeros(TipoPrueba.BLOQUE)).isEmpty();
        assertThat(numeros(TipoPrueba.VIA)).isEmpty();
    }

    @Test
    void siFallanLosDosNumerosSalenLosDosCamposConSuCodigo() throws Exception {
        api.gardarBorrador(id, cuerpoCon("numVias", "51").replace("\"numBloques\":16", "\"numBloques\":-1"))
                .andExpect(status().isBadRequest())
                .andExpect(content().json(error("NUMERO_PRUEBAS_INVALIDO", "NUMERO_PRUEBAS_EXCEDE_MAXIMO")))
                .andExpect(jsonPath("$.campos.numBloques").value("NUMERO_PRUEBAS_INVALIDO"))
                .andExpect(jsonPath("$.campos.numVias").value("NUMERO_PRUEBAS_EXCEDE_MAXIMO"));
    }

    // --- Casos que venían de PuntuacionesIT ---

    @Test
    void guardaLosPuntosDelSanGranitoYAparecenAlVolverAAbrir() throws Exception {
        api.gardarBorrador(id, cuerpo(16, 10)).andExpect(status().isOk());

        api.detalle(id).andExpect(status().isOk())
                .andExpect(jsonPath("$.puntuaciones[?(@.etiqueta=='BLOQUE_INTENTO_1')].puntos").value(10))
                .andExpect(jsonPath("$.puntuaciones[?(@.etiqueta=='BLOQUE_INTENTO_2')].puntos").value(8))
                .andExpect(jsonPath("$.puntuaciones[?(@.etiqueta=='BLOQUE_INTENTO_3')].puntos").value(5))
                .andExpect(jsonPath("$.puntuaciones[?(@.etiqueta=='VIA_ZONA_1')].puntos").value(5))
                .andExpect(jsonPath("$.puntuaciones[?(@.etiqueta=='VIA_ZONA_2')].puntos").value(10))
                .andExpect(jsonPath("$.puntuaciones[?(@.etiqueta=='VIA_ZONA_3')].puntos").value(20))
                .andExpect(jsonPath("$.puntuaciones[?(@.etiqueta=='VIA_SIN_ZONA')].puntos").value(0));
    }

    @Test
    void conTresIntentosYTresZonasSonTresMasCuatroNivelesConSuEtiquetaYOrden() throws Exception {
        api.gardarBorrador(id, cuerpo(16, 10)).andExpect(status().isOk());
        assertThat(puntosGuardados().keySet()).containsExactly(
                "BLOQUE_INTENTO_1", "BLOQUE_INTENTO_2", "BLOQUE_INTENTO_3",
                "VIA_ZONA_1", "VIA_ZONA_2", "VIA_ZONA_3", "VIA_SIN_ZONA");
        assertThat(jdbc.queryForList(
                "select orden from puntuacion where competicion_id = ? order by tipo_prueba, orden",
                Integer.class, id)).containsExactly(1, 2, 3, 1, 2, 3, 4);
    }

    @Test
    void masPuntosAlSegundoIntentoQueAlPrimeroSeAcepta() throws Exception {
        api.gardarBorrador(id, cuerpoConPuntos(ClienteApi.puntosCompletos(
                "{\"BLOQUE_INTENTO_1\":5,\"BLOQUE_INTENTO_2\":10}"))).andExpect(status().isOk());
    }

    @Test
    void faltaUnNivelEsPuntosInvalidosYYaNoSeAceptaUnSubconjunto() throws Exception {
        api.gardarBorrador(id, cuerpoConPuntos("{\"VIA_ZONA_2\":12}"))
                .andExpect(status().isBadRequest()).andExpect(content().json(error("PUNTOS_INVALIDOS")))
                .andExpect(jsonPath("$.campos.puntos").value("PUNTOS_INVALIDOS"));
        assertThat(puntosGuardados().values()).containsOnly(0);
    }

    @Test
    void valorNegativoNuloONoEnteroSeRechazanYNoSeGuardaNada() throws Exception {
        String invalido = error("PUNTOS_INVALIDOS");
        for (String malo : new String[] {"-1", "null", "2.5", "\"abc\""}) {
            String puntos = PUNTOS.replace("\"VIA_ZONA_1\":5", "\"VIA_ZONA_1\":" + malo);
            api.gardarBorrador(id, cuerpoConPuntos(puntos))
                    .andExpect(status().isBadRequest()).andExpect(content().json(invalido));
        }
        // Ni siquiera los valores válidos (ni los 16 bloques) se han guardado
        assertThat(puntosGuardados().values()).containsOnly(0);
        assertThat(numeros(TipoPrueba.BLOQUE)).isEmpty();
    }

    @Test
    void etiquetaDesconocidaSeRechazaYNoSeCreaNingunNivel() throws Exception {
        String puntos = PUNTOS.replace("{", "{\"intento_9\":3,");
        api.gardarBorrador(id, cuerpoConPuntos(puntos))
                .andExpect(status().isBadRequest())
                .andExpect(content().json(error("NIVEL_PUNTUACION_DESCONOCIDO")))
                .andExpect(jsonPath("$.campos.puntos").value("NIVEL_PUNTUACION_DESCONOCIDO"));
        assertThat(puntosGuardados()).hasSize(7);
        assertThat(puntosGuardados().values()).containsOnly(0);
    }

    @Test
    void sinPuntosOConPuntosQueNoSonUnObjetoSeRechaza() throws Exception {
        api.gardarBorrador(id, ClienteApi.config("Proba Bonobo", fecha, 2, 16, 10, null, api.version(id)))
                .andExpect(status().isBadRequest()).andExpect(content().json(error("PUNTOS_INVALIDOS")));
        api.gardarBorrador(id, cuerpoConPuntos("[]"))
                .andExpect(status().isBadRequest()).andExpect(content().json(error("PUNTOS_INVALIDOS")));
    }

    // --- Varios datos a la vez (RF11) ---

    @Test
    void dieciseisBloques51ViasPuntosNegativosYFechaDeAyerDanLosTresCodigosYNoGuardanNada()
            throws Exception {
        String ayer = LocalDate.now().minusDays(3).toString();
        String puntos = PUNTOS.replace("\"BLOQUE_INTENTO_1\":10", "\"BLOQUE_INTENTO_1\":-5");
        api.gardarBorrador(id, ClienteApi.config("Proba Bonobo", ayer, 2, 16, 51, puntos, api.version(id)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigos.length()").value(3))
                .andExpect(jsonPath("$.codigos[0]").value("FECHA_EVENTO_PASADA"))
                .andExpect(jsonPath("$.codigos[1]").value("NUMERO_PRUEBAS_EXCEDE_MAXIMO"))
                .andExpect(jsonPath("$.codigos[2]").value("PUNTOS_INVALIDOS"))
                .andExpect(jsonPath("$.campos.fechaEvento").value("FECHA_EVENTO_PASADA"))
                .andExpect(jsonPath("$.campos.numVias").value("NUMERO_PRUEBAS_EXCEDE_MAXIMO"))
                .andExpect(jsonPath("$.campos.puntos").value("PUNTOS_INVALIDOS"))
                .andExpect(jsonPath("$.campos.numBloques").doesNotExist());

        // nada guardado, tampoco los 16 bloques
        assertThat(numeros(TipoPrueba.BLOQUE)).isEmpty();
        assertThat(numeros(TipoPrueba.VIA)).isEmpty();
        assertThat(puntosGuardados().values()).containsOnly(0);
        assertThat(competicion().getFechaEvento()).hasToString(fecha);
    }

    @Test
    void elNombreDeOtraCompeticionMasCincuentaYUnaViasDaLosDosCodigos() throws Exception {
        Competicion otra = datos.crearCompeticion(org, "Copa", DatosPrueba.fechaFutura());
        api.gardarBorrador(id, ClienteApi.config("  " + otra.getNombre().toUpperCase(), fecha, 2, 16, 51,
                        PUNTOS, api.version(id)))
                .andExpect(status().isBadRequest())
                .andExpect(content().json(error("COMPETICION_DUPLICADA", "NUMERO_PRUEBAS_EXCEDE_MAXIMO")))
                .andExpect(jsonPath("$.campos.nombre").value("COMPETICION_DUPLICADA"))
                .andExpect(jsonPath("$.campos.numVias").value("NUMERO_PRUEBAS_EXCEDE_MAXIMO"));
        assertThat(nombreGuardado()).isEqualTo("Proba Bonobo");
    }

    @Test
    void soloDuplicadaEsUnConflicto409() throws Exception {
        Competicion otra = datos.crearCompeticion(org, "Copa", DatosPrueba.fechaFutura());
        api.gardarBorrador(id, ClienteApi.config(otra.getNombre(), fecha, 2, 16, 10, PUNTOS, api.version(id)))
                .andExpect(status().isConflict())
                .andExpect(content().json(error("COMPETICION_DUPLICADA")));
    }

    @Test
    void unNombreVacioNoSeComparaConNingunaOtraCompeticion() throws Exception {
        datos.crearCompeticion(org, "Copa", DatosPrueba.fechaFutura());
        api.gardarBorrador(id, ClienteApi.config("   ", fecha, 2, 16, 10, PUNTOS, api.version(id)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigos.length()").value(1))
                .andExpect(jsonPath("$.codigos[0]").value("NOMBRE_COMPETICION_VACIO"));
    }

    @Test
    void nombreDe101CaracteresEsDemasiadoLargo() throws Exception {
        api.gardarBorrador(id, ClienteApi.config("a".repeat(101), fecha, 2, 16, 10, PUNTOS, api.version(id)))
                .andExpect(status().isBadRequest())
                .andExpect(content().json(error("NOMBRE_COMPETICION_DEMASIADO_LARGO")));
    }

    @Test
    void enInscripcionAbiertaConUnEquipoDeDosIndividualMasFechaPasadaDaLosDosCodigos() throws Exception {
        api.abrirInscripcionCon(id, 6, 4, ClienteApi.PUNTOS_SAN_GRANITO_MAPA).andExpect(status().isOk());
        Competicion c = competicion();
        Categoria mixta = datos.crearCategoria(c, "Feminina");
        Equipo rocainomanas = datos.crearEquipoDirecto(c, mixta, "Rocainómanas", datos.codigoUnico());
        datos.crearParticipanteDirecto(rocainomanas, "Lucía", "4827");
        datos.crearParticipanteDirecto(rocainomanas, "Marta", "8901");

        String ayer = LocalDate.now().minusDays(3).toString();
        api.gardarEdicion(id, ClienteApi.config("Proba Bonobo", ayer, 1, 12, 4, PUNTOS, api.version(id)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigos.length()").value(2))
                .andExpect(jsonPath("$.campos.fechaEvento").value("FECHA_EVENTO_PASADA"))
                .andExpect(jsonPath("$.campos.personasPorEquipo").value("MODALIDAD_CON_EQUIPOS"));
        // no se guardan tampoco los 12 bloques
        assertThat(numeros(TipoPrueba.BLOQUE)).isEqualTo(de1a(6));
        assertThat(competicion().getPersonasPorEquipo()).isEqualTo((short) 2);
    }

    @Test
    void modalidadConEquiposSolaEsUnConflicto409() throws Exception {
        api.abrirInscripcionCon(id, 6, 4, null).andExpect(status().isOk());
        Competicion c = competicion();
        Equipo e = datos.crearEquipoDirecto(c, datos.crearCategoria(c, "Feminina"), "Rocainómanas",
                datos.codigoUnico());
        datos.crearParticipanteDirecto(e, "Lucía", "4827");
        datos.crearParticipanteDirecto(e, "Marta", "8901");

        api.gardarEdicion(id, ClienteApi.config("Proba Bonobo", fecha, 1, 6, 4, PUNTOS, api.version(id)))
                .andExpect(status().isConflict())
                .andExpect(content().json(error("MODALIDAD_CON_EQUIPOS")));
    }

    @Test
    void sinViasNiPuntosDelSegundoIntentoDaLosDosCodigos() throws Exception {
        String sinSegundo = PUNTOS.replace("\"BLOQUE_INTENTO_2\":8,", "");
        api.gardarBorrador(id, ClienteApi.config("Proba Bonobo", fecha, 2, 16, null, sinSegundo,
                        api.version(id)))
                .andExpect(status().isBadRequest())
                .andExpect(content().json(error("NUMERO_PRUEBAS_INVALIDO", "PUNTOS_INVALIDOS")))
                .andExpect(jsonPath("$.codigos.length()").value(2));
    }

    @Test
    void unCuerpoSoloConLaVersionDaUnCodigoPorCadaCampoYCincoCodigosDistintos() throws Exception {
        api.gardarBorrador(id, "{\"version\":" + api.version(id) + "}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.length()").value(7))
                .andExpect(jsonPath("$.campos.nombre").value("NOMBRE_COMPETICION_VACIO"))
                .andExpect(jsonPath("$.campos.fechaEvento").value("FECHA_EVENTO_INVALIDA"))
                .andExpect(jsonPath("$.campos.personasPorEquipo").value("MODALIDAD_INVALIDA"))
                .andExpect(jsonPath("$.campos.numBloques").value("NUMERO_PRUEBAS_INVALIDO"))
                .andExpect(jsonPath("$.campos.numVias").value("NUMERO_PRUEBAS_INVALIDO"))
                .andExpect(jsonPath("$.campos.numIntentos").value("NUMERO_NIVELES_INVALIDO"))
                .andExpect(jsonPath("$.campos.numZonas").value("NUMERO_NIVELES_INVALIDO"))
                // con los dos números de niveles inválidos no se mira "puntos"
                .andExpect(jsonPath("$.campos.puntos").doesNotExist())
                .andExpect(jsonPath("$.codigos.length()").value(5))
                .andExpect(content().json(error("NOMBRE_COMPETICION_VACIO", "FECHA_EVENTO_INVALIDA",
                        "MODALIDAD_INVALIDA", "NUMERO_PRUEBAS_INVALIDO", "NUMERO_NIVELES_INVALIDO")));
    }

    @Test
    void fechaImposibleOMalFormadaEsFechaEventoInvalida() throws Exception {
        for (String mala : new String[] {"\"2027-06-31\"", "\"mañana\"", "5"}) {
            api.gardarBorrador(id, cuerpoCon("fechaEvento", mala))
                    .andExpect(status().isBadRequest())
                    .andExpect(content().json(error("FECHA_EVENTO_INVALIDA")));
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"3", "0", "null", "\"dos\"", "1.5"})
    void modalidadDistintaDeUnoODosEsInvalida(String valor) throws Exception {
        api.gardarBorrador(id, cuerpoCon("personasPorEquipo", valor))
                .andExpect(status().isBadRequest()).andExpect(content().json(error("MODALIDAD_INVALIDA")));
    }

    // --- Cada modo ---

    @Test
    void configuracionSeAceptaEnBorradorYEnInscripcionAbierta() throws Exception {
        api.gardarEdicion(id, cuerpo(6, 4)).andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("BORRADOR"));

        api.abrirInscripcionCon(id, 6, 4, PUNTOS).andExpect(status().isOk());
        api.gardarEdicion(id, cuerpo(7, 4)).andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("INSCRIPCION_ABIERTA"))
                .andExpect(jsonPath("$.numBloques").value(7));
    }

    @Test
    void borradorEnInscripcionAbiertaDaNoEnBorradorYNoGuardaNadaAunqueLosDatosSeanValidos()
            throws Exception {
        api.abrirInscripcionCon(id, 6, 4, PUNTOS).andExpect(status().isOk());

        api.gardarBorrador(id, ClienteApi.config("Otro nombre", fecha, 2, 12, 8, PUNTOS, api.version(id)))
                .andExpect(status().isConflict())
                .andExpect(content().json(error("COMPETICION_NO_EN_BORRADOR"), true));
        assertThat(nombreGuardado()).isEqualTo("Proba Bonobo");
        assertThat(numeros(TipoPrueba.BLOQUE)).isEqualTo(de1a(6));
    }

    @Test
    void borradorEnInscripcionAbiertaConCincuentaYUnaViasDaSoloNoEnBorrador() throws Exception {
        api.abrirInscripcionCon(id, 6, 4, PUNTOS).andExpect(status().isOk());
        api.gardarBorrador(id, cuerpo(16, 51))
                .andExpect(status().isConflict())
                .andExpect(content().json(error("COMPETICION_NO_EN_BORRADOR"), true));
    }

    @ParameterizedTest
    @ValueSource(strings = {"EN_CURSO", "FINALIZADA"})
    void losTresGuardadosEnCursoOFinalizadaDanConfiguracionBloqueada(String estado) throws Exception {
        datos.ponerEstado(competicion(), EstadoCompeticion.valueOf(estado));
        String bloqueada = error("CONFIGURACION_BLOQUEADA");

        api.gardarBorrador(id, cuerpo(6, 4)).andExpect(status().isConflict()).andExpect(content().json(bloqueada));
        api.gardarEdicion(id, cuerpo(6, 4)).andExpect(status().isConflict()).andExpect(content().json(bloqueada));
        api.abrirInscripcion(id, cuerpo(6, 4)).andExpect(status().isConflict()).andExpect(content().json(bloqueada));
        // el bloqueo va antes que la validación de los datos
        api.gardarEdicion(id, "{\"version\":0}").andExpect(status().isConflict())
                .andExpect(content().json(bloqueada, true));
        assertThat(nombreGuardado()).isEqualTo("Proba Bonobo");
    }

    // --- Seguridad (RF4 de la 001 y RF11) ---

    @Test
    void otraOrganizacionRecibe404EnLosTresGuardados() throws Exception {
        Organizacion otra = datos.crearOrganizacion("otra");
        ClienteApi ajeno = new ClienteApi(mvc,
                datos.token(datos.crearUsuario(otra, Rol.ORGANIZADOR, true, "clave")));
        String cuerpo = cuerpo(6, 4);
        String noEncontrada = error("COMPETICION_NO_ENCONTRADA");

        ajeno.gardarBorrador(id, cuerpo).andExpect(status().isNotFound()).andExpect(content().json(noEncontrada));
        ajeno.gardarEdicion(id, cuerpo).andExpect(status().isNotFound()).andExpect(content().json(noEncontrada));
        ajeno.abrirInscripcion(id, cuerpo).andExpect(status().isNotFound()).andExpect(content().json(noEncontrada));
        assertThat(numeros(TipoPrueba.BLOQUE)).isEmpty();
    }

    @Test
    void unMonitorRecibe403YSinTokenSeRecibe401() throws Exception {
        ClienteApi monitor = new ClienteApi(mvc,
                datos.token(datos.crearUsuario(org, Rol.MONITOR, true, "clave")));
        String cuerpo = cuerpo(6, 4);
        monitor.gardarBorrador(id, cuerpo).andExpect(status().isForbidden());
        monitor.gardarEdicion(id, cuerpo).andExpect(status().isForbidden());
        monitor.abrirInscripcion(id, cuerpo).andExpect(status().isForbidden());

        for (HttpMethod metodo : new HttpMethod[] {HttpMethod.PUT, HttpMethod.POST}) {
            String ruta = metodo == HttpMethod.PUT ? "/borrador" : "/abrir-inscripcion";
            ResultActions sinToken = mvc.perform(request(metodo, "/api/competiciones/" + id + ruta)
                    .contentType(MediaType.APPLICATION_JSON).content(cuerpo));
            sinToken.andExpect(status().isUnauthorized());
        }
    }

    // --- Índice único como garantía final (D4) ---

    @Test
    void unaInsercionDirectaQueChocaConElIndiceDeNombreSeTraduceACompeticionDuplicadaSola() {
        Competicion primera = datos.crearCompeticion(org, "Copa", DatosPrueba.fechaFutura());
        DataIntegrityViolationException e = assertThrows(DataIntegrityViolationException.class,
                () -> competiciones.saveAndFlush(new Competicion(org,
                        "  " + primera.getNombre().toUpperCase(), DatosPrueba.fechaFutura())));

        ResponseEntity<ErrorRespuesta> respuesta = new ManejadorErrores().integridad(e);
        assertThat(respuesta.getStatusCode().value()).isEqualTo(409);
        assertThat(respuesta.getBody().codigos()).containsExactly("COMPETICION_DUPLICADA");
        assertThat(respuesta.getBody().campos()).containsExactly(
                Map.entry("nombre", "COMPETICION_DUPLICADA"));
    }
}
