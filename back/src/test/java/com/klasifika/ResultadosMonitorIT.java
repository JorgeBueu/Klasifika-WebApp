package com.klasifika;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.klasifika.CoordinadorBloqueo.Resultado;
import com.klasifika.config.LimpiezaFlywayTest;
import com.klasifika.dto.CambiarEstadoRequest;
import com.klasifika.dto.ResultadosRequest;
import com.klasifika.dto.ResultadosRequest.ResultadoItem;
import com.klasifika.entity.Categoria;
import com.klasifika.entity.Competicion;
import com.klasifika.entity.EstadoCompeticion;
import com.klasifika.entity.Organizacion;
import com.klasifika.entity.Participante;
import com.klasifika.entity.Prueba;
import com.klasifika.entity.Rol;
import com.klasifika.entity.TipoPrueba;
import com.klasifika.entity.Usuario;
import com.klasifika.repository.CategoriaRepository;
import com.klasifika.repository.CompeticionRepository;
import com.klasifika.repository.ParticipanteRepository;
import com.klasifika.repository.PruebaRepository;
import com.klasifika.service.AsignacionService;
import com.klasifika.service.CompeticionService;
import com.klasifika.service.ResultadosMonitorService;
import java.sql.Timestamp;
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
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.PlatformTransactionManager;

