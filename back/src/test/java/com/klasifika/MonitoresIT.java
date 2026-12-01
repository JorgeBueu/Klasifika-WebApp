package com.klasifika;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.klasifika.config.LimpiezaFlywayTest;
import com.klasifika.entity.Categoria;
import com.klasifika.entity.Competicion;
import com.klasifika.entity.Equipo;
import com.klasifika.entity.Organizacion;
import com.klasifika.entity.Participante;
import com.klasifika.entity.Prueba;
import com.klasifika.entity.Rol;
import com.klasifika.entity.TipoPrueba;
import com.klasifika.entity.Usuario;
import com.klasifika.repository.CategoriaRepository;
import com.klasifika.repository.CompeticionRepository;
import com.klasifika.repository.PruebaRepository;
import com.klasifika.repository.UsuarioRepository;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.PlatformTransactionManager;

/**
 * RF2 a RF4 y RF9 (servidor): alta, cambio de contraseña, eliminación y lista de monitores, con sus
 * permisos y el orden de errores de RF33. Los nombres de usuario llevan un sufijo aleatorio porque
 * son únicos en toda la base y esta no se vacía entre clases de test.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({LimpiezaFlywayTest.class, DatosPrueba.class})
class MonitoresIT {

    private static final ObjectMapper JSON = new ObjectMapper();
    private static final String NO_AUTORIZADO = "{\"codigos\":[\"NO_AUTORIZADO\"]}";
    private static final String NO_AUTENTICADO = "{\"codigos\":[\"NO_AUTENTICADO\"]}";

    @Autowired private MockMvc mvc;
    @Autowired private DatosPrueba datos;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private UsuarioRepository usuarios;
    @Autowired private CompeticionRepository competiciones;
    @Autowired private CategoriaRepository categorias;
    @Autowired private PruebaRepository pruebas;
    @Autowired private PlatformTransactionManager txManager;

    private Organizacion org;
    private Usuario organizador;
    private ClienteApi api;
    private ExecutorService hilos;

    @BeforeEach
    void preparar() {
        hilos = Executors.newFixedThreadPool(2);
        org = datos.crearOrganizacion("bonobo");
        organizador = datos.crearUsuario(org, Rol.ORGANIZADOR, true, "clave");
        api = new ClienteApi(mvc, datos.token(organizador));
    }

    @AfterEach
    void cerrar() {
        hilos.shutdownNow();
    }

    // --- preparación ---

    private static String nombre(String base) {
        return base + UUID.randomUUID().toString().substring(0, 8);
    }

    /** Competición con 4 bloques y 3 vías en el estado dado (BORRADOR no tiene pruebas hasta abrirla). */
    private long competicion(String estado) throws Exception {
        long id = api.crearCompeticion("San Granito " + UUID.randomUUID().toString().substring(0, 6));
        if (estado.equals("BORRADOR")) {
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

    private List<Prueba> vias(long compId) {
        return pruebas.findByCompeticionIdAndTipoOrderByNumeroAsc(compId, TipoPrueba.VIA);
    }

    private Participante participante(long compId) {
        Competicion comp = competiciones.findById(compId).orElseThrow();
        Categoria mixta = categorias.findByCompeticionIdOrderByIdAsc(compId).get(0);
        Equipo equipo = datos.crearEquipoDirecto(comp, mixta, "Rocainómanas", datos.codigoUnico());
        return datos.crearParticipanteDirecto(equipo, "Marta", "8901");
    }

    private Long monitorDeVia(Prueba via) {
        return jdbc.queryForObject("select monitor_id from prueba where id = ?", Long.class, via.getId());
    }

    private boolean existeUsuario(Long id) {
        return jdbc.queryForObject("select count(*) from usuario where id = ?", Integer.class, id) == 1;
    }

    private long idCreado(MockHttpServletResponse r) throws Exception {
        return JSON.readTree(r.getContentAsString()).get("id").asLong();
    }

    private ClienteApi como(Usuario u) {
        return new ClienteApi(mvc, datos.token(u));
    }

    // --- alta (RF2) ---

    @Test
    void altaEnCualquierEstadoDeLaCompeticionDa201ConHashBcrypt() throws Exception {
        for (String estado : List.of("BORRADOR", "INSCRIPCION_ABIERTA", "EN_CURSO", "FINALIZADA")) {
            competicion(estado);
            String usuario = nombre("uxia");

            MockHttpServletResponse r = api.crearMonitor(usuario, "Uxía Pérez", "clave-de-uxia")
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.nombreUsuario").value(usuario))
                    .andExpect(jsonPath("$.nombreCompleto").value("Uxía Pérez"))
                    .andExpect(jsonPath("$.contrasena").doesNotExist())
                    .andReturn().getResponse();

            Long id = idCreado(r);
            assertThat(jdbc.queryForObject("select rol from usuario where id = ?", String.class, id))
                    .isEqualTo("MONITOR");
            assertThat(jdbc.queryForObject("select organizacion_id from usuario where id = ?", Long.class, id))
                    .isEqualTo(org.getId());
            assertThat(jdbc.queryForObject("select activo from usuario where id = ?", Boolean.class, id)).isTrue();
            String hash = jdbc.queryForObject("select hash_contrasena from usuario where id = ?", String.class, id);
            assertThat(hash).isNotEqualTo("clave-de-uxia").startsWith("$2");
        }
    }

    @Test
    void usuarioYNombreSeRecortanYLaContrasenaNo() throws Exception {
        String usuario = nombre("uxia");
        api.crearMonitor("  " + usuario + " ", " Uxía Pérez ", "  clave con espacios ")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.nombreUsuario").value(usuario))
                .andExpect(jsonPath("$.nombreCompleto").value("Uxía Pérez"));

        // la contraseña con espacios en los extremos es la que vale
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombreUsuario\":\"" + usuario + "\",\"contrasena\":\"  clave con espacios \"}"))
                .andExpect(status().isOk());
    }

    @Test
    void usuarioNombreYContrasenaVaciosDanLosTresCodigosJuntosYPorCampo() throws Exception {
        api.crearMonitor("", "", "1234567").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigos[0]").value("USUARIO_VACIO"))
                .andExpect(jsonPath("$.codigos[1]").value("NOMBRE_MONITOR_VACIO"))
                .andExpect(jsonPath("$.codigos[2]").value("CONTRASENA_DEMASIADO_CORTA"))
                .andExpect(jsonPath("$.codigos.length()").value(3))
                .andExpect(jsonPath("$.campos.nombreUsuario").value("USUARIO_VACIO"))
                .andExpect(jsonPath("$.campos.nombreCompleto").value("NOMBRE_MONITOR_VACIO"))
                .andExpect(jsonPath("$.campos.contrasena").value("CONTRASENA_DEMASIADO_CORTA"));

        // campos que ni llegan en el cuerpo
        api.enviar(HttpMethod.POST, "/api/monitores", "{}")
                .andExpect(status().isBadRequest())
                .andExpect(content().json("{\"codigos\":[\"USUARIO_VACIO\",\"NOMBRE_MONITOR_VACIO\","
                        + "\"CONTRASENA_DEMASIADO_CORTA\"]}"));
    }

    @Test
    void contrasenaLargaEnBytesDa400ConSuCodigo() throws Exception {
        api.crearMonitor(nombre("uxia"), "Uxía", "ñ".repeat(37)).andExpect(status().isBadRequest())
                .andExpect(content().json("{\"codigos\":[\"CONTRASENA_DEMASIADO_LARGA\"]}"));
        api.crearMonitor(nombre("uxia"), "Uxía", "a".repeat(72)).andExpect(status().isCreated());
    }

    @Test
    void usuarioConOtraMayusculaYEspaciosEsDuplicadoTambienFrenteAUnOrganizador() throws Exception {
        String usuario = nombre("uxia");
        api.crearMonitor(usuario, "Uxía", "clave-de-uxia").andExpect(status().isCreated());

        api.crearMonitor(" " + usuario.toUpperCase() + " ", "Otra Uxía", "clave-de-uxia")
                .andExpect(status().isConflict())
                .andExpect(content().json("{\"codigos\":[\"USUARIO_DUPLICADO\"]}"));
        // el organizador existente (u-xxxx) también ocupa su nombre
        api.crearMonitor(organizador.getNombreUsuario().toUpperCase(), "Otro", "clave-de-otro")
                .andExpect(status().isConflict())
                .andExpect(content().json("{\"codigos\":[\"USUARIO_DUPLICADO\"]}"));
        // los datos erróneos van antes que el duplicado (RF33)
        api.crearMonitor(usuario, "", "clave-de-uxia").andExpect(status().isBadRequest())
                .andExpect(content().json("{\"codigos\":[\"NOMBRE_MONITOR_VACIO\"]}"));
    }

    @Test
    void dosAltasSimultaneasConElMismoUsuarioDejanUnaCreadaYLaOtraRechazadaSinError500() throws Exception {
        long compId = competicion("BORRADOR");
        String usuario = nombre("brais");
        var coordinador = new CoordinadorBloqueo(hilos, txManager, competiciones, jdbc);

        // A inserta su monitor y no confirma; B (alta por la API) llega, pasa la comprobación previa
        // (no ve la fila sin confirmar) y queda parada en el índice único hasta que A confirma
        var b = coordinador.coordinarTrasCambio(compId,
                () -> usuarios.saveAndFlush(new Usuario(org, usuario, "hash", "Brais", Rol.MONITOR)),
                () -> api.crearMonitor(usuario.toUpperCase(), "Brais Dos", "clave-de-brais")
                        .andReturn().getResponse());

        assertThat(b.error()).isNull();
        assertThat(b.valor().getStatus()).isEqualTo(409);
        assertThat(b.valor().getContentAsString()).isEqualTo("{\"codigos\":[\"USUARIO_DUPLICADO\"]}");
        assertThat(jdbc.queryForObject("select count(*) from usuario where lower(trim(nombre_usuario)) = ?",
                Integer.class, usuario)).isEqualTo(1);
    }

    // --- lista ---

    @Test
    void laListaTraeSoloLosMonitoresDeLaOrganizacionOrdenadosPorNombre() throws Exception {
        Usuario brais = datos.crearMonitor(org, nombre("brais"));
        Usuario anxo = datos.crearMonitor(org, nombre("anxo"));
        datos.crearMonitor(datos.crearOrganizacion("otra"), nombre("ajena"));

        String cuerpo = api.monitores().andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        JsonNode lista = JSON.readTree(cuerpo);

        // el organizador no sale; el orden es por nombre completo ("Monitor anxo..." antes que "Monitor brais...")
        assertThat(lista).hasSize(2);
        assertThat(lista.get(0).get("id").asLong()).isEqualTo(anxo.getId());
        assertThat(lista.get(1).get("id").asLong()).isEqualTo(brais.getId());
        assertThat(lista.get(0).has("hashContrasena")).isFalse();
    }

    // --- cambio de contraseña (RF3) ---

    @Test
    void cambiarLaContrasenaHaceValerLaNuevaYNoLaVieja() throws Exception {
        String usuario = nombre("uxia");
        long id = idCreado(api.crearMonitor(usuario, "Uxía", "clave-vieja-1").andExpect(status().isCreated())
                .andReturn().getResponse());
        String tokenAnterior = JSON.readTree(mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombreUsuario\":\"" + usuario + "\",\"contrasena\":\"clave-vieja-1\"}"))
                .andReturn().getResponse().getContentAsString()).get("token").asText();

        api.cambiarContrasena(id, "clave-nueva-2").andExpect(status().isNoContent());

        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombreUsuario\":\"" + usuario + "\",\"contrasena\":\"clave-nueva-2\"}"))
                .andExpect(status().isOk());
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombreUsuario\":\"" + usuario + "\",\"contrasena\":\"clave-vieja-1\"}"))
                .andExpect(status().isUnauthorized());
        // la sesión abierta no se cierra (RF12 de la 001): el token sigue siendo válido (403, no 401)
        mvc.perform(get("/api/monitores").header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenAnterior))
                .andExpect(status().isForbidden()).andExpect(content().string(NO_AUTORIZADO));
    }

    @Test
    void cambiarLaContrasenaTambienEsPosibleConLaCompeticionFinalizada() throws Exception {
        competicion("FINALIZADA");
        Usuario monitor = datos.crearMonitor(org, nombre("uxia"));

        api.cambiarContrasena(monitor.getId(), "clave-nueva-2").andExpect(status().isNoContent());
    }

    @Test
    void contrasenaNuevaConLasReglasDelAlta() throws Exception {
        Usuario monitor = datos.crearMonitor(org, nombre("uxia"));
        String hashAntes = jdbc.queryForObject("select hash_contrasena from usuario where id = ?", String.class,
                monitor.getId());

        api.cambiarContrasena(monitor.getId(), "1234567").andExpect(status().isBadRequest())
                .andExpect(content().json("{\"codigos\":[\"CONTRASENA_DEMASIADO_CORTA\"]}"));
        api.cambiarContrasena(monitor.getId(), "ñ".repeat(37)).andExpect(status().isBadRequest())
                .andExpect(content().json("{\"codigos\":[\"CONTRASENA_DEMASIADO_LARGA\"]}"));
        assertThat(jdbc.queryForObject("select hash_contrasena from usuario where id = ?", String.class,
                monitor.getId())).isEqualTo(hashAntes);
    }

    // --- eliminar (RF4) ---

    @Test
    void eliminarSinResultadosDa204YDejaSusViasSinMonitorTambienLasDeUnaFinalizada() throws Exception {
        long enCurso = competicion("EN_CURSO");
        long finalizada = competicion("FINALIZADA");
        Usuario monitor = datos.crearMonitor(org, nombre("brais"));
        Prueba v1 = datos.asignarVia(vias(enCurso).get(0), monitor);
        Prueba v2 = datos.asignarVia(vias(finalizada).get(1), monitor);
        assertThat(monitorDeVia(v1)).isEqualTo(monitor.getId());

        api.eliminarMonitor(monitor.getId()).andExpect(status().isNoContent());

        assertThat(existeUsuario(monitor.getId())).isFalse();
        assertThat(monitorDeVia(v1)).isNull();
        assertThat(monitorDeVia(v2)).isNull();
    }

    @Test
    void conUnResultadoSuyoDa409MonitorConResultadosYNoCambiaNada() throws Exception {
        long enCurso = competicion("EN_CURSO");
        Usuario monitor = datos.crearMonitor(org, nombre("uxia"));
        Prueba via = datos.asignarVia(vias(enCurso).get(0), monitor);
        datos.crearResultado(participante(enCurso), via, "VIA_ZONA_2", monitor);

        api.eliminarMonitor(monitor.getId()).andExpect(status().isConflict())
                .andExpect(content().json("{\"codigos\":[\"MONITOR_CON_RESULTADOS\"]}"));

        assertThat(existeUsuario(monitor.getId())).isTrue();
        assertThat(monitorDeVia(via)).isEqualTo(monitor.getId());
    }

    @Test
    void siElResultadoLoRegistroOtroAutorElMonitorYaSePuedeEliminar() throws Exception {
        long enCurso = competicion("EN_CURSO");
        Usuario monitor = datos.crearMonitor(org, nombre("uxia"));
        Prueba via = datos.asignarVia(vias(enCurso).get(0), monitor);
        datos.crearResultado(participante(enCurso), via, "VIA_ZONA_2", organizador);

        api.eliminarMonitor(monitor.getId()).andExpect(status().isNoContent());
    }

    @Test
    void monitorDeOtraOrganizacionUnOrganizadorOUnIdInexistenteDanMonitorNoEncontrado() throws Exception {
        Usuario ajeno = datos.crearMonitor(datos.crearOrganizacion("otra"), nombre("ajeno"));
        Usuario otroOrganizador = datos.crearUsuario(org, Rol.ORGANIZADOR, true, "clave");
        String noEncontrado = "{\"codigos\":[\"MONITOR_NO_ENCONTRADO\"]}";

        for (Long id : new Long[] {ajeno.getId(), otroOrganizador.getId(), Long.MAX_VALUE}) {
            api.cambiarContrasena(id, "clave-nueva-2").andExpect(status().isNotFound())
                    .andExpect(content().json(noEncontrado));
            api.eliminarMonitor(id).andExpect(status().isNotFound()).andExpect(content().json(noEncontrado));
        }
        api.eliminarMonitor("abc").andExpect(status().isNotFound()).andExpect(content().json(noEncontrado));
        assertThat(existeUsuario(ajeno.getId())).isTrue();
        assertThat(existeUsuario(otroOrganizador.getId())).isTrue();
    }

    @Test
    void elMonitorInexistenteVaAntesQueLaContrasenaMala() throws Exception {
        api.cambiarContrasena(Long.MAX_VALUE, "1").andExpect(status().isNotFound())
                .andExpect(content().json("{\"codigos\":[\"MONITOR_NO_ENCONTRADO\"]}"));
    }

    // --- permisos (RF33) ---

    @Test
    void unMonitorRecibe403EnTodasLasOperacionesDeMonitores() throws Exception {
        Usuario monitor = datos.crearMonitor(org, nombre("uxia"));
        Usuario otro = datos.crearMonitor(org, nombre("brais"));
        ClienteApi comoMonitor = como(monitor);

        comoMonitor.monitores().andExpect(status().isForbidden()).andExpect(content().string(NO_AUTORIZADO));
        comoMonitor.crearMonitor(nombre("x"), "X", "clave-de-x-1").andExpect(status().isForbidden())
                .andExpect(content().string(NO_AUTORIZADO));
        comoMonitor.cambiarContrasena(otro.getId(), "clave-nueva-2").andExpect(status().isForbidden())
                .andExpect(content().string(NO_AUTORIZADO));
        comoMonitor.eliminarMonitor(otro.getId()).andExpect(status().isForbidden())
                .andExpect(content().string(NO_AUTORIZADO));
        assertThat(existeUsuario(otro.getId())).isTrue();
    }

    @Test
    void unaSesionDeParticipanteRecibe403() throws Exception {
        long id = competicion("INSCRIPCION_ABIERTA");
        Competicion comp = competiciones.findById(id).orElseThrow();
        String codigo = datos.codigoUnico();
        datos.crearEquipoDirecto(comp, categorias.findByCompeticionIdOrderByIdAsc(id).get(0), "Croquis", codigo);
        String sesion = JSON.readTree(new ClienteParticipante(mvc).unirse(codigo, "Lucía", "M", "4827")
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString())
                .get("tokenSesion").asText();

        mvc.perform(get("/api/monitores").header(HttpHeaders.AUTHORIZATION, "Bearer " + sesion))
                .andExpect(status().isForbidden()).andExpect(content().string(NO_AUTORIZADO));
    }

    @Test
    void sinTokenDa401() throws Exception {
        mvc.perform(get("/api/monitores")).andExpect(status().isUnauthorized())
                .andExpect(content().string(NO_AUTENTICADO));
        mvc.perform(post("/api/monitores").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnauthorized()).andExpect(content().string(NO_AUTENTICADO));
    }
}
