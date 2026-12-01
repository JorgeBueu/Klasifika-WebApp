package com.klasifika;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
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
import com.klasifika.entity.Participante;
import com.klasifika.entity.Prueba;
import com.klasifika.entity.Rol;
import com.klasifika.entity.TipoPrueba;
import com.klasifika.entity.Usuario;
import com.klasifika.repository.CategoriaRepository;
import com.klasifika.repository.CompeticionRepository;
import com.klasifika.repository.ParticipanteRepository;
import com.klasifika.repository.PruebaRepository;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Spec 009, T1 (RF1 a RF5, RF10): clasificación por categoría y ficha ampliada. Misma competición
 * que ResultadosOrganizadorIT: "San Granito 2027" EN_CURSO (6 bloques y 4 vías; bloques 10/8/5 y
 * vías 5/10/20/0), con Rocainómanas (Marta y Lucía), Desplome (solo Hugo) y Os do Morrazo (nadie)
 * en Mixta, y una categoría Feminina sin equipos.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({LimpiezaFlywayTest.class, DatosPrueba.class})
class ClasificacionIT {

    private static final ObjectMapper JSON = new ObjectMapper();

    @Autowired private MockMvc mvc;
    @Autowired private DatosPrueba datos;
    @Autowired private CompeticionRepository competiciones;
    @Autowired private CategoriaRepository categorias;
    @Autowired private PruebaRepository pruebas;
    @Autowired private ParticipanteRepository participantes;
    @Autowired private JwtEncoder encoder;

    private Organizacion org;
    private ClienteApi api;
    private long compId;
    private Competicion comp;
    private Categoria mixta;
    private Categoria feminina;
    private long equipoRoca;
    private long equipoDesplome;
    private long equipoVacio;
    private Participante marta;
    private Participante lucia;
    private Participante hugo;
    private String tokenSesionMarta;
    private Usuario uxia;

    @BeforeEach
    void preparar() throws Exception {
        org = datos.crearOrganizacion("bonobo");
        Usuario organizador = datos.crearUsuario(org, Rol.ORGANIZADOR, true, "clave");
        api = new ClienteApi(mvc, datos.token(organizador));
        ClienteParticipante cliente = new ClienteParticipante(mvc);
        compId = api.crearCompeticion("San Granito 2027");
        api.abrirInscripcionCon(compId, 6, 4, ClienteApi.PUNTOS_SAN_GRANITO_MAPA).andExpect(status().isOk());
        comp = competiciones.findById(compId).orElseThrow();
        mixta = categorias.findByCompeticionIdOrderByIdAsc(compId).get(0);
        feminina = datos.crearCategoria(comp, "Feminina");
        String codigoRoca = datos.codigoUnico();
        String codigoDesplome = datos.codigoUnico();
        equipoRoca = datos.crearEquipoDirecto(comp, mixta, "Rocainómanas", codigoRoca).getId();
        equipoDesplome = datos.crearEquipoDirecto(comp, mixta, "Desplome", codigoDesplome).getId();
        equipoVacio = datos.crearEquipoDirecto(comp, mixta, "Os do Morrazo", datos.codigoUnico()).getId();
        JsonNode m = entrar(cliente, codigoRoca, "Marta", "8901");
        marta = participante(m);
        tokenSesionMarta = m.get("tokenSesion").asText();
        lucia = participante(entrar(cliente, codigoRoca, "Lucía", "4827"));
        hugo = participante(entrar(cliente, codigoDesplome, "Hugo", "3718"));
        uxia = datos.crearMonitor(org, "uxia" + UUID.randomUUID().toString().substring(0, 8));
        api.estado(compId, "EN_CURSO").andExpect(status().isOk());
    }

    // --- utilidades ---

    private JsonNode entrar(ClienteParticipante cliente, String codigo, String nombre, String pin)
            throws Exception {
        return JSON.readTree(cliente.unirse(codigo, nombre, null, pin).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString());
    }

