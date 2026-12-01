package com.klasifika;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.klasifika.config.LimpiezaFlywayTest;
import com.klasifika.entity.Competicion;
import com.klasifika.entity.EstadoCompeticion;
import com.klasifika.entity.Organizacion;
import com.klasifika.entity.Rol;
import com.klasifika.repository.CompeticionRepository;
import com.klasifika.service.AccesoCompeticion;
import java.time.LocalDate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** RF13, RF15, RF16, RF17, RF31 y RF34 (en las operaciones de competición de T4). */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({LimpiezaFlywayTest.class, DatosPrueba.class})
class CompeticionIT {

    /** Fecha de evento válida hoy y en el futuro: la de hoy más un año (no una fecha fija). */
    private static final String FECHA = DatosPrueba.fechaFutura().toString();

    @Autowired private MockMvc mvc;
    @Autowired private DatosPrueba datos;
    @Autowired private CompeticionRepository competiciones;
    @Autowired private AccesoCompeticion acceso;

    private Organizacion org;
    private String token;

    @BeforeEach
    void preparar() {
        org = datos.crearOrganizacion("bonobo");
        token = datos.token(datos.crearUsuario(org, Rol.ORGANIZADOR, true, "clave"));
    }

    private ResultActions crear(String tokenUsado, String json) throws Exception {
        return mvc.perform(post("/api/competiciones")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenUsado)
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private ResultActions configurar(String tokenUsado, Object id, String json) throws Exception {
        return mvc.perform(put("/api/competiciones/" + id + "/configuracion")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenUsado)
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private ResultActions borrador(String tokenUsado, Object id, String json) throws Exception {
        return mvc.perform(put("/api/competiciones/" + id + "/borrador")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenUsado)
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private Competicion existente(String nombre) {
        return datos.crearCompeticion(org, nombre, DatosPrueba.fechaFutura());
    }

    // --- Crear (RF13, RF31) ---

    @Test
    void crearDejaBorradorPorParejasConLosSieteNivelesACero() throws Exception {
        crear(token, "{\"nombre\":\"  San Granito 2027 \",\"fechaEvento\":\"" + FECHA + "\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.nombre").value("San Granito 2027"))
                .andExpect(jsonPath("$.fechaEvento").value(FECHA))
                .andExpect(jsonPath("$.estado").value("BORRADOR"))
                .andExpect(jsonPath("$.personasPorEquipo").value(2))
                .andExpect(jsonPath("$.clasificacionOculta").value(false))
                .andExpect(jsonPath("$.numBloques").value(0))
                .andExpect(jsonPath("$.numVias").value(0))
                .andExpect(jsonPath("$.numIntentos").value(3))
                .andExpect(jsonPath("$.numZonas").value(3))
                .andExpect(jsonPath("$.categorias.length()").value(0))
                .andExpect(jsonPath("$.puntuaciones.length()").value(7))
                .andExpect(jsonPath("$.puntuaciones[0].etiqueta").value("BLOQUE_INTENTO_1"))
                .andExpect(jsonPath("$.puntuaciones[2].etiqueta").value("BLOQUE_INTENTO_3"))
                .andExpect(jsonPath("$.puntuaciones[3].etiqueta").value("VIA_ZONA_1"))
                .andExpect(jsonPath("$.puntuaciones[6].etiqueta").value("VIA_SIN_ZONA"))
                .andExpect(jsonPath("$.puntuaciones[6].tipoPrueba").value("VIA"))
                .andExpect(jsonPath("$.puntuaciones[6].orden").value(4))
                .andExpect(jsonPath("$.puntuaciones[?(@.puntos != 0)]").isEmpty());
    }

    @Test
    void laCompeticionCreadaApareceEnElListado() throws Exception {
        crear(token, "{\"nombre\":\"San Granito 2027\",\"fechaEvento\":\"" + FECHA + "\"}")
                .andExpect(status().isCreated());
        mvc.perform(get("/api/competiciones").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].estado").value("BORRADOR"));
    }

    @Test
    void nombreVacioOSoloEspaciosEsInvalido() throws Exception {
        crear(token, "{\"nombre\":\"   \",\"fechaEvento\":\"" + FECHA + "\"}")
                .andExpect(status().isBadRequest())
                .andExpect(content().json("{\"codigos\":[\"NOMBRE_COMPETICION_VACIO\"]}"));
        crear(token, "{\"fechaEvento\":\"" + FECHA + "\"}")
                .andExpect(status().isBadRequest())
                .andExpect(content().json("{\"codigos\":[\"NOMBRE_COMPETICION_VACIO\"]}"));
    }

    @Test
    void nombreDe101CaracteresEsDemasiadoLargoYDe100SeAcepta() throws Exception {
        crear(token, "{\"nombre\":\"" + "a".repeat(101) + "\",\"fechaEvento\":\"" + FECHA + "\"}")
                .andExpect(status().isBadRequest())
                .andExpect(content().json("{\"codigos\":[\"NOMBRE_COMPETICION_DEMASIADO_LARGO\"]}"));
        crear(token, "{\"nombre\":\"" + "a".repeat(100) + "\",\"fechaEvento\":\"" + FECHA + "\"}")
                .andExpect(status().isCreated());
    }

    @Test
    void nombreRepetidoSinDistinguirMayusculasNiEspaciosDaDuplicadaPeroOtraOrganizacionPuede()
            throws Exception {
        crear(token, "{\"nombre\":\"San Granito 2027\",\"fechaEvento\":\"" + FECHA + "\"}")
                .andExpect(status().isCreated());
        crear(token, "{\"nombre\":\"san granito 2027 \",\"fechaEvento\":\"" + FECHA + "\"}")
                .andExpect(status().isConflict())
                .andExpect(content().json("{\"codigos\":[\"COMPETICION_DUPLICADA\"]}"));

        Organizacion otra = datos.crearOrganizacion("otra");
        String tokenOtra = datos.token(datos.crearUsuario(otra, Rol.ORGANIZADOR, true, "clave"));
        crear(tokenOtra, "{\"nombre\":\"San Granito 2027\",\"fechaEvento\":\"" + FECHA + "\"}")
                .andExpect(status().isCreated());
    }

    @Test
    void fechaAusenteImposibleOMalFormadaDaFechaEventoInvalida() throws Exception {
        String esperado = "{\"codigos\":[\"FECHA_EVENTO_INVALIDA\"]}";
        crear(token, "{\"nombre\":\"A\"}")
                .andExpect(status().isBadRequest()).andExpect(content().json(esperado));
        crear(token, "{\"nombre\":\"A\",\"fechaEvento\":\"2027-06-31\"}")
                .andExpect(status().isBadRequest()).andExpect(content().json(esperado));
        crear(token, "{\"nombre\":\"A\",\"fechaEvento\":\"mañana\"}")
                .andExpect(status().isBadRequest()).andExpect(content().json(esperado));
    }

    @Test
    void nombreYFechaInvalidosDevuelvenLosDosCodigos() throws Exception {
        crear(token, "{\"nombre\":\"\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigos.length()").value(2))
                .andExpect(jsonPath("$.codigos[0]").value("NOMBRE_COMPETICION_VACIO"))
                .andExpect(jsonPath("$.codigos[1]").value("FECHA_EVENTO_INVALIDA"));
    }

    @Test
    void jsonMalFormadoDaPeticionInvalidaYNoUn500() throws Exception {
        crear(token, "{\"nombre\":")
                .andExpect(status().isBadRequest())
                .andExpect(content().json("{\"codigos\":[\"PETICION_INVALIDA\"]}"));
        crear(token, "")
                .andExpect(status().isBadRequest())
                .andExpect(content().json("{\"codigos\":[\"PETICION_INVALIDA\"]}"));
    }

    // --- Consultar (RF15, RF17) ---

    @Test
    void obtenerDevuelveElDetalle() throws Exception {
        Competicion c = existente("San Granito");
        mvc.perform(get("/api/competiciones/" + c.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(c.getId()))
                .andExpect(jsonPath("$.estado").value("BORRADOR"))
                .andExpect(jsonPath("$.personasPorEquipo").value(2));
    }

    @Test
    void otraOrganizacionRecibe404EnGetYEnLosGuardados() throws Exception {
        Competicion c = existente("San Granito");
        Organizacion otra = datos.crearOrganizacion("otra");
        String tokenOtra = datos.token(datos.crearUsuario(otra, Rol.ORGANIZADOR, true, "clave"));
        String esperado = "{\"codigos\":[\"COMPETICION_NO_ENCONTRADA\"]}";

        mvc.perform(get("/api/competiciones/" + c.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenOtra))
                .andExpect(status().isNotFound()).andExpect(content().json(esperado));
        String robada = ClienteApi.config("Robada", FECHA, 2, 6, 4, ClienteApi.PUNTOS_SAN_GRANITO_MAPA, 0L);
        configurar(tokenOtra, c.getId(), robada)
                .andExpect(status().isNotFound()).andExpect(content().json(esperado));
        borrador(tokenOtra, c.getId(), robada)
                .andExpect(status().isNotFound()).andExpect(content().json(esperado));
        assertThat(competiciones.findById(c.getId()).orElseThrow().getNombre())
                .isEqualTo(c.getNombre());
    }

    @Test
    void competicionInexistenteOIdNoNumericoDan404() throws Exception {
        String esperado = "{\"codigos\":[\"COMPETICION_NO_ENCONTRADA\"]}";
        mvc.perform(get("/api/competiciones/999999999")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNotFound()).andExpect(content().json(esperado));
        mvc.perform(get("/api/competiciones/abc")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNotFound()).andExpect(content().json(esperado));
    }

    // --- Guardar la configuración (RF11, RF16, RF34; antes PUT /{id}, ahora /configuracion y /borrador) ---

    /** Cuerpo completo del guardado único con los datos dados y la versión actual. */
    private String completo(Competicion c, String nombre, String fecha, Object personas) throws Exception {
        long version = new com.fasterxml.jackson.databind.ObjectMapper().readTree(
                mvc.perform(get("/api/competiciones/" + c.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                        .andReturn().getResponse().getContentAsString()).get("version").asLong();
        return ClienteApi.config(nombre, fecha, personas == null ? null : (Integer) personas, 6, 4,
                ClienteApi.PUNTOS_SAN_GRANITO_MAPA, version);
    }

    @Test
    void actualizarCambiaNombreFechaYModalidad() throws Exception {
        Competicion c = existente("San Granito");
        String otraFecha = DatosPrueba.fechaFutura().plusDays(12).toString();
        configurar(token, c.getId(), completo(c, " Copa Bonobo ", otraFecha, 1))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").value("Copa Bonobo"))
                .andExpect(jsonPath("$.fechaEvento").value(otraFecha))
                .andExpect(jsonPath("$.personasPorEquipo").value(1));
        Competicion guardada = competiciones.findById(c.getId()).orElseThrow();
        assertThat(guardada.getNombre()).isEqualTo("Copa Bonobo");
        assertThat(guardada.getPersonasPorEquipo()).isEqualTo((short) 1);
    }

    @Test
    void editarEnInscripcionAbiertaEstaPermitido() throws Exception {
        Competicion c = existente("San Granito");
        c.setEstado(EstadoCompeticion.INSCRIPCION_ABIERTA);
        competiciones.save(c);
        configurar(token, c.getId(), completo(c, "Nuevo nombre", FECHA, 2))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("INSCRIPCION_ABIERTA"))
                .andExpect(jsonPath("$.nombre").value("Nuevo nombre"));
    }

    @Test
    void modalidadDistintaDeUnoODosEsInvalida() throws Exception {
        Competicion c = existente("San Granito");
        String esperado = "{\"codigos\":[\"MODALIDAD_INVALIDA\"]}";
        String base = completo(c, "X", FECHA, 2);
        for (String valor : new String[] {"3", "0", "null", "\"dos\"", "1.5"}) {
            configurar(token, c.getId(), base.replace("\"personasPorEquipo\":2", "\"personasPorEquipo\":" + valor))
                    .andExpect(status().isBadRequest()).andExpect(content().json(esperado));
        }
        configurar(token, c.getId(), completo(c, "X", FECHA, null))
                .andExpect(status().isBadRequest()).andExpect(content().json(esperado));
    }

    @Test
    void guardarValidaNombreYFechaComoCrearYDevuelveLosCodigosConSuCampo() throws Exception {
        Competicion c = existente("San Granito");
        configurar(token, c.getId(), completo(c, " ", "2027-06-31", 2))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigos.length()").value(2))
                .andExpect(jsonPath("$.codigos[0]").value("NOMBRE_COMPETICION_VACIO"))
                .andExpect(jsonPath("$.codigos[1]").value("FECHA_EVENTO_INVALIDA"))
                .andExpect(jsonPath("$.campos.nombre").value("NOMBRE_COMPETICION_VACIO"))
                .andExpect(jsonPath("$.campos.fechaEvento").value("FECHA_EVENTO_INVALIDA"));
        configurar(token, c.getId(), completo(c, " ", null, 2))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigos.length()").value(2))
                .andExpect(jsonPath("$.codigos[0]").value("NOMBRE_COMPETICION_VACIO"))
                .andExpect(jsonPath("$.codigos[1]").value("FECHA_EVENTO_INVALIDA"));
    }

    @Test
    void renombrarAOtraExistenteDaDuplicadaPeroConservarElPropioNombreNo() throws Exception {
        Competicion a = existente("Copa A");
        Competicion b = existente("Copa B");
        configurar(token, b.getId(), completo(b, "  " + a.getNombre().toUpperCase(), FECHA, 2))
                .andExpect(status().isConflict())
                .andExpect(content().json("{\"codigos\":[\"COMPETICION_DUPLICADA\"]}"))
                .andExpect(jsonPath("$.campos.nombre").value("COMPETICION_DUPLICADA"));
        // Guardar con su propio nombre (distinto en mayúsculas) no es un duplicado
        configurar(token, b.getId(), completo(b, b.getNombre().toUpperCase(),
                DatosPrueba.fechaFutura().plusDays(1).toString(), 2))
                .andExpect(status().isOk());
    }

    @Test
    void enCursoYFinalizadaBloqueanLosGuardadosAunqueLosDatosSeanInvalidos() throws Exception {
        Competicion c = existente("San Granito");
        String bloqueada = "{\"codigos\":[\"CONFIGURACION_BLOQUEADA\"]}";
        for (EstadoCompeticion estado : new EstadoCompeticion[] {
                EstadoCompeticion.EN_CURSO, EstadoCompeticion.FINALIZADA}) {
            c.setEstado(estado);
            competiciones.save(c);
            configurar(token, c.getId(), completo(c, "Otro", FECHA, 2))
                    .andExpect(status().isConflict()).andExpect(content().json(bloqueada));
            // El bloqueo se comprueba antes que la validación
            configurar(token, c.getId(), "{\"nombre\":\"\",\"personasPorEquipo\":7,\"version\":0}")
                    .andExpect(status().isConflict()).andExpect(content().json(bloqueada));
            borrador(token, c.getId(), completo(c, "Otro", FECHA, 2))
                    .andExpect(status().isConflict()).andExpect(content().json(bloqueada));
        }
        assertThat(competiciones.findById(c.getId()).orElseThrow().getNombre())
                .isEqualTo(c.getNombre());
    }

    @Test
    void cargarParaModificarUsaBloqueoPesimistaYPorTantoExigeTransaccion() {
        Competicion c = existente("San Granito");
        // SELECT ... FOR UPDATE solo es posible dentro de una transacción; sin ella JPA lo rechaza
        assertThrows(RuntimeException.class,
                () -> acceso.cargarParaModificar(org.getId(), c.getId()));
    }
}
