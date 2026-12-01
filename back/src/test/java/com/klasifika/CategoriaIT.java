package com.klasifika;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.klasifika.config.LimpiezaFlywayTest;
import com.klasifika.entity.Categoria;
import com.klasifika.entity.Competicion;
import com.klasifika.entity.EstadoCompeticion;
import com.klasifika.entity.Organizacion;
import com.klasifika.entity.Rol;
import com.klasifika.error.ErrorRespuesta;
import com.klasifika.error.ManejadorErrores;
import com.klasifika.repository.CategoriaRepository;
import com.klasifika.repository.CompeticionRepository;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** RF22, RF23, RF24 y RF34 (categorías) y RF15. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({LimpiezaFlywayTest.class, DatosPrueba.class})
class CategoriaIT {

    @Autowired private MockMvc mvc;
    @Autowired private DatosPrueba datos;
    @Autowired private CompeticionRepository competiciones;
    @Autowired private CategoriaRepository categorias;

    private Organizacion org;
    private String token;
    private Competicion comp;

    @BeforeEach
    void preparar() {
        org = datos.crearOrganizacion("bonobo");
        token = datos.token(datos.crearUsuario(org, Rol.ORGANIZADOR, true, "clave"));
        comp = datos.crearCompeticion(org, "San Granito 2027", LocalDate.of(2027, 6, 19));
    }