    private Participante participante(JsonNode respuesta) {
        return participantes.findById(respuesta.get("participante").get("participanteId").asLong()).orElseThrow();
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

    private JsonNode clasificacion(ClienteApi cliente, long id) throws Exception {
        return JSON.readTree(cliente.resultadosClasificacion(id).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString());
    }

    private JsonNode ficha(long equipoId) throws Exception {
        return JSON.readTree(api.resultadosFicha(compId, equipoId).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString());
    }

    private static JsonNode fila(JsonNode clasificacion, int categoria, String nombre) {
        for (JsonNode f : clasificacion.get("categorias").get(categoria).get("equipos")) {
            if (f.get("nombre").asText().equals(nombre)) {
                return f;
            }
        }
        throw new AssertionError("No hay fila " + nombre + " en la categoría " + categoria);
    }

    private static List<String> nombres(JsonNode clasificacion, int categoria) {
        List<String> r = new ArrayList<>();
        clasificacion.get("categorias").get(categoria).get("equipos").forEach(f -> r.add(f.get("nombre").asText()));
        return r;
    }

    private String tokenCaducado(Usuario u) {
        Instant ahora = Instant.now().truncatedTo(ChronoUnit.SECONDS);
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .subject(String.valueOf(u.getId()))
                .claim("organizacion_id", org.getId())
                .claim("rol", "ORGANIZADOR")
                .issuedAt(ahora.minus(Duration.ofHours(13)))
                .expiresAt(ahora.minus(Duration.ofHours(1)))
                .build();
        return encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();
    }

    // --- cálculo (RF1, RF2, RF3) ---

    @Test
    void alEmpezarTodosEstanACeroEnOrdenAlfabeticoConSuIndicadorDeSinNadieDentro() throws Exception {
        JsonNode c = clasificacion(api, compId);

        assertThat(c.get("estadoCompeticion").asText()).isEqualTo("EN_CURSO");
        // categorías en el orden de la configuración, también la que no tiene equipos
        assertThat(c.get("categorias").size()).isEqualTo(2);
        assertThat(c.get("categorias").get(0).get("categoriaId").asLong()).isEqualTo(mixta.getId());
        assertThat(c.get("categorias").get(0).get("nombre").asText()).isEqualTo("Mixta");
        assertThat(c.get("categorias").get(1).get("categoriaId").asLong()).isEqualTo(feminina.getId());
        assertThat(c.get("categorias").get(1).get("equipos").size()).isZero();

        assertThat(nombres(c, 0)).containsExactly("Desplome", "Os do Morrazo", "Rocainómanas");
        JsonNode desplome = fila(c, 0, "Desplome");
        assertThat(desplome.get("equipoId").asLong()).isEqualTo(equipoDesplome);
        assertThat(desplome.get("posicion").asInt()).isEqualTo(1);
        assertThat(desplome.get("puntos").asInt()).isZero();
        assertThat(desplome.get("empate").asBoolean()).isFalse();
        assertThat(desplome.get("sinNadieDentro").asBoolean()).isFalse();
        assertThat(desplome.get("integrantes").size()).isEqualTo(1);
        assertThat(desplome.get("integrantes").get(0).get("nombre").asText()).isEqualTo("Hugo");

        JsonNode vacio = fila(c, 0, "Os do Morrazo");
        assertThat(vacio.get("equipoId").asLong()).isEqualTo(equipoVacio);
        assertThat(vacio.get("posicion").asInt()).isEqualTo(2);
        assertThat(vacio.get("puntos").asInt()).isZero();
        assertThat(vacio.get("empate").asBoolean()).isFalse();
        assertThat(vacio.get("sinNadieDentro").asBoolean()).isTrue();
        assertThat(vacio.get("integrantes").size()).isZero();

        JsonNode roca = fila(c, 0, "Rocainómanas");
        assertThat(roca.get("posicion").asInt()).isEqualTo(3);
        // integrantes en el orden de entrada
        assertThat(roca.get("integrantes").get(0).get("nombre").asText()).isEqualTo("Marta");
        assertThat(roca.get("integrantes").get(0).get("id").asLong()).isEqualTo(marta.getId());
        assertThat(roca.get("integrantes").get(1).get("nombre").asText()).isEqualTo("Lucía");
    }

    @Test
    void losPuntosSonLaSumaDeLosNivelesYSenZonaCuentaComoHechoConCero() throws Exception {
        datos.crearResultado(marta, bloque(1), "BLOQUE_INTENTO_1", null);
        datos.crearResultado(marta, via(1), "VIA_SIN_ZONA", uxia);

        JsonNode c = clasificacion(api, compId);

        assertThat(nombres(c, 0)).containsExactly("Rocainómanas", "Desplome", "Os do Morrazo");
        JsonNode roca = fila(c, 0, "Rocainómanas");
        assertThat(roca.get("puntos").asInt()).isEqualTo(10);
        assertThat(roca.get("posicion").asInt()).isEqualTo(1);
        assertThat(roca.get("empate").asBoolean()).isFalse();
        // los de 0: posiciones consecutivas, sin empate
        assertThat(fila(c, 0, "Desplome").get("posicion").asInt()).isEqualTo(2);
        assertThat(fila(c, 0, "Os do Morrazo").get("posicion").asInt()).isEqualTo(3);
        assertThat(fila(c, 0, "Desplome").get("empate").asBoolean()).isFalse();
        assertThat(fila(c, 0, "Os do Morrazo").get("empate").asBoolean()).isFalse();
    }

    @Test
    void sumaLosPuntosDeTodosLosIntegrantesYDeTodosLosNiveles() throws Exception {
        datos.crearResultado(marta, bloque(1), "BLOQUE_INTENTO_1", null);   // 10
        datos.crearResultado(marta, via(1), "VIA_ZONA_3", uxia);            // 20
        datos.crearResultado(lucia, bloque(1), "BLOQUE_INTENTO_2", null);   // 8
        datos.crearResultado(lucia, bloque(2), "BLOQUE_INTENTO_3", null);   // 5
        datos.crearResultado(hugo, via(2), "VIA_ZONA_1", null);             // 5

        JsonNode c = clasificacion(api, compId);

        assertThat(fila(c, 0, "Rocainómanas").get("puntos").asInt()).isEqualTo(43);
        assertThat(fila(c, 0, "Desplome").get("puntos").asInt()).isEqualTo(5);
        assertThat(fila(c, 0, "Os do Morrazo").get("puntos").asInt()).isZero();
        assertThat(nombres(c, 0)).containsExactly("Rocainómanas", "Desplome", "Os do Morrazo");
    }

    @Test
    void dosEquiposConLosMismosPuntosComparteLaPosicionConEmpateYElQueTieneCeroNo() throws Exception {
        datos.crearResultado(marta, bloque(1), "BLOQUE_INTENTO_1", null);
        datos.crearResultado(hugo, bloque(1), "BLOQUE_INTENTO_1", null);

        JsonNode c = clasificacion(api, compId);

        // alfabético dentro del empate: Desplome antes que Rocainómanas
        assertThat(nombres(c, 0)).containsExactly("Desplome", "Rocainómanas", "Os do Morrazo");
        assertThat(fila(c, 0, "Desplome").get("posicion").asInt()).isEqualTo(1);
        assertThat(fila(c, 0, "Desplome").get("empate").asBoolean()).isTrue();
        assertThat(fila(c, 0, "Rocainómanas").get("posicion").asInt()).isEqualTo(1);
        assertThat(fila(c, 0, "Rocainómanas").get("empate").asBoolean()).isTrue();
        assertThat(fila(c, 0, "Os do Morrazo").get("posicion").asInt()).isEqualTo(3);
        assertThat(fila(c, 0, "Os do Morrazo").get("empate").asBoolean()).isFalse();
    }

    @Test
    void cadaEquipoEntraEnLaClasificacionDeSuCategoria() throws Exception {
        datos.crearResultado(marta, bloque(1), "BLOQUE_INTENTO_1", null);
        api.editarEquipo(compId, equipoRoca, "Rocainómanas", feminina.getId(), null).andExpect(status().isOk());

        JsonNode c = clasificacion(api, compId);

        assertThat(nombres(c, 0)).containsExactly("Desplome", "Os do Morrazo");
        assertThat(nombres(c, 1)).containsExactly("Rocainómanas");
        assertThat(fila(c, 1, "Rocainómanas").get("posicion").asInt()).isEqualTo(1);
        assertThat(fila(c, 1, "Rocainómanas").get("puntos").asInt()).isEqualTo(10);
    }

    @Test
    void enIndividualLaInscripcionPendienteSaleConSinNadieDentro() throws Exception {
        long indId = api.crearCompeticion("Bloque de iniciación");
        Competicion ind = competiciones.findById(indId).orElseThrow();
        datos.ponerModalidad(ind, 1);
        api.abrirInscripcionCon(indId, 4, 0, ClienteApi.PUNTOS_SAN_GRANITO_MAPA).andExpect(status().isOk());
        Categoria cat = categorias.findByCompeticionIdOrderByIdAsc(indId).get(0);
        Equipo equipoLucia = datos.crearEquipoDirecto(ind, cat, "Lucía", datos.codigoUnico());
        datos.crearEquipoDirecto(ind, cat, "Antón", datos.codigoUnico());
        Participante personaLucia = datos.crearParticipanteDirecto(equipoLucia, "Lucía", "1234");
        api.estado(indId, "EN_CURSO").andExpect(status().isOk());
        Prueba b1 = pruebas.findByCompeticionIdAndTipoOrderByNumeroAsc(indId, TipoPrueba.BLOQUE).get(0);
        datos.crearResultado(personaLucia, b1, "BLOQUE_INTENTO_1", null);

        JsonNode c = clasificacion(api, indId);

        assertThat(c.get("categorias").size()).isEqualTo(1);
        assertThat(nombres(c, 0)).containsExactly("Lucía", "Antón");
        assertThat(fila(c, 0, "Lucía").get("posicion").asInt()).isEqualTo(1);
        assertThat(fila(c, 0, "Lucía").get("puntos").asInt()).isEqualTo(10);
        assertThat(fila(c, 0, "Lucía").get("sinNadieDentro").asBoolean()).isFalse();
        JsonNode anton = fila(c, 0, "Antón");
        assertThat(anton.get("sinNadieDentro").asBoolean()).isTrue();
        assertThat(anton.get("posicion").asInt()).isEqualTo(2);
        assertThat(anton.get("puntos").asInt()).isZero();
        assertThat(anton.get("integrantes").size()).isZero();
    }

    // --- ficha ampliada (RF10, D35) ---

    @Test
    void laFichaTraeEstadoCategoriaPosicionPuntosYElResumenPorPersona() throws Exception {
        datos.crearResultado(marta, bloque(1), "BLOQUE_INTENTO_1", null);   // 10
        datos.crearResultado(marta, bloque(2), "BLOQUE_INTENTO_2", null);   // 8
        datos.crearResultado(marta, via(1), "VIA_ZONA_2", uxia);            // 10
        datos.crearResultado(marta, via(2), "VIA_SIN_ZONA", uxia);          // 0, pero hecha
        datos.crearResultado(lucia, bloque(1), "BLOQUE_INTENTO_3", null);   // 5

        JsonNode f = ficha(equipoRoca);

        assertThat(f.get("estadoCompeticion").asText()).isEqualTo("EN_CURSO");
        assertThat(f.get("categoriaId").asLong()).isEqualTo(mixta.getId());
        assertThat(f.get("categoriaNombre").asText()).isEqualTo("Mixta");
        assertThat(f.get("posicion").asInt()).isEqualTo(1);
        assertThat(f.get("empate").asBoolean()).isFalse();
        assertThat(f.get("puntos").asInt()).isEqualTo(33);
        assertThat(f.get("personas").size()).isEqualTo(2);
        JsonNode pMarta = f.get("personas").get(0);
        assertThat(pMarta.get("participanteId").asLong()).isEqualTo(marta.getId());
        assertThat(pMarta.get("nombre").asText()).isEqualTo("Marta");
        assertThat(pMarta.get("puntos").asInt()).isEqualTo(28);
        assertThat(pMarta.get("bloquesHechos").asInt()).isEqualTo(2);
        assertThat(pMarta.get("totalBloques").asInt()).isEqualTo(6);
        assertThat(pMarta.get("viasHechas").asInt()).isEqualTo(2);
        assertThat(pMarta.get("totalVias").asInt()).isEqualTo(4);
        JsonNode pLucia = f.get("personas").get(1);
        assertThat(pLucia.get("nombre").asText()).isEqualTo("Lucía");
        assertThat(pLucia.get("puntos").asInt()).isEqualTo(5);
        assertThat(pLucia.get("bloquesHechos").asInt()).isEqualTo(1);
        assertThat(pLucia.get("viasHechas").asInt()).isZero();
        // lo que ya traía la ficha sigue ahí
        assertThat(f.get("pruebas").size()).isEqualTo(10);
        assertThat(f.get("integrantes").size()).isEqualTo(2);
    }

    @Test
    void laFichaCuadraConLaFilaDeLaClasificacionYConLaSumaDeLasPersonas() throws Exception {
        datos.crearResultado(marta, bloque(1), "BLOQUE_INTENTO_1", null);
        datos.crearResultado(hugo, bloque(1), "BLOQUE_INTENTO_1", null);
        datos.crearResultado(lucia, via(3), "VIA_ZONA_3", uxia);

        JsonNode c = clasificacion(api, compId);
        for (String nombre : List.of("Rocainómanas", "Desplome")) {
            JsonNode fila = fila(c, 0, nombre);
            JsonNode f = ficha(fila.get("equipoId").asLong());
            int suma = 0;
            for (JsonNode p : f.get("personas")) {
                suma += p.get("puntos").asInt();
            }
            assertThat(f.get("puntos").asInt()).as(nombre).isEqualTo(fila.get("puntos").asInt()).isEqualTo(suma);
            assertThat(f.get("posicion").asInt()).as(nombre).isEqualTo(fila.get("posicion").asInt());
            assertThat(f.get("empate").asBoolean()).as(nombre).isEqualTo(fila.get("empate").asBoolean());
        }
    }

    @Test
    void laFichaDeUnEquipoEmpatadoLoMarcaComoEmpate() throws Exception {
        datos.crearResultado(marta, bloque(1), "BLOQUE_INTENTO_1", null);
        datos.crearResultado(hugo, bloque(1), "BLOQUE_INTENTO_1", null);

        JsonNode f = ficha(equipoDesplome);

        assertThat(f.get("posicion").asInt()).isEqualTo(1);
        assertThat(f.get("empate").asBoolean()).isTrue();
        assertThat(f.get("personas").size()).isEqualTo(1);
        assertThat(f.get("personas").get(0).get("nombre").asText()).isEqualTo("Hugo");
    }

    @Test
    void laFichaDeUnEquipoSinResultadosTieneCeroPuntosYLaPosicionConsecutiva() throws Exception {
        JsonNode f = ficha(equipoRoca);

        assertThat(f.get("puntos").asInt()).isZero();
        assertThat(f.get("posicion").asInt()).isEqualTo(3);
        assertThat(f.get("empate").asBoolean()).isFalse();
        assertThat(f.get("personas").get(0).get("bloquesHechos").asInt()).isZero();
        assertThat(f.get("personas").get(0).get("totalBloques").asInt()).isEqualTo(6);
    }

    // --- estados (RF5) ---

    @Test
    void sePuedeLeerEnEnCursoYFinalizadaYEnLosDemasEstadosDaResultadosCerrados() throws Exception {
        for (EstadoCompeticion estado : List.of(EstadoCompeticion.EN_CURSO, EstadoCompeticion.FINALIZADA)) {
            datos.ponerEstado(comp, estado);

            api.resultadosClasificacion(compId).andExpect(status().isOk())
                    .andExpect(jsonPath("$.estadoCompeticion").value(estado.name()));
            api.resultadosFicha(compId, equipoRoca).andExpect(status().isOk())
                    .andExpect(jsonPath("$.estadoCompeticion").value(estado.name()));
        }
        for (EstadoCompeticion estado : List.of(EstadoCompeticion.BORRADOR,
                EstadoCompeticion.INSCRIPCION_ABIERTA)) {
            datos.ponerEstado(comp, estado);

            api.resultadosClasificacion(compId).andExpect(status().isConflict())
                    .andExpect(content().json(error("RESULTADOS_CERRADOS")));
            api.resultadosFicha(compId, equipoRoca).andExpect(status().isConflict())
                    .andExpect(content().json(error("RESULTADOS_CERRADOS")));
            // el estado va antes que el equipo en el orden de errores (D30)
            api.resultadosFicha(compId, 999999999L).andExpect(status().isConflict())
                    .andExpect(content().json(error("RESULTADOS_CERRADOS")));
        }
    }

    @Test
    void enFinalizadaLaEdicionElRegistroYElBorradoSiguenCerrados() throws Exception {
        datos.crearResultado(marta, bloque(1), "BLOQUE_INTENTO_1", null);
        datos.ponerEstado(comp, EstadoCompeticion.FINALIZADA);

        api.resultadosPrueba(compId, bloque(1).getId(), equipoRoca).andExpect(status().isConflict())
                .andExpect(content().json(error("RESULTADOS_CERRADOS")));
        api.resultadosRegistrar(compId, bloque(1).getId(), ClienteApi.items(marta.getId(), "BLOQUE_INTENTO_2"))
                .andExpect(status().isConflict()).andExpect(content().json(error("RESULTADOS_CERRADOS")));
        api.resultadosBorrar(compId, bloque(1).getId(), marta.getId()).andExpect(status().isConflict())
                .andExpect(content().json(error("RESULTADOS_CERRADOS")));
        // la clasificación final conserva lo que había
        assertThat(fila(clasificacion(api, compId), 0, "Rocainómanas").get("puntos").asInt()).isEqualTo(10);
    }

    // --- credenciales y orden de errores (D30) ---

    @Test
    void sinTokenOConTokenCaducadoDaNoAutenticado() throws Exception {
        String ruta = "/api/competiciones/" + compId + "/resultados/clasificacion";
        String rutaFicha = "/api/competiciones/" + compId + "/resultados/equipos/" + equipoRoca;
        Usuario otro = datos.crearUsuario(org, Rol.ORGANIZADOR, true, "clave");

        mvc.perform(get(ruta)).andExpect(status().isUnauthorized())
                .andExpect(content().json(error("NO_AUTENTICADO")));
        mvc.perform(get(rutaFicha)).andExpect(status().isUnauthorized())
                .andExpect(content().json(error("NO_AUTENTICADO")));
        mvc.perform(get(ruta).header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenCaducado(otro)))
                .andExpect(status().isUnauthorized()).andExpect(content().json(error("NO_AUTENTICADO")));
        mvc.perform(get(rutaFicha).header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenCaducado(otro)))
                .andExpect(status().isUnauthorized()).andExpect(content().json(error("NO_AUTENTICADO")));
    }

    @Test
    void unMonitorOUnaSesionDeParticipanteDanNoAutorizado() throws Exception {
        ClienteApi comoUxia = new ClienteApi(mvc, datos.token(uxia));
        ClienteApi comoMarta = new ClienteApi(mvc, tokenSesionMarta);

        for (ClienteApi cliente : List.of(comoUxia, comoMarta)) {
            cliente.resultadosClasificacion(compId).andExpect(status().isForbidden())
                    .andExpect(content().json(error("NO_AUTORIZADO")));
            cliente.resultadosFicha(compId, equipoRoca).andExpect(status().isForbidden())
                    .andExpect(content().json(error("NO_AUTORIZADO")));
        }
    }

    @Test
    void otraOrganizacionDaCompeticionNoEncontrada() throws Exception {
        Organizacion otraOrg = datos.crearOrganizacion("otra");
        ClienteApi otro = new ClienteApi(mvc, datos.token(datos.crearUsuario(otraOrg, Rol.ORGANIZADOR, true, "clave")));

        otro.resultadosClasificacion(compId).andExpect(status().isNotFound())
                .andExpect(content().json(error("COMPETICION_NO_ENCONTRADA")));
        otro.resultadosFicha(compId, equipoRoca).andExpect(status().isNotFound())
                .andExpect(content().json(error("COMPETICION_NO_ENCONTRADA")));
        api.resultadosClasificacion(999999999L).andExpect(status().isNotFound())
                .andExpect(content().json(error("COMPETICION_NO_ENCONTRADA")));
    }

    @Test
    void laFichaDeUnEquipoInexistenteOSinNadieDentroDaEquipoNoEncontrado() throws Exception {
        api.resultadosFicha(compId, equipoVacio).andExpect(status().isNotFound())
                .andExpect(content().json(error("EQUIPO_NO_ENCONTRADO")));
        api.resultadosFicha(compId, 999999999L).andExpect(status().isNotFound())
                .andExpect(content().json(error("EQUIPO_NO_ENCONTRADO")));
    }

    @Test
    void laEdicionDeUnaPruebaInexistenteDaPruebaNoEncontradaAntesQueEquipoNoEncontrado() throws Exception {
        api.resultadosPrueba(compId, 999999999L, equipoRoca).andExpect(status().isNotFound())
                .andExpect(content().json(error("PRUEBA_NO_ENCONTRADA")));
        api.resultadosPrueba(compId, 999999999L, 999999999L).andExpect(status().isNotFound())
                .andExpect(content().json(error("PRUEBA_NO_ENCONTRADA")));
        api.resultadosPrueba(compId, bloque(1).getId(), equipoVacio).andExpect(status().isNotFound())
                .andExpect(content().json(error("EQUIPO_NO_ENCONTRADO")));
    }
}
