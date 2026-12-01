package com.klasifika;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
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
import com.klasifika.entity.EstadoCompeticion;
import com.klasifika.entity.Organizacion;
import com.klasifika.entity.Rol;
import com.klasifika.error.ErrorRespuesta;
import com.klasifika.error.ManejadorErrores;
import com.klasifika.repository.EquipoRepository;
import com.klasifika.repository.ParticipanteRepository;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/**
 * Equipos del organizador: RF1 a RF7, RF22, RF24, RF32 (MONITOR y sin token), RF34 y RF41
 * en el servidor.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({LimpiezaFlywayTest.class, DatosPrueba.class})
class EquiposIT {

    private static final ObjectMapper JSON = new ObjectMapper();
    private static final String ALFABETO = "ABCDEFGHJKMNPQRSTUVWXYZ23456789";

    @Autowired private MockMvc mvc;
    @Autowired private DatosPrueba datos;
    @Autowired private EquipoRepository equipos;
    @Autowired private ParticipanteRepository participantes;

    private Organizacion org;
    private ClienteApi api;
    private Competicion comp;
    private Categoria mixta;
    private Categoria masculina;
    private Categoria feminina;

    @BeforeEach
    void preparar() {
        org = datos.crearOrganizacion("bonobo");
        api = new ClienteApi(mvc, datos.token(datos.crearUsuario(org, Rol.ORGANIZADOR, true, "clave")));
        comp = datos.crearCompeticion(org, "San Granito 2027", LocalDate.of(2027, 6, 19));
        mixta = datos.crearCategoria(comp, "Mixta");
        masculina = datos.crearCategoria(comp, "Masculina");
        feminina = datos.crearCategoria(comp, "Feminina");
        datos.ponerEstado(comp, EstadoCompeticion.INSCRIPCION_ABIERTA);
    }

    private static String cuerpo(String nombre, Object categoriaId) {
        return "{\"nombre\":\"" + nombre + "\",\"categoriaId\":" + categoriaId + "}";
    }

    private static JsonNode leer(ResultActions r) throws Exception {
        return JSON.readTree(r.andReturn().getResponse().getContentAsString());
    }

    private static String error(String codigo) {
        return "{\"codigos\":[\"" + codigo + "\"]}";
    }

    private long alta(String nombre, Categoria categoria) throws Exception {
        return leer(api.crearEquipo(comp.getId(), cuerpo(nombre, categoria.getId()))
                .andExpect(status().isCreated())).get("id").asLong();
    }

    // --- Alta (RF1, RF2, RF3, RF4, RF7) ---

    @Test
    void altaDeTresEquiposConCodigosDistintosYSinPagar() throws Exception {
        JsonNode r1 = leer(api.crearEquipo(comp.getId(), cuerpo("Rocainómanas", mixta.getId()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.nombre").value("Rocainómanas"))
                .andExpect(jsonPath("$.categoriaNombre").value("Mixta"))
                .andExpect(jsonPath("$.participantes.length()").value(0)));
        JsonNode r2 = leer(api.crearEquipo(comp.getId(), cuerpo("Croquis", masculina.getId()))
                .andExpect(status().isCreated()));
        JsonNode r3 = leer(api.crearEquipo(comp.getId(), cuerpo("Fisura Fina", feminina.getId()))
                .andExpect(status().isCreated()));

        Set<String> codigos = new HashSet<>();
        for (JsonNode r : List.of(r1, r2, r3)) {
            String codigo = r.get("codigo").asText();
            assertThat(codigo).hasSize(6);
            assertThat(codigo.chars().allMatch(c -> ALFABETO.indexOf(c) >= 0)).isTrue();
            codigos.add(codigo);
            Equipo e = equipos.findById(r.get("id").asLong()).orElseThrow();
            assertThat(e.isPagado()).isFalse();
            assertThat(e.getFechaPago()).isNull();
        }
        assertThat(codigos).hasSize(3);

        JsonNode lista = leer(api.equipos(comp.getId()).andExpect(status().isOk()));
        assertThat(lista.get("equipos")).hasSize(3);
        Set<String> enLista = new HashSet<>();
        lista.get("equipos").forEach(e -> enLista.add(e.get("codigo").asText()));
        assertThat(enLista).isEqualTo(codigos);
    }

    @Test
    void elNombreDuplicadoSeCompruebaSinMayusculasNiEspaciosPeroConAcentos() throws Exception {
        alta("Rocainómanas", mixta);

        api.crearEquipo(comp.getId(), cuerpo(" rocainómanas", mixta.getId()))
                .andExpect(status().isConflict()).andExpect(content().json(error("EQUIPO_DUPLICADO")));
        api.crearEquipo(comp.getId(), cuerpo("ROCAINÓMANAS", mixta.getId()))
                .andExpect(status().isConflict()).andExpect(content().json(error("EQUIPO_DUPLICADO")));
        api.crearEquipo(comp.getId(), cuerpo("Rocainomanas", mixta.getId()))
                .andExpect(status().isCreated());
    }

    @Test
    void elMismoNombreEnOtraCompeticionEsValido() throws Exception {
        alta("Rocainómanas", mixta);
        Competicion otra = datos.crearCompeticion(org, "Copa", LocalDate.of(2027, 7, 1));
        Categoria cat = datos.crearCategoria(otra, "Mixta");
        datos.ponerEstado(otra, EstadoCompeticion.INSCRIPCION_ABIERTA);

        api.crearEquipo(otra.getId(), cuerpo("Rocainómanas", cat.getId())).andExpect(status().isCreated());
    }

    @Test
    void nombreVacioOSoloEspaciosEsVacioYDe51CaracteresDemasiadoLargo() throws Exception {
        api.crearEquipo(comp.getId(), cuerpo("", mixta.getId())).andExpect(status().isBadRequest())
                .andExpect(content().json(error("NOMBRE_EQUIPO_VACIO")));
        api.crearEquipo(comp.getId(), cuerpo("   ", mixta.getId())).andExpect(status().isBadRequest())
                .andExpect(content().json(error("NOMBRE_EQUIPO_VACIO")));
        api.crearEquipo(comp.getId(), "{\"categoriaId\":" + mixta.getId() + "}")
                .andExpect(status().isBadRequest()).andExpect(content().json(error("NOMBRE_EQUIPO_VACIO")));
        api.crearEquipo(comp.getId(), cuerpo("a".repeat(51), mixta.getId()))
                .andExpect(status().isBadRequest())
                .andExpect(content().json(error("NOMBRE_EQUIPO_DEMASIADO_LARGO")));
        api.crearEquipo(comp.getId(), cuerpo("a".repeat(50), mixta.getId()))
                .andExpect(status().isCreated());
    }

    @Test
    void categoriaDeOtraCompeticionInexistenteOQueNoEsUnNumeroEsNoEncontrada() throws Exception {
        Competicion otra = datos.crearCompeticion(org, "Copa", LocalDate.of(2027, 7, 1));
        Categoria ajena = datos.crearCategoria(otra, "Mixta");
        String noEncontrada = error("CATEGORIA_NO_ENCONTRADA");

        api.crearEquipo(comp.getId(), cuerpo("Croquis", ajena.getId()))
                .andExpect(status().isNotFound()).andExpect(content().json(noEncontrada));
        api.crearEquipo(comp.getId(), cuerpo("Croquis", 999999))
                .andExpect(status().isNotFound()).andExpect(content().json(noEncontrada));
        api.crearEquipo(comp.getId(), cuerpo("Croquis", "\"abc\""))
                .andExpect(status().isNotFound()).andExpect(content().json(noEncontrada));
        api.crearEquipo(comp.getId(), "{\"nombre\":\"Croquis\"}")
                .andExpect(status().isNotFound()).andExpect(content().json(noEncontrada));
    }

    @Test
    void conNombreVacioYCategoriaMalaSoloSaleElErrorDelNombre() throws Exception {
        api.crearEquipo(comp.getId(), cuerpo("", 999999)).andExpect(status().isBadRequest())
                .andExpect(content().json(error("NOMBRE_EQUIPO_VACIO")))
                .andExpect(jsonPath("$.codigos.length()").value(1));
    }

    // --- Edición (RF22) ---

    @Test
    void renombrarYCambiarDeCategoriaNoCambiaElCodigo() throws Exception {
        long id = alta("Croquis", masculina);
        String codigo = equipos.findById(id).orElseThrow().getCodigo();

        // solo cambian las mayúsculas del propio nombre: permitido
        api.editarEquipo(comp.getId(), id, cuerpo("CROQUIS", masculina.getId()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.nombre").value("CROQUIS"));
        api.editarEquipo(comp.getId(), id, cuerpo("Croquis Bueu", mixta.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").value("Croquis Bueu"))
                .andExpect(jsonPath("$.categoriaNombre").value("Mixta"))
                .andExpect(jsonPath("$.codigo").value(codigo));
        assertThat(equipos.findById(id).orElseThrow().getCodigo()).isEqualTo(codigo);
    }

    @Test
    void renombrarAUnNombreDeOtroEquipoEsDuplicado() throws Exception {
        alta("Rocainómanas", mixta);
        long croquis = alta("Croquis", masculina);

        api.editarEquipo(comp.getId(), croquis, cuerpo("rocainómanas", masculina.getId()))
                .andExpect(status().isConflict()).andExpect(content().json(error("EQUIPO_DUPLICADO")));
    }

    @Test
    void unaInsercionDirectaQueChocaConElIndiceDeNombreSeTraduceAEquipoDuplicado() {
        datos.crearEquipoDirecto(comp, mixta, "Rocainómanas", "K7M4XQ");

        DataIntegrityViolationException e = assertThrows(DataIntegrityViolationException.class,
                () -> datos.crearEquipoDirecto(comp, mixta, " rocainómanas", "P3R5TA"));

        ResponseEntity<ErrorRespuesta> respuesta = new ManejadorErrores().integridad(e);
        assertThat(respuesta.getStatusCode().value()).isEqualTo(409);
        assertThat(respuesta.getBody().codigos()).containsExactly("EQUIPO_DUPLICADO");
    }

    // --- Lista (RF5) ---

    @Test
    void laListaTraeCategoriaCodigoYParticipantesEnOrdenDeEntradaSinDatosSecretos() throws Exception {
        long id = alta("Rocainómanas", mixta);
        Equipo equipo = equipos.findById(id).orElseThrow();
        datos.crearParticipanteDirecto(equipo, "Lucía", "4827");
        datos.crearParticipanteDirecto(equipo, "Marta", "8901");
        alta("Croquis", masculina);

        ResultActions lista = api.equipos(comp.getId()).andExpect(status().isOk())
                .andExpect(jsonPath("$.competicionNombre").value(comp.getNombre()))
                .andExpect(jsonPath("$.estado").value("INSCRIPCION_ABIERTA"))
                .andExpect(jsonPath("$.personasPorEquipo").value(2))
                .andExpect(jsonPath("$.totalEquipos").value(2))
                .andExpect(jsonPath("$.categorias.length()").value(3))
                .andExpect(jsonPath("$.equipos[0].nombre").value("Rocainómanas"))
                .andExpect(jsonPath("$.equipos[0].categoriaNombre").value("Mixta"))
                .andExpect(jsonPath("$.equipos[0].codigo").value(equipo.getCodigo()))
                .andExpect(jsonPath("$.equipos[0].participantes[0].nombre").value("Lucía"))
                .andExpect(jsonPath("$.equipos[0].participantes[1].nombre").value("Marta"))
                .andExpect(jsonPath("$.equipos[1].participantes.length()").value(0));

        String texto = lista.andReturn().getResponse().getContentAsString().toLowerCase();
        for (String prohibido : List.of("hash", "pin", "intentos", "bloqueo", "sesion", "token")) {
            assertThat(texto).doesNotContain(prohibido);
        }
    }

    // --- Baja ---

    @Test
    void eliminarUnEquipoBorraSusParticipantes() throws Exception {
        long id = alta("Rocainómanas", mixta);
        Equipo equipo = equipos.findById(id).orElseThrow();
        datos.crearParticipanteDirecto(equipo, "Lucía", "4827");
        long otro = alta("Croquis", masculina);
        datos.crearParticipanteDirecto(equipos.findById(otro).orElseThrow(), "Noa", "4827");

        api.eliminarEquipo(comp.getId(), id).andExpect(status().isNoContent());

        assertThat(equipos.findById(id)).isEmpty();
        assertThat(participantes.countByEquipoId(id)).isZero();
        assertThat(participantes.countByEquipoId(otro)).isEqualTo(1);
    }

    // --- Estados (RF6) ---

    @Test
    void enBorradorYFinalizadaLasEscriturasDanInscripcionCerrada() throws Exception {
        long id = alta("Rocainómanas", mixta);
        for (EstadoCompeticion estado : List.of(EstadoCompeticion.BORRADOR, EstadoCompeticion.FINALIZADA)) {
            datos.ponerEstado(comp, estado);
            String cerrada = error("INSCRIPCION_CERRADA");

            api.crearEquipo(comp.getId(), cuerpo("Croquis", masculina.getId()))
                    .andExpect(status().isConflict()).andExpect(content().json(cerrada));
            api.editarEquipo(comp.getId(), id, cuerpo("Otro", mixta.getId()))
                    .andExpect(status().isConflict()).andExpect(content().json(cerrada));
            api.cambiarCodigo(comp.getId(), id)
                    .andExpect(status().isConflict()).andExpect(content().json(cerrada));
            api.eliminarEquipo(comp.getId(), id)
                    .andExpect(status().isConflict()).andExpect(content().json(cerrada));
            // y la lista se lee igual
            api.equipos(comp.getId()).andExpect(status().isOk())
                    .andExpect(jsonPath("$.totalEquipos").value(1));
        }
    }

    @Test
    void enCursoLasEscriturasFuncionanYLaListaSeLeeEnLosCuatroEstados() throws Exception {
        datos.ponerEstado(comp, EstadoCompeticion.EN_CURSO);

        long id = alta("Rocainómanas", mixta);
        api.editarEquipo(comp.getId(), id, cuerpo("Rocainómanas B", mixta.getId())).andExpect(status().isOk());
        api.cambiarCodigo(comp.getId(), id).andExpect(status().isOk());

        for (EstadoCompeticion estado : EstadoCompeticion.values()) {
            datos.ponerEstado(comp, estado);
            api.equipos(comp.getId()).andExpect(status().isOk())
                    .andExpect(jsonPath("$.estado").value(estado.name()));
        }

        datos.ponerEstado(comp, EstadoCompeticion.EN_CURSO);
        api.eliminarEquipo(comp.getId(), id).andExpect(status().isNoContent());
    }

    @Test
    void unEquipoInexistenteEnUnaCompeticionFinalizadaEsEquipoNoEncontrado() throws Exception {
        datos.ponerEstado(comp, EstadoCompeticion.FINALIZADA);
        String noEncontrado = error("EQUIPO_NO_ENCONTRADO");

        api.editarEquipo(comp.getId(), 999999, cuerpo("X", mixta.getId()))
                .andExpect(status().isNotFound()).andExpect(content().json(noEncontrado));
        api.eliminarEquipo(comp.getId(), 999999)
                .andExpect(status().isNotFound()).andExpect(content().json(noEncontrado));
        api.cambiarCodigo(comp.getId(), 999999)
                .andExpect(status().isNotFound()).andExpect(content().json(noEncontrado));
        api.eliminarEquipo(comp.getId(), "abc")
                .andExpect(status().isNotFound()).andExpect(content().json(noEncontrado));
    }

    // --- Acceso (RF32, RF15) ---

    @Test
    void otraOrganizacionVeLaCompeticionComoInexistente() throws Exception {
        long id = alta("Rocainómanas", mixta);
        Organizacion otraOrg = datos.crearOrganizacion("otra");
        ClienteApi ajeno = new ClienteApi(mvc,
                datos.token(datos.crearUsuario(otraOrg, Rol.ORGANIZADOR, true, "clave")));
        String noEncontrada = error("COMPETICION_NO_ENCONTRADA");

        ajeno.equipos(comp.getId()).andExpect(status().isNotFound()).andExpect(content().json(noEncontrada));
        ajeno.crearEquipo(comp.getId(), cuerpo("Croquis", mixta.getId()))
                .andExpect(status().isNotFound()).andExpect(content().json(noEncontrada));
        ajeno.cambiarCodigo(comp.getId(), id)
                .andExpect(status().isNotFound()).andExpect(content().json(noEncontrada));
    }

    @Test
    void unMonitorRecibe403YSinTokenRecibe401() throws Exception {
        ClienteApi monitor = new ClienteApi(mvc,
                datos.token(datos.crearUsuario(org, Rol.MONITOR, true, "clave")));

        monitor.equipos(comp.getId()).andExpect(status().isForbidden())
                .andExpect(content().json(error("NO_AUTORIZADO")));
        monitor.crearEquipo(comp.getId(), cuerpo("Croquis", mixta.getId()))
                .andExpect(status().isForbidden()).andExpect(content().json(error("NO_AUTORIZADO")));

        mvc.perform(get("/api/competiciones/" + comp.getId() + "/equipos"))
                .andExpect(status().isUnauthorized()).andExpect(content().json(error("NO_AUTENTICADO")));
        mvc.perform(post("/api/competiciones/" + comp.getId() + "/equipos"))
                .andExpect(status().isUnauthorized()).andExpect(content().json(error("NO_AUTENTICADO")));
    }
}