    private ResultActions alta(Competicion c, String json) throws Exception {
        return mvc.perform(post("/api/competiciones/" + c.getId() + "/categorias")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private ResultActions renombrar(Competicion c, Object catId, String json) throws Exception {
        return mvc.perform(put("/api/competiciones/" + c.getId() + "/categorias/" + catId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private ResultActions baja(Competicion c, Object catId) throws Exception {
        return mvc.perform(delete("/api/competiciones/" + c.getId() + "/categorias/" + catId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token));
    }

    private Categoria categoria(Competicion c, String nombre) {
        return categorias.save(new Categoria(c, nombre));
    }

    private static String nombre(String n) {
        return "{\"nombre\":\"" + n + "\"}";
    }

    // --- Alta ---

    @Test
    void altaRecortaEspaciosYApareceEnElDetalle() throws Exception {
        alta(comp, nombre("  Mixta ")).andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.nombre").value("Mixta"));
        alta(comp, nombre("Masculina")).andExpect(status().isCreated());

        mvc.perform(get("/api/competiciones/" + comp.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(jsonPath("$.categorias.length()").value(2))
                .andExpect(jsonPath("$.categorias[0].nombre").value("Mixta"))
                .andExpect(jsonPath("$.categorias[1].nombre").value("Masculina"));
    }

    @Test
    void mixtaYMixtaConEspaciosSonDuplicadasPeroMixtaConAcentoNoNiDosEspaciosInternos()
            throws Exception {
        String duplicada = "{\"codigos\":[\"CATEGORIA_DUPLICADA\"]}";
        alta(comp, nombre("Mixta")).andExpect(status().isCreated());
        alta(comp, nombre("mixta")).andExpect(status().isConflict()).andExpect(content().json(duplicada));
        alta(comp, nombre(" Mixta ")).andExpect(status().isConflict()).andExpect(content().json(duplicada));
        alta(comp, nombre("MIXTA")).andExpect(status().isConflict()).andExpect(content().json(duplicada));
        alta(comp, nombre("Míxta")).andExpect(status().isCreated());
        alta(comp, nombre("Sub 18")).andExpect(status().isCreated());
        alta(comp, nombre("Sub  18")).andExpect(status().isCreated());
        assertThat(categorias.countByCompeticionId(comp.getId())).isEqualTo(4);
    }

    @Test
    void elMismoNombreEnOtraCompeticionEsValido() throws Exception {
        Competicion otra = datos.crearCompeticion(org, "Copa", LocalDate.of(2027, 7, 1));
        alta(comp, nombre("Mixta")).andExpect(status().isCreated());
        alta(otra, nombre("Mixta")).andExpect(status().isCreated());
    }

    @Test
    void nombreVacioSoloEspaciosOAusenteEsVacio() throws Exception {
        String vacio = "{\"codigos\":[\"NOMBRE_CATEGORIA_VACIO\"]}";
        alta(comp, nombre("")).andExpect(status().isBadRequest()).andExpect(content().json(vacio));
        alta(comp, nombre("   ")).andExpect(status().isBadRequest()).andExpect(content().json(vacio));
        alta(comp, "{}").andExpect(status().isBadRequest()).andExpect(content().json(vacio));
    }

    @Test
    void nombreDe51CaracteresEsDemasiadoLargoYDe50SeAcepta() throws Exception {
        alta(comp, nombre("a".repeat(51))).andExpect(status().isBadRequest())
                .andExpect(content().json("{\"codigos\":[\"NOMBRE_CATEGORIA_DEMASIADO_LARGO\"]}"));
        alta(comp, nombre("a".repeat(50))).andExpect(status().isCreated());
    }

    @Test
    void jsonMalFormadoDaPeticionInvalida() throws Exception {
        alta(comp, "{nombre").andExpect(status().isBadRequest())
                .andExpect(content().json("{\"codigos\":[\"PETICION_INVALIDA\"]}"));
    }

    // --- Renombrar ---

    @Test
    void renombrarCambiaElNombreYPermiteCambiarSoloMayusculas() throws Exception {
        Categoria c = categoria(comp, "Mixta");
        renombrar(comp, c.getId(), nombre(" Femenina ")).andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(c.getId()))
                .andExpect(jsonPath("$.nombre").value("Femenina"));
        // Cambiar solo mayúsculas de la propia categoría no es un duplicado
        renombrar(comp, c.getId(), nombre("FEMENINA")).andExpect(status().isOk());
        assertThat(categorias.findById(c.getId()).orElseThrow().getNombre()).isEqualTo("FEMENINA");
    }

    @Test
    void renombrarAUnNombreQueYaTieneOtraCategoriaEsDuplicado() throws Exception {
        categoria(comp, "Mixta");
        Categoria otra = categoria(comp, "Femenina");
        renombrar(comp, otra.getId(), nombre(" mixta "))
                .andExpect(status().isConflict())
                .andExpect(content().json("{\"codigos\":[\"CATEGORIA_DUPLICADA\"]}"));
    }

    @Test
    void renombrarValidaElNombre() throws Exception {
        Categoria c = categoria(comp, "Mixta");
        renombrar(comp, c.getId(), nombre(" ")).andExpect(status().isBadRequest())
                .andExpect(content().json("{\"codigos\":[\"NOMBRE_CATEGORIA_VACIO\"]}"));
        renombrar(comp, c.getId(), nombre("a".repeat(51))).andExpect(status().isBadRequest())
                .andExpect(content().json("{\"codigos\":[\"NOMBRE_CATEGORIA_DEMASIADO_LARGO\"]}"));
    }

    // --- Baja ---

    @Test
    void bajaEliminaLaCategoria() throws Exception {
        Categoria c = categoria(comp, "Mixta");
        baja(comp, c.getId()).andExpect(status().isNoContent());
        assertThat(categorias.findById(c.getId())).isEmpty();
        // Se puede volver a crear con el mismo nombre
        alta(comp, nombre("Mixta")).andExpect(status().isCreated());
    }

    // --- Categoría de otra competición, otra organización, ids raros ---

    @Test
    void categoriaDeOtraCompeticionDaCategoriaNoEncontrada() throws Exception {
        Competicion otra = datos.crearCompeticion(org, "Copa", LocalDate.of(2027, 7, 1));
        Categoria ajena = categoria(otra, "Mixta");
        String esperado = "{\"codigos\":[\"CATEGORIA_NO_ENCONTRADA\"]}";
        renombrar(comp, ajena.getId(), nombre("Nueva")).andExpect(status().isNotFound())
                .andExpect(content().json(esperado));
        baja(comp, ajena.getId()).andExpect(status().isNotFound()).andExpect(content().json(esperado));
        baja(comp, 999999999L).andExpect(status().isNotFound()).andExpect(content().json(esperado));
        baja(comp, "abc").andExpect(status().isNotFound()).andExpect(content().json(esperado));
        assertThat(categorias.findById(ajena.getId())).isPresent();
    }

    @Test
    void otraOrganizacionRecibeCompeticionNoEncontradaEnTodasLasOperaciones() throws Exception {
        Categoria c = categoria(comp, "Mixta");
        Organizacion otra = datos.crearOrganizacion("otra");
        String tokenOtra = datos.token(datos.crearUsuario(otra, Rol.ORGANIZADOR, true, "clave"));
        String esperado = "{\"codigos\":[\"COMPETICION_NO_ENCONTRADA\"]}";
        String base = "/api/competiciones/" + comp.getId() + "/categorias";
        String auth = "Bearer " + tokenOtra;

        mvc.perform(post(base).header(HttpHeaders.AUTHORIZATION, auth)
                        .contentType(MediaType.APPLICATION_JSON).content(nombre("X")))
                .andExpect(status().isNotFound()).andExpect(content().json(esperado));
        mvc.perform(put(base + "/" + c.getId()).header(HttpHeaders.AUTHORIZATION, auth)
                        .contentType(MediaType.APPLICATION_JSON).content(nombre("X")))
                .andExpect(status().isNotFound()).andExpect(content().json(esperado));
        mvc.perform(delete(base + "/" + c.getId()).header(HttpHeaders.AUTHORIZATION, auth))
                .andExpect(status().isNotFound()).andExpect(content().json(esperado));
        assertThat(categorias.countByCompeticionId(comp.getId())).isEqualTo(1);
    }

    @Test
    void competicionConIdNoNumericoDa404() throws Exception {
        mvc.perform(post("/api/competiciones/abc/categorias")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content(nombre("X")))
                .andExpect(status().isNotFound())
                .andExpect(content().json("{\"codigos\":[\"COMPETICION_NO_ENCONTRADA\"]}"));
    }

    // --- Bloqueo (RF34) ---

    @Test
    void enCursoYFinalizadaBloqueanAltaRenombradoYBaja() throws Exception {
        Categoria c = categoria(comp, "Mixta");
        String bloqueada = "{\"codigos\":[\"CONFIGURACION_BLOQUEADA\"]}";
        for (EstadoCompeticion estado : new EstadoCompeticion[] {
                EstadoCompeticion.EN_CURSO, EstadoCompeticion.FINALIZADA}) {
            comp.setEstado(estado);
            competiciones.save(comp);
            alta(comp, nombre("Femenina")).andExpect(status().isConflict()).andExpect(content().json(bloqueada));
            renombrar(comp, c.getId(), nombre("Otra")).andExpect(status().isConflict())
                    .andExpect(content().json(bloqueada));
            baja(comp, c.getId()).andExpect(status().isConflict()).andExpect(content().json(bloqueada));
            // El bloqueo se comprueba antes que la validación
            alta(comp, nombre("")).andExpect(status().isConflict()).andExpect(content().json(bloqueada));
        }
        assertThat(categorias.findByCompeticionIdOrderByIdAsc(comp.getId()))
                .extracting(Categoria::getNombre).containsExactly("Mixta");
    }

    @Test
    void inscripcionAbiertaPermiteCambiarCategorias() throws Exception {
        comp.setEstado(EstadoCompeticion.INSCRIPCION_ABIERTA);
        competiciones.save(comp);
        alta(comp, nombre("Mixta")).andExpect(status().isCreated());
    }

    // --- Índice único como garantía final ---

    @Test
    void unaInsercionDirectaQueChocaConElIndiceSeTraduceACategoriaDuplicada() {
        categoria(comp, "Mixta");
        // Se salta la comprobación previa del servicio: es lo que pasaría con dos peticiones a la vez
        DataIntegrityViolationException e = assertThrows(DataIntegrityViolationException.class,
                () -> categorias.saveAndFlush(new Categoria(comp, " mixta")));

        ResponseEntity<ErrorRespuesta> respuesta = new ManejadorErrores().integridad(e);
        assertThat(respuesta.getStatusCode().value()).isEqualTo(409);
        assertThat(respuesta.getBody().codigos()).isEqualTo(List.of("CATEGORIA_DUPLICADA"));
    }

    @Test
    void unaInsercionDirectaDeCompeticionDuplicadaSeTraduceACompeticionDuplicada() {
        Competicion primera = datos.crearCompeticion(org, "Copa", LocalDate.of(2027, 7, 1));
        DataIntegrityViolationException e = assertThrows(DataIntegrityViolationException.class,
                () -> competiciones.saveAndFlush(new Competicion(org,
                        "  " + primera.getNombre().toUpperCase(), LocalDate.of(2027, 7, 2))));

        ResponseEntity<ErrorRespuesta> respuesta = new ManejadorErrores().integridad(e);
        assertThat(respuesta.getStatusCode().value()).isEqualTo(409);
        assertThat(respuesta.getBody().codigos()).isEqualTo(List.of("COMPETICION_DUPLICADA"));
    }

    @Test
    void otraRestriccionDeLaBaseDeDatosNoSeTomaPorUnDuplicado() {
        ResponseEntity<ErrorRespuesta> respuesta = new ManejadorErrores()
                .integridad(new DataIntegrityViolationException("algo raro"));
        assertThat(respuesta.getStatusCode().value()).isEqualTo(409);
        assertThat(respuesta.getBody().codigos()).isEqualTo(List.of("PETICION_INVALIDA"));
    }
}