/**
 * RF9, RF13 a RF15, RF24 a RF29 y RF33 (monitor): lo que ve y hace Uxía en su vía. "San Granito 2027"
 * (EN_CURSO, 6 bloques y 4 vías, Mixta) con tres equipos: Rocainómanas (Marta y Lucía), Desplome
 * (solo Hugo ha entrado) y Os do Morrazo (nadie ha entrado). Uxía tiene las vías 1 y 4, Brais la 2
 * y la 3 no tiene monitor.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({LimpiezaFlywayTest.class, DatosPrueba.class})
class ResultadosMonitorIT {

    private static final ObjectMapper JSON = new ObjectMapper();

    @Autowired private MockMvc mvc;
    @Autowired private DatosPrueba datos;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private CompeticionRepository competiciones;
    @Autowired private CategoriaRepository categorias;
    @Autowired private PruebaRepository pruebas;
    @Autowired private ParticipanteRepository participantes;
    @Autowired private CompeticionService competicionService;
    @Autowired private AsignacionService asignacion;
    @Autowired private ResultadosMonitorService monitorService;
    @Autowired private PlatformTransactionManager txManager;

    private ExecutorService hilos;
    private Organizacion org;
    private Usuario organizador;
    private ClienteApi api;
    private ClienteApi apiUxia;
    private Usuario uxia;
    private Usuario brais;
    private long compId;
    private Competicion comp;
    private long equipoRoca;
    private long equipoDesplome;
    private Participante marta;
    private Participante lucia;
    private Participante hugo;

    @BeforeEach
    void preparar() throws Exception {
        hilos = Executors.newFixedThreadPool(2);
        org = datos.crearOrganizacion("bonobo");
        organizador = datos.crearUsuario(org, Rol.ORGANIZADOR, true, "clave");
        api = new ClienteApi(mvc, datos.token(organizador));
        ClienteParticipante cliente = new ClienteParticipante(mvc);
        compId = api.crearCompeticion("San Granito 2027");
        api.abrirInscripcionCon(compId, 6, 4, ClienteApi.PUNTOS_SAN_GRANITO_MAPA).andExpect(status().isOk());
        comp = competiciones.findById(compId).orElseThrow();
        Categoria mixta = categorias.findByCompeticionIdOrderByIdAsc(compId).get(0);
        String codigoRoca = datos.codigoUnico();
        String codigoDesplome = datos.codigoUnico();
        equipoRoca = datos.crearEquipoDirecto(comp, mixta, "Rocainómanas", codigoRoca).getId();
        equipoDesplome = datos.crearEquipoDirecto(comp, mixta, "Desplome", codigoDesplome).getId();
        datos.crearEquipoDirecto(comp, mixta, "Os do Morrazo", datos.codigoUnico());
        marta = entrar(cliente, codigoRoca, "Marta", "8901");
        lucia = entrar(cliente, codigoRoca, "Lucía", "4827");
        hugo = entrar(cliente, codigoDesplome, "Hugo", "3718");
        uxia = monitor("uxia");
        brais = monitor("brais");
        datos.asignarVia(via(1), uxia);
        datos.asignarVia(via(4), uxia);
        datos.asignarVia(via(2), brais);
        apiUxia = new ClienteApi(mvc, datos.token(uxia));
        api.estado(compId, "EN_CURSO").andExpect(status().isOk());
    }

    @AfterEach
    void cerrar() {
        hilos.shutdownNow();
    }

    // --- utilidades ---

    private Participante entrar(ClienteParticipante cliente, String codigo, String nombre, String pin)
            throws Exception {
        JsonNode r = JSON.readTree(cliente.unirse(codigo, nombre, null, pin).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString());
        return participantes.findById(r.get("participante").get("participanteId").asLong()).orElseThrow();
    }

    private Usuario monitor(String base) {
        return datos.crearMonitor(org, base + UUID.randomUUID().toString().substring(0, 8));
    }

    private static String error(String codigo) {
        return "{\"codigos\":[\"" + codigo + "\"]}";
    }

    private Prueba bloque(int numero) {
        return pruebas.findByCompeticionIdAndTipoOrderByNumeroAsc(compId, TipoPrueba.BLOQUE).get(numero - 1);
    }

    private Prueba via(int numero) {
        return pruebas.findByCompeticionIdAndTipoOrderByNumeroAsc(compId, TipoPrueba.VIA).get(numero - 1);
    }

    private int filas(Participante p) {
        return jdbc.queryForObject("select count(*) from resultado where participante_id = ?", Integer.class,
                p.getId());
    }

    private String etiquetaGuardada(Participante p, Prueba prueba) {
        return jdbc.queryForObject("select pu.etiqueta from resultado r join puntuacion pu on pu.id = r.puntuacion_id "
                + "where r.participante_id = ? and r.prueba_id = ?", String.class, p.getId(), prueba.getId());
    }

    private Long autorGuardado(Participante p, Prueba prueba) {
        return jdbc.queryForObject("select registrado_por_usuario_id from resultado "
                + "where participante_id = ? and prueba_id = ?", Long.class, p.getId(), prueba.getId());
    }

    private Timestamp fechaGuardada(Participante p, Prueba prueba) {
        return jdbc.queryForObject("select fecha_registro from resultado where participante_id = ? and prueba_id = ?",
                Timestamp.class, p.getId(), prueba.getId());
    }

    private ResultadosRequest peticion(Object... pares) {
        List<ResultadoItem> lista = new java.util.ArrayList<>();
        for (int i = 0; i < pares.length; i += 2) {
            lista.add(new ResultadoItem((Long) pares[i], (String) pares[i + 1]));
        }
        return new ResultadosRequest(lista);
    }

    private CoordinadorBloqueo coordinador() {
        return new CoordinadorBloqueo(hilos, txManager, competiciones, jdbc);
    }

    // --- lista de competiciones (RF24, RF9) ---

    @Test
    void laListaSoloTraeLasCompeticionesEnCursoConSusVias() throws Exception {
        // otra competición de la organización, aún en INSCRIPCION_ABIERTA, con una vía de Uxía
        long otra = api.crearCompeticion("Copa de invierno");
        api.abrirInscripcionCon(otra, 2, 2, ClienteApi.PUNTOS_SAN_GRANITO_MAPA).andExpect(status().isOk());
        Prueba viaOtra = pruebas.findByCompeticionIdAndTipoOrderByNumeroAsc(otra, TipoPrueba.VIA).get(0);
        datos.asignarVia(viaOtra, uxia);

        apiUxia.monitorCompeticiones().andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(compId))
                .andExpect(jsonPath("$[0].nombre").value(comp.getNombre()))
                .andExpect(jsonPath("$[0].individual").value(false))
                .andExpect(jsonPath("$[0].vias.length()").value(2))
                .andExpect(jsonPath("$[0].vias[0].pruebaId").value(via(1).getId()))
                .andExpect(jsonPath("$[0].vias[0].numero").value(1))
                .andExpect(jsonPath("$[0].vias[1].pruebaId").value(via(4).getId()))
                .andExpect(jsonPath("$[0].vias[1].numero").value(4));
    }

    @Test
    void enUnaCompeticionIndividualLaListaLoIndica() throws Exception {
        // `comp` se leyó antes de pasar a EN_CURSO: se vuelve a leer para no pisar el estado
        datos.ponerModalidad(competiciones.findById(compId).orElseThrow(), 1);

        apiUxia.monitorCompeticiones().andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(compId))
                .andExpect(jsonPath("$[0].individual").value(true));
    }

    @Test
    void unMonitorSinViasEnCursoVeLaListaVacia() throws Exception {
        ClienteApi sinVias = new ClienteApi(mvc, datos.token(monitor("anxo")));

        sinVias.monitorCompeticiones().andExpect(status().isOk()).andExpect(content().json("[]"));
    }

    @Test
    void unMonitorEliminadoConTokenVigenteVeLaListaVaciaYTodoLoDemasDaViaNoAsignada() throws Exception {
        Usuario sinResultados = monitor("anxo");
        datos.asignarVia(via(3), sinResultados);
        ClienteApi anxo = new ClienteApi(mvc, datos.token(sinResultados));
        api.eliminarMonitor(sinResultados.getId()).andExpect(status().isNoContent());
        long viaId = via(3).getId();

        anxo.monitorCompeticiones().andExpect(status().isOk()).andExpect(content().json("[]"));
        anxo.monitorBuscar(compId, viaId, "rocai").andExpect(status().isForbidden())
                .andExpect(content().json(error("VIA_NO_ASIGNADA")));
        anxo.monitorPrueba(compId, viaId, equipoRoca).andExpect(status().isForbidden())
                .andExpect(content().json(error("VIA_NO_ASIGNADA")));
        anxo.monitorRegistrar(compId, viaId, ClienteApi.items(marta.getId(), "VIA_ZONA_1"))
                .andExpect(status().isForbidden()).andExpect(content().json(error("VIA_NO_ASIGNADA")));
        anxo.monitorBorrar(compId, viaId, marta.getId()).andExpect(status().isForbidden())
                .andExpect(content().json(error("VIA_NO_ASIGNADA")));
        assertThat(filas(marta)).isZero();
    }

    // --- buscador (RF15, RF25) ---

    @Test
    void elBuscadorEncuentraPorNombreDeEquipoYDePersonaSinDistinguirMayusculas() throws Exception {
        long viaId = via(1).getId();

        apiUxia.monitorBuscar(compId, viaId, "rocai").andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].equipoId").value(equipoRoca))
                .andExpect(jsonPath("$[0].equipoNombre").value("Rocainómanas"))
                .andExpect(jsonPath("$[0].categoriaNombre").value("Mixta"))
                .andExpect(jsonPath("$[0].integrantes.length()").value(2))
                .andExpect(jsonPath("$[0].integrantes[0].nombre").value("Marta"))
                .andExpect(jsonPath("$[0].integrantes[1].nombre").value("Lucía"));
        // por una persona sale su equipo con todos los que han entrado
        apiUxia.monitorBuscar(compId, viaId, "LUC").andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].equipoNombre").value("Rocainómanas"))
                .andExpect(jsonPath("$[0].integrantes.length()").value(2));
    }

    @Test
    void elBuscadorNoMuestraEquiposSinNadieDentroYSoloLosIntegrantesQueHanEntrado() throws Exception {
        long viaId = via(1).getId();

        apiUxia.monitorBuscar(compId, viaId, "morrazo").andExpect(status().isOk())
                .andExpect(content().json("[]"));
        // Desplome solo tiene a Hugo dentro
        apiUxia.monitorBuscar(compId, viaId, "desplome").andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].integrantes.length()").value(1))
                .andExpect(jsonPath("$[0].integrantes[0].nombre").value("Hugo"));
        // sin texto salen todos los que han entrado, por nombre de equipo; Os do Morrazo no
        apiUxia.monitorBuscar(compId, viaId, "").andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].equipoNombre").value("Desplome"))
                .andExpect(jsonPath("$[1].equipoNombre").value("Rocainómanas"));
    }

    @Test
    void losComodinesDeLikeSeBuscanComoTextoLiteral() throws Exception {
        apiUxia.monitorBuscar(compId, via(1).getId(), "%25").andExpect(status().isOk())
                .andExpect(content().json("[]"));
        apiUxia.monitorBuscar(compId, via(1).getId(), "_").andExpect(status().isOk())
                .andExpect(content().json("[]"));
    }

    @Test
    void laPantallaDeRegistroMuestraAQuienHaEntradoYSenRexistrar() throws Exception {
        datos.crearResultado(lucia, via(1), "VIA_ZONA_1", null);

        apiUxia.monitorPrueba(compId, via(1).getId(), equipoRoca).andExpect(status().isOk())
                .andExpect(jsonPath("$.pruebaId").value(via(1).getId()))
                .andExpect(jsonPath("$.tipo").value("VIA"))
                .andExpect(jsonPath("$.numero").value(1))
                .andExpect(jsonPath("$.numIntentos").value(3))
                .andExpect(jsonPath("$.niveles.length()").value(4))
                .andExpect(jsonPath("$.niveles[0].etiqueta").value("VIA_ZONA_1"))
                .andExpect(jsonPath("$.integrantes.length()").value(2))
                .andExpect(jsonPath("$.integrantes[0].nombre").value("Marta"))
                .andExpect(jsonPath("$.integrantes[0].etiqueta").isEmpty())
                .andExpect(jsonPath("$.integrantes[0].puntos").isEmpty())
                .andExpect(jsonPath("$.integrantes[1].nombre").value("Lucía"))
                .andExpect(jsonPath("$.integrantes[1].etiqueta").value("VIA_ZONA_1"))
                .andExpect(jsonPath("$.integrantes[1].puntos").value(5));
        // un equipo que no es de la competición, o sin nadie dentro, no existe para el monitor
        apiUxia.monitorPrueba(compId, via(1).getId(), 999999999L).andExpect(status().isNotFound())
                .andExpect(content().json(error("EQUIPO_NO_ENCONTRADO")));
    }

    // --- registrar, corregir y borrar (RF13, RF26 a RF28) ---

    @Test
    void registraLosDosIntegrantesConSuUsuarioComoAutor() throws Exception {
        apiUxia.monitorRegistrar(compId, via(1).getId(),
                ClienteApi.items(marta.getId(), "VIA_ZONA_2", lucia.getId(), "VIA_ZONA_1"))
                .andExpect(status().isNoContent());

        assertThat(etiquetaGuardada(marta, via(1))).isEqualTo("VIA_ZONA_2");
        assertThat(etiquetaGuardada(lucia, via(1))).isEqualTo("VIA_ZONA_1");
        assertThat(autorGuardado(marta, via(1))).isEqualTo(uxia.getId());
        assertThat(autorGuardado(lucia, via(1))).isEqualTo(uxia.getId());
        apiUxia.monitorPrueba(compId, via(1).getId(), equipoRoca)
                .andExpect(jsonPath("$.integrantes[0].puntos").value(10))
                .andExpect(jsonPath("$.integrantes[1].puntos").value(5));
    }

    @Test
    void siUnoDeLosParticipantesNoExisteNoSeGuardaNingunoDeLosDos() throws Exception {
        apiUxia.monitorRegistrar(compId, via(1).getId(),
                ClienteApi.items(marta.getId(), "VIA_ZONA_2", 999999999L, "VIA_ZONA_1"))
                .andExpect(status().isNotFound()).andExpect(content().json(error("PARTICIPANTE_NO_ENCONTRADO")));

        assertThat(filas(marta)).isZero();
    }

    @Test
    void unParticipanteDeOtraCompeticionNoSePuedeRegistrar() throws Exception {
        long otra = api.crearCompeticion("Copa de invierno");
        api.abrirInscripcionCon(otra, 2, 2, ClienteApi.PUNTOS_SAN_GRANITO_MAPA).andExpect(status().isOk());
        Competicion compOtra = competiciones.findById(otra).orElseThrow();
        Categoria mixta = categorias.findByCompeticionIdOrderByIdAsc(otra).get(0);
        String codigo = datos.codigoUnico();
        datos.crearEquipoDirecto(compOtra, mixta, "Croquis", codigo);
        Participante ajeno = entrar(new ClienteParticipante(mvc), codigo, "Noa", "6153");

        apiUxia.monitorRegistrar(compId, via(1).getId(), ClienteApi.items(ajeno.getId(), "VIA_ZONA_1"))
                .andExpect(status().isNotFound()).andExpect(content().json(error("PARTICIPANTE_NO_ENCONTRADO")));
        assertThat(filas(ajeno)).isZero();
    }

    @Test
    void siUnNivelNoEsValidoNoSeGuardaNingunoDeLosDos() throws Exception {
        // BLOQUE_INTENTO_1 no es un nivel de vía
        apiUxia.monitorRegistrar(compId, via(1).getId(),
                ClienteApi.items(marta.getId(), "VIA_ZONA_2", lucia.getId(), "BLOQUE_INTENTO_1"))
                .andExpect(status().isBadRequest()).andExpect(content().json(error("NIVEL_NO_VALIDO")));
        apiUxia.monitorRegistrar(compId, via(1).getId(),
                ClienteApi.items(marta.getId(), "VIA_ZONA_2", lucia.getId(), "VIA_ZONA_9"))
                .andExpect(status().isBadRequest()).andExpect(content().json(error("NIVEL_NO_VALIDO")));

        assertThat(filas(marta)).isZero();
        assertThat(filas(lucia)).isZero();
    }

    @Test
    void unaListaVaciaOSinCuerpoDaPeticionInvalida() throws Exception {
        apiUxia.monitorRegistrar(compId, via(1).getId(), "{\"resultados\":[]}")
                .andExpect(status().isBadRequest()).andExpect(content().json(error("PETICION_INVALIDA")));
        apiUxia.monitorRegistrar(compId, via(1).getId(), "{}")
                .andExpect(status().isBadRequest()).andExpect(content().json(error("PETICION_INVALIDA")));
    }

    @Test
    void corregirCambiaElNivelYElAutorYReenviarElMismoNoCambiaNada() throws Exception {
        // Lucía la registró antes el organizador: el monitor puede corregirla (RF13)
        datos.crearResultado(lucia, via(1), "VIA_ZONA_1", organizador);
        apiUxia.monitorRegistrar(compId, via(1).getId(), ClienteApi.items(marta.getId(), "VIA_ZONA_2"))
                .andExpect(status().isNoContent());
        Timestamp fecha = fechaGuardada(marta, via(1));

        apiUxia.monitorRegistrar(compId, via(1).getId(), ClienteApi.items(marta.getId(), "VIA_ZONA_2"))
                .andExpect(status().isNoContent());
        assertThat(fechaGuardada(marta, via(1))).as("el mismo nivel no cambia la fecha").isEqualTo(fecha);

        apiUxia.monitorRegistrar(compId, via(1).getId(),
                ClienteApi.items(marta.getId(), "VIA_ZONA_3", lucia.getId(), "VIA_ZONA_2"))
                .andExpect(status().isNoContent());

        assertThat(filas(marta)).isEqualTo(1);
        assertThat(etiquetaGuardada(marta, via(1))).isEqualTo("VIA_ZONA_3");
        assertThat(etiquetaGuardada(lucia, via(1))).isEqualTo("VIA_ZONA_2");
        assertThat(autorGuardado(lucia, via(1))).isEqualTo(uxia.getId());
    }

    @Test
    void borrarQuitaElResultadoYBorrarUnoInexistenteDaResultadoNoEncontrado() throws Exception {
        datos.crearResultado(marta, via(1), "VIA_ZONA_2", uxia);

        apiUxia.monitorBorrar(compId, via(1).getId(), marta.getId()).andExpect(status().isNoContent());
        assertThat(filas(marta)).isZero();

        apiUxia.monitorBorrar(compId, via(1).getId(), marta.getId()).andExpect(status().isNotFound())
                .andExpect(content().json(error("RESULTADO_NO_ENCONTRADO")));
        apiUxia.monitorBorrar(compId, via(1).getId(), 999999999L).andExpect(status().isNotFound())
                .andExpect(content().json(error("PARTICIPANTE_NO_ENCONTRADO")));
    }

    // --- permisos (RF29) ---

    @Test
    void unaViaDeOtroMonitorOSinMonitorDaViaNoAsignadaEnLasCuatroOperaciones() throws Exception {
        for (Prueba ajena : List.of(via(2), via(3))) {
            long viaId = ajena.getId();
            apiUxia.monitorBuscar(compId, viaId, "rocai").andExpect(status().isForbidden())
                    .andExpect(content().json(error("VIA_NO_ASIGNADA")));
            apiUxia.monitorPrueba(compId, viaId, equipoRoca).andExpect(status().isForbidden())
                    .andExpect(content().json(error("VIA_NO_ASIGNADA")));
            apiUxia.monitorRegistrar(compId, viaId, ClienteApi.items(marta.getId(), "VIA_ZONA_1"))
                    .andExpect(status().isForbidden()).andExpect(content().json(error("VIA_NO_ASIGNADA")));
            apiUxia.monitorBorrar(compId, viaId, marta.getId()).andExpect(status().isForbidden())
                    .andExpect(content().json(error("VIA_NO_ASIGNADA")));
        }
        assertThat(filas(marta)).isZero();
    }

    @Test
    void unBloqueDaNoAutorizadoEnLasCuatroOperaciones() throws Exception {
        long bloqueId = bloque(1).getId();

        apiUxia.monitorBuscar(compId, bloqueId, "rocai").andExpect(status().isForbidden())
                .andExpect(content().json(error("NO_AUTORIZADO")));
        apiUxia.monitorPrueba(compId, bloqueId, equipoRoca).andExpect(status().isForbidden())
                .andExpect(content().json(error("NO_AUTORIZADO")));
        apiUxia.monitorRegistrar(compId, bloqueId, ClienteApi.items(marta.getId(), "BLOQUE_INTENTO_1"))
                .andExpect(status().isForbidden()).andExpect(content().json(error("NO_AUTORIZADO")));
        apiUxia.monitorBorrar(compId, bloqueId, marta.getId()).andExpect(status().isForbidden())
                .andExpect(content().json(error("NO_AUTORIZADO")));
        assertThat(filas(marta)).isZero();
    }

    @Test
    void unaCompeticionDeOtraOrganizacionDaCompeticionNoEncontrada() throws Exception {
        Organizacion otraOrg = datos.crearOrganizacion("otra");
        ClienteApi otroOrganizador = new ClienteApi(mvc,
                datos.token(datos.crearUsuario(otraOrg, Rol.ORGANIZADOR, true, "clave")));
        long ajena = otroOrganizador.crearCompeticion("Copa ajena");
        long viaId = via(1).getId();

        apiUxia.monitorBuscar(ajena, viaId, "rocai").andExpect(status().isNotFound())
                .andExpect(content().json(error("COMPETICION_NO_ENCONTRADA")));
        apiUxia.monitorPrueba(ajena, viaId, equipoRoca).andExpect(status().isNotFound())
                .andExpect(content().json(error("COMPETICION_NO_ENCONTRADA")));
        apiUxia.monitorRegistrar(ajena, viaId, ClienteApi.items(marta.getId(), "VIA_ZONA_1"))
                .andExpect(status().isNotFound()).andExpect(content().json(error("COMPETICION_NO_ENCONTRADA")));
        apiUxia.monitorBorrar(ajena, viaId, marta.getId()).andExpect(status().isNotFound())
                .andExpect(content().json(error("COMPETICION_NO_ENCONTRADA")));
    }

    @Test
    void fueraDeEnCursoLasCuatroOperacionesDanResultadosCerrados() throws Exception {
        long viaId = via(1).getId();
        for (EstadoCompeticion estado : List.of(EstadoCompeticion.INSCRIPCION_ABIERTA,
                EstadoCompeticion.FINALIZADA)) {
            datos.ponerEstado(comp, estado);

            apiUxia.monitorBuscar(compId, viaId, "rocai").andExpect(status().isConflict())
                    .andExpect(content().json(error("RESULTADOS_CERRADOS")));
            apiUxia.monitorPrueba(compId, viaId, equipoRoca).andExpect(status().isConflict())
                    .andExpect(content().json(error("RESULTADOS_CERRADOS")));
            apiUxia.monitorRegistrar(compId, viaId, ClienteApi.items(marta.getId(), "VIA_ZONA_1"))
                    .andExpect(status().isConflict()).andExpect(content().json(error("RESULTADOS_CERRADOS")));
            apiUxia.monitorBorrar(compId, viaId, marta.getId()).andExpect(status().isConflict())
                    .andExpect(content().json(error("RESULTADOS_CERRADOS")));
        }
        assertThat(filas(marta)).isZero();
    }

    @Test
    void cuandoLaCompeticionDejaDeEstarEnCursoDesaparecedeLaListaDelMonitor() throws Exception {
        api.estado(compId, "FINALIZADA").andExpect(status().isOk());

        apiUxia.monitorCompeticiones().andExpect(status().isOk()).andExpect(content().json("[]"));
    }

    // --- concurrencia (RF7, RF10) ---

    @Test
    void siElCambioDeMonitorVaAntesElRegistroDaViaNoAsignada() throws Exception {
        long viaId = via(1).getId();
        Resultado<ResultActions> b = coordinador().coordinar(compId,
                () -> asignacion.asignar(org.getId(), compId, viaId, brais.getId()),
                () -> apiUxia.monitorRegistrar(compId, viaId, ClienteApi.items(marta.getId(), "VIA_ZONA_2")));

        assertThat(b.error()).isNull();
        b.valor().andExpect(status().isForbidden()).andExpect(content().json(error("VIA_NO_ASIGNADA")));
        assertThat(filas(marta)).isZero();
    }

    @Test
    void siElRegistroVaAntesSeGuardaYElCambioDeMonitorDespuesTambienVale() throws Exception {
        long viaId = via(1).getId();
        Resultado<ResultActions> b = coordinador().coordinar(compId,
                () -> monitorService.registrar(org.getId(), uxia.getId(), compId, viaId,
                        peticion(marta.getId(), "VIA_ZONA_2")),
                () -> api.asignarVia(compId, viaId, brais.getId()));

        assertThat(b.error()).isNull();
        b.valor().andExpect(status().isOk());
        assertThat(etiquetaGuardada(marta, via(1))).isEqualTo("VIA_ZONA_2");
        assertThat(autorGuardado(marta, via(1))).as("conserva a su autora").isEqualTo(uxia.getId());
    }

    @Test
    void siFinalizarVaAntesElRegistroDaResultadosCerrados() throws Exception {
        long viaId = via(1).getId();
        Resultado<ResultActions> b = coordinador().coordinar(compId,
                () -> competicionService.cambiarEstado(org.getId(), compId, new CambiarEstadoRequest("FINALIZADA", false)),
                () -> apiUxia.monitorRegistrar(compId, viaId, ClienteApi.items(marta.getId(), "VIA_ZONA_2")));

        assertThat(b.error()).isNull();
        b.valor().andExpect(status().isConflict()).andExpect(content().json(error("RESULTADOS_CERRADOS")));
        assertThat(filas(marta)).isZero();
    }

    @Test
    void siElRegistroVaAntesDeFinalizarSeGuarda() throws Exception {
        long viaId = via(1).getId();
        Resultado<ResultActions> b = coordinador().coordinar(compId,
                () -> monitorService.registrar(org.getId(), uxia.getId(), compId, viaId,
                        peticion(marta.getId(), "VIA_ZONA_2")),
                () -> api.estado(compId, "FINALIZADA"));

        assertThat(b.error()).isNull();
        b.valor().andExpect(status().isOk());
        assertThat(etiquetaGuardada(marta, via(1))).isEqualTo("VIA_ZONA_2");
    }
}
