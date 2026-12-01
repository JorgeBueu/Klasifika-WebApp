package com.klasifika;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.klasifika.config.LimpiezaFlywayTest;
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
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

/**
 * RF31, RF32 (servidor) y RF36: lo que hace el organizador desde "Resultados". Misma competición
 * que en ResultadosMonitorIT: "San Granito 2027" EN_CURSO (6 bloques y 4 vías), Rocainómanas
 * (Marta y Lucía), Desplome (solo Hugo) y Os do Morrazo (nadie). La vía 1 tiene a Uxía; la 2 no
 * tiene monitor.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({LimpiezaFlywayTest.class, DatosPrueba.class})
class ResultadosOrganizadorIT {

    private static final ObjectMapper JSON = new ObjectMapper();

    @Autowired private MockMvc mvc;
    @Autowired private DatosPrueba datos;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private CompeticionRepository competiciones;
    @Autowired private CategoriaRepository categorias;
    @Autowired private PruebaRepository pruebas;
    @Autowired private ParticipanteRepository participantes;

    private Organizacion org;
    private Usuario organizador;
    private ClienteApi api;
    private Usuario uxia;
    private long compId;
    private Competicion comp;
    private long equipoRoca;
    private Participante marta;
    private Participante lucia;
    private Participante hugo;

    @BeforeEach
    void preparar() throws Exception {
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
        datos.crearEquipoDirecto(comp, mixta, "Desplome", codigoDesplome);
        datos.crearEquipoDirecto(comp, mixta, "Os do Morrazo", datos.codigoUnico());
        marta = entrar(cliente, codigoRoca, "Marta", "8901");
        lucia = entrar(cliente, codigoRoca, "Lucía", "4827");
        hugo = entrar(cliente, codigoDesplome, "Hugo", "3718");
        uxia = datos.crearMonitor(org, "uxia" + UUID.randomUUID().toString().substring(0, 8));
        datos.asignarVia(via(1), uxia);
        api.estado(compId, "EN_CURSO").andExpect(status().isOk());
    }

    // --- utilidades ---

    private Participante entrar(ClienteParticipante cliente, String codigo, String nombre, String pin)
            throws Exception {
        JsonNode r = JSON.readTree(cliente.unirse(codigo, nombre, null, pin).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString());
        return participantes.findById(r.get("participante").get("participanteId").asLong()).orElseThrow();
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

    // --- buscador y ficha (RF32) ---

    @Test
    void elBuscadorDelOrganizadorEsElMismoQueElDelMonitor() throws Exception {
        api.resultadosBuscar(compId, "rocai").andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].equipoId").value(equipoRoca))
                .andExpect(jsonPath("$[0].equipoNombre").value("Rocainómanas"))
                .andExpect(jsonPath("$[0].categoriaNombre").value("Mixta"))
                .andExpect(jsonPath("$[0].integrantes.length()").value(2));
        api.resultadosBuscar(compId, "morrazo").andExpect(status().isOk()).andExpect(content().json("[]"));
        api.resultadosBuscar(compId, "hugo").andExpect(jsonPath("$[0].equipoNombre").value("Desplome"))
                .andExpect(jsonPath("$[0].integrantes.length()").value(1));
    }

    @Test
    void laFichaTraeTodasLasPruebasConElNivelDeCadaIntegranteOSenRexistrar() throws Exception {
        datos.crearResultado(marta, bloque(1), "BLOQUE_INTENTO_1", null);
        datos.crearResultado(lucia, via(1), "VIA_ZONA_2", uxia);

        api.resultadosFicha(compId, equipoRoca).andExpect(status().isOk())
                .andExpect(jsonPath("$.equipoId").value(equipoRoca))
                .andExpect(jsonPath("$.equipoNombre").value("Rocainómanas"))
                .andExpect(jsonPath("$.numIntentos").value(3))
                .andExpect(jsonPath("$.niveles.length()").value(7))
                .andExpect(jsonPath("$.integrantes.length()").value(2))
                .andExpect(jsonPath("$.integrantes[0].nombre").value("Marta"))
                .andExpect(jsonPath("$.pruebas.length()").value(10))
                // primero los bloques y después las vías, por número
                .andExpect(jsonPath("$.pruebas[0].tipo").value("BLOQUE"))
                .andExpect(jsonPath("$.pruebas[0].numero").value(1))
                .andExpect(jsonPath("$.pruebas[0].pruebaId").value(bloque(1).getId()))
                .andExpect(jsonPath("$.pruebas[0].integrantes[0].nombre").value("Marta"))
                .andExpect(jsonPath("$.pruebas[0].integrantes[0].etiqueta").value("BLOQUE_INTENTO_1"))
                .andExpect(jsonPath("$.pruebas[0].integrantes[0].puntos").value(10))
                .andExpect(jsonPath("$.pruebas[0].integrantes[1].nombre").value("Lucía"))
                .andExpect(jsonPath("$.pruebas[0].integrantes[1].etiqueta").isEmpty())
                .andExpect(jsonPath("$.pruebas[1].integrantes[0].etiqueta").isEmpty())
                .andExpect(jsonPath("$.pruebas[6].tipo").value("VIA"))
                .andExpect(jsonPath("$.pruebas[6].numero").value(1))
                .andExpect(jsonPath("$.pruebas[6].integrantes[1].etiqueta").value("VIA_ZONA_2"))
                .andExpect(jsonPath("$.pruebas[6].integrantes[1].puntos").value(10))
                .andExpect(jsonPath("$.pruebas[9].numero").value(4));
    }

    @Test
    void laFichaDeUnEquipoSinNadieDentroOAjenoNoExiste() throws Exception {
        long vacio = jdbc.queryForObject("select id from equipo where competicion_id = ? and nombre = 'Os do Morrazo'",
                Long.class, compId);

        api.resultadosFicha(compId, vacio).andExpect(status().isNotFound())
                .andExpect(content().json(error("EQUIPO_NO_ENCONTRADO")));
        api.resultadosFicha(compId, 999999999L).andExpect(status().isNotFound())
                .andExpect(content().json(error("EQUIPO_NO_ENCONTRADO")));
    }

    @Test
    void laPantallaDeUnaPruebaSirveParaBloquesYViasConOSinMonitor() throws Exception {
        datos.crearResultado(marta, via(2), "VIA_SIN_ZONA", null);

        api.resultadosPrueba(compId, via(2).getId(), equipoRoca).andExpect(status().isOk())
                .andExpect(jsonPath("$.tipo").value("VIA"))
                .andExpect(jsonPath("$.niveles.length()").value(4))
                .andExpect(jsonPath("$.integrantes[0].etiqueta").value("VIA_SIN_ZONA"))
                .andExpect(jsonPath("$.integrantes[0].puntos").value(0))
                .andExpect(jsonPath("$.integrantes[1].etiqueta").isEmpty());
        api.resultadosPrueba(compId, bloque(3).getId(), equipoRoca).andExpect(status().isOk())
                .andExpect(jsonPath("$.tipo").value("BLOQUE"))
                .andExpect(jsonPath("$.numIntentos").value(3))
                .andExpect(jsonPath("$.niveles.length()").value(3));
    }

    // --- registrar y corregir (RF31) ---

    @Test
    void registraYCorrigeBloquesConSuUsuarioComoAutor() throws Exception {
        api.resultadosRegistrar(compId, bloque(1).getId(), ClienteApi.items(marta.getId(), "BLOQUE_INTENTO_2"))
                .andExpect(status().isNoContent());
        assertThat(etiquetaGuardada(marta, bloque(1))).isEqualTo("BLOQUE_INTENTO_2");
        assertThat(autorGuardado(marta, bloque(1))).isEqualTo(organizador.getId());

        api.resultadosRegistrar(compId, bloque(1).getId(), ClienteApi.items(marta.getId(), "BLOQUE_INTENTO_3"))
                .andExpect(status().isNoContent());
        assertThat(filas(marta)).isEqualTo(1);
        assertThat(etiquetaGuardada(marta, bloque(1))).isEqualTo("BLOQUE_INTENTO_3");
    }

    @Test
    void registraViasConYSinMonitorYPuedeCorregirLoDelParticipanteYDelMonitor() throws Exception {
        datos.crearResultado(lucia, via(1), "VIA_ZONA_1", uxia);

        // vía con monitor (Uxía) y vía sin monitor: el organizador puede en las dos
        api.resultadosRegistrar(compId, via(1).getId(),
                ClienteApi.items(marta.getId(), "VIA_ZONA_3", lucia.getId(), "VIA_ZONA_2"))
                .andExpect(status().isNoContent());
        api.resultadosRegistrar(compId, via(2).getId(),
                ClienteApi.items(marta.getId(), "VIA_SIN_ZONA", lucia.getId(), "VIA_ZONA_1"))
                .andExpect(status().isNoContent());

        assertThat(etiquetaGuardada(lucia, via(1))).isEqualTo("VIA_ZONA_2");
        assertThat(autorGuardado(lucia, via(1))).as("pasa a ser el autor").isEqualTo(organizador.getId());
        assertThat(etiquetaGuardada(marta, via(2))).isEqualTo("VIA_SIN_ZONA");
        assertThat(autorGuardado(marta, via(2))).isEqualTo(organizador.getId());
        assertThat(filas(marta)).isEqualTo(2);
    }

    @Test
    void elEnvioEsTodoONadaYValidaPrimeroElParticipanteYDespuesElNivel() throws Exception {
        api.resultadosRegistrar(compId, bloque(1).getId(),
                ClienteApi.items(marta.getId(), "BLOQUE_INTENTO_1", 999999999L, "BLOQUE_INTENTO_1"))
                .andExpect(status().isNotFound()).andExpect(content().json(error("PARTICIPANTE_NO_ENCONTRADO")));
        // un nivel de vía en un bloque, y un nivel que esta competición no tiene (solo 3 intentos)
        api.resultadosRegistrar(compId, bloque(1).getId(),
                ClienteApi.items(marta.getId(), "BLOQUE_INTENTO_1", lucia.getId(), "VIA_ZONA_1"))
                .andExpect(status().isBadRequest()).andExpect(content().json(error("NIVEL_NO_VALIDO")));
        api.resultadosRegistrar(compId, bloque(1).getId(), ClienteApi.items(marta.getId(), "BLOQUE_INTENTO_4"))
                .andExpect(status().isBadRequest()).andExpect(content().json(error("NIVEL_NO_VALIDO")));
        api.resultadosRegistrar(compId, bloque(1).getId(), "{\"resultados\":[]}")
                .andExpect(status().isBadRequest()).andExpect(content().json(error("PETICION_INVALIDA")));

        assertThat(filas(marta)).isZero();
        assertThat(filas(lucia)).isZero();
    }

    // --- borrar (RF14, RF31) ---

    @Test
    void borraCualquierResultadoSeaDeQuienSeaYUnoInexistenteDaResultadoNoEncontrado() throws Exception {
        datos.crearResultado(marta, bloque(1), "BLOQUE_INTENTO_1", null);
        datos.crearResultado(marta, via(1), "VIA_ZONA_2", uxia);
        datos.crearResultado(lucia, via(2), "VIA_ZONA_1", organizador);

        api.resultadosBorrar(compId, bloque(1).getId(), marta.getId()).andExpect(status().isNoContent());
        api.resultadosBorrar(compId, via(1).getId(), marta.getId()).andExpect(status().isNoContent());
        api.resultadosBorrar(compId, via(2).getId(), lucia.getId()).andExpect(status().isNoContent());
        assertThat(filas(marta)).isZero();
        assertThat(filas(lucia)).isZero();

        api.resultadosBorrar(compId, bloque(1).getId(), marta.getId()).andExpect(status().isNotFound())
                .andExpect(content().json(error("RESULTADO_NO_ENCONTRADO")));
    }

    // --- permisos y estados ---

    @Test
    void fueraDeEnCursoTodoDaResultadosCerrados() throws Exception {
        for (EstadoCompeticion estado : List.of(EstadoCompeticion.INSCRIPCION_ABIERTA,
                EstadoCompeticion.FINALIZADA)) {
            datos.ponerEstado(comp, estado);

            api.resultadosBuscar(compId, "rocai").andExpect(status().isConflict())
                    .andExpect(content().json(error("RESULTADOS_CERRADOS")));
            // spec 009, RF5: la ficha se puede leer también en FINALIZADA; en INSCRIPCION_ABIERTA no
            if (estado == EstadoCompeticion.FINALIZADA) {
                api.resultadosFicha(compId, equipoRoca).andExpect(status().isOk());
            } else {
                api.resultadosFicha(compId, equipoRoca).andExpect(status().isConflict())
                        .andExpect(content().json(error("RESULTADOS_CERRADOS")));
            }
            api.resultadosPrueba(compId, bloque(1).getId(), equipoRoca).andExpect(status().isConflict())
                    .andExpect(content().json(error("RESULTADOS_CERRADOS")));
            api.resultadosRegistrar(compId, bloque(1).getId(), ClienteApi.items(marta.getId(), "BLOQUE_INTENTO_1"))
                    .andExpect(status().isConflict()).andExpect(content().json(error("RESULTADOS_CERRADOS")));
            api.resultadosBorrar(compId, bloque(1).getId(), marta.getId()).andExpect(status().isConflict())
                    .andExpect(content().json(error("RESULTADOS_CERRADOS")));
        }
        assertThat(filas(marta)).isZero();
    }

    @Test
    void unMonitorEnLasRutasDelOrganizadorRecibeNoAutorizado() throws Exception {
        ClienteApi comoUxia = new ClienteApi(mvc, datos.token(uxia));

        comoUxia.resultadosBuscar(compId, "rocai").andExpect(status().isForbidden())
                .andExpect(content().json(error("NO_AUTORIZADO")));
        comoUxia.resultadosFicha(compId, equipoRoca).andExpect(status().isForbidden())
                .andExpect(content().json(error("NO_AUTORIZADO")));
        comoUxia.resultadosPrueba(compId, via(1).getId(), equipoRoca).andExpect(status().isForbidden())
                .andExpect(content().json(error("NO_AUTORIZADO")));
        comoUxia.resultadosRegistrar(compId, via(1).getId(), ClienteApi.items(marta.getId(), "VIA_ZONA_1"))
                .andExpect(status().isForbidden()).andExpect(content().json(error("NO_AUTORIZADO")));
        comoUxia.resultadosBorrar(compId, via(1).getId(), marta.getId()).andExpect(status().isForbidden())
                .andExpect(content().json(error("NO_AUTORIZADO")));
        assertThat(filas(marta)).isZero();
    }

    @Test
    void otraOrganizacionDaCompeticionNoEncontrada() throws Exception {
        Organizacion otraOrg = datos.crearOrganizacion("otra");
        ClienteApi otro = new ClienteApi(mvc, datos.token(datos.crearUsuario(otraOrg, Rol.ORGANIZADOR, true, "clave")));

        otro.resultadosBuscar(compId, "rocai").andExpect(status().isNotFound())
                .andExpect(content().json(error("COMPETICION_NO_ENCONTRADA")));
        otro.resultadosFicha(compId, equipoRoca).andExpect(status().isNotFound())
                .andExpect(content().json(error("COMPETICION_NO_ENCONTRADA")));
        otro.resultadosRegistrar(compId, bloque(1).getId(), ClienteApi.items(marta.getId(), "BLOQUE_INTENTO_1"))
                .andExpect(status().isNotFound()).andExpect(content().json(error("COMPETICION_NO_ENCONTRADA")));
        otro.resultadosBorrar(compId, bloque(1).getId(), marta.getId()).andExpect(status().isNotFound())
                .andExpect(content().json(error("COMPETICION_NO_ENCONTRADA")));
        assertThat(filas(marta)).isZero();
    }

    // --- RF36 ---

    @Test
    void cambiarLaCategoriaDelEquipoConservaSusResultados() throws Exception {
        datos.crearResultado(marta, bloque(1), "BLOQUE_INTENTO_1", null);
        datos.crearResultado(marta, via(1), "VIA_ZONA_2", uxia);
        datos.crearResultado(lucia, bloque(2), "BLOQUE_INTENTO_3", null);
        // las categorías ya no se crean en EN_CURSO (configuración bloqueada): se prepara por repositorio
        long feminina = datos.crearCategoria(comp, "Feminina").getId();

        api.editarEquipo(compId, equipoRoca, "Rocainómanas", feminina, null).andExpect(status().isOk());

        assertThat(filas(marta)).isEqualTo(2);
        assertThat(filas(lucia)).isEqualTo(1);
        assertThat(etiquetaGuardada(marta, bloque(1))).isEqualTo("BLOQUE_INTENTO_1");
        api.resultadosFicha(compId, equipoRoca).andExpect(status().isOk())
                .andExpect(jsonPath("$.pruebas[0].integrantes[0].puntos").value(10));
    }
}
