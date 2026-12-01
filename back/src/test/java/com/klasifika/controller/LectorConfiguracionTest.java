package com.klasifika.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.klasifika.dto.ConfiguracionRequest;
import com.klasifika.error.NegocioException;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpStatus;

/**
 * D3: el cuerpo se lee a mano para que un tipo malo en un campo no oculte los demás errores.
 * Solo la versión mal formada o un cuerpo que no es un objeto rechazan la petición entera.
 */
class LectorConfiguracionTest {

    private static final ObjectMapper JSON = new ObjectMapper();

    private static ConfiguracionRequest leer(String json) throws Exception {
        return LectorConfiguracion.leer(JSON.readTree(json));
    }

    private static void assertPeticionInvalida(String json) throws Exception {
        JsonNode nodo = JSON.readTree(json);
        assertThatThrownBy(() -> LectorConfiguracion.leer(nodo))
                .isInstanceOfSatisfying(NegocioException.class, e -> {
                    assertThat(e.getEstado()).isEqualTo(HttpStatus.BAD_REQUEST);
                    assertThat(e.getCodigos()).containsExactly("PETICION_INVALIDA");
                });
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{\"nombre\":\"X\"}",
            "{\"version\":\"abc\"}",
            "{\"version\":\"3\"}",
            "{\"version\":3.5}",
            "{\"version\":true}",
            "{\"version\":null}"})
    void versionAusenteOMalFormadaEsPeticionInvalida(String json) throws Exception {
        assertPeticionInvalida(json);
    }

    @ParameterizedTest
    @ValueSource(strings = {"[]", "[{\"version\":1}]", "5", "\"texto\"", "null"})
    void unCuerpoQueNoEsUnObjetoEsPeticionInvalida(String json) throws Exception {
        assertPeticionInvalida(json);
    }

    @Test
    void unCuerpoCorrectoSeLeeEntero() throws Exception {
        ConfiguracionRequest r = leer("""
                {"nombre":"San Granito 2027","fechaEvento":"2027-06-13","personasPorEquipo":2,
                 "numBloques":16,"numVias":10,"numIntentos":5,"numZonas":2,
                 "puntos":{"BLOQUE_INTENTO_1":10,"VIA_SIN_ZONA":0},"version":3}""");

        assertThat(r.nombre()).isEqualTo("San Granito 2027");
        assertThat(r.fechaEvento()).isEqualTo("2027-06-13");
        assertThat(r.personasPorEquipo()).isEqualTo(2);
        assertThat(r.numBloques()).isEqualTo(16);
        assertThat(r.numVias()).isEqualTo(10);
        assertThat(r.numIntentos()).isEqualTo(5);
        assertThat(r.numZonas()).isEqualTo(2);
        assertThat(r.puntos()).containsEntry("BLOQUE_INTENTO_1", 10).containsEntry("VIA_SIN_ZONA", 0);
        assertThat(r.version()).isEqualTo(3L);
    }

    @Test
    void unCampoQueFaltaSeLeeComoNull() throws Exception {
        ConfiguracionRequest r = leer("{\"version\":0}");
        assertThat(r.nombre()).isNull();
        assertThat(r.fechaEvento()).isNull();
        assertThat(r.personasPorEquipo()).isNull();
        assertThat(r.numBloques()).isNull();
        assertThat(r.numVias()).isNull();
        assertThat(r.numIntentos()).isNull();
        assertThat(r.numZonas()).isNull();
        assertThat(r.puntos()).isNull();
        assertThat(r.version()).isZero();
    }

    @Test
    void unNumeroDePruebasQueNoEsEnteroSeLeeComoNull() throws Exception {
        assertThat(leer("{\"numBloques\":\"abc\",\"version\":1}").numBloques()).isNull();
        assertThat(leer("{\"numBloques\":2.5,\"version\":1}").numBloques()).isNull();
        assertThat(leer("{\"numVias\":\"abc\",\"version\":1}").numVias()).isNull();
        assertThat(leer("{\"personasPorEquipo\":1.5,\"version\":1}").personasPorEquipo()).isNull();
    }

    @Test
    void elNumeroDeIntentosYDeZonasQueNoEsEnteroSeLeeComoNull() throws Exception {
        for (String malo : new String[] {"\"3\"", "2.5", "true", "null"}) {
            assertThat(leer("{\"numIntentos\":" + malo + ",\"version\":1}").numIntentos()).isNull();
            assertThat(leer("{\"numZonas\":" + malo + ",\"version\":1}").numZonas()).isNull();
        }
        assertThat(leer("{\"numIntentos\":5,\"version\":1}").numIntentos()).isEqualTo(5);
        assertThat(leer("{\"numZonas\":5,\"version\":1}").numZonas()).isEqualTo(5);
    }

    @Test
    void unTextoQueNoEsTextoSeLeeComoNull() throws Exception {
        assertThat(leer("{\"nombre\":123,\"version\":1}").nombre()).isNull();
        assertThat(leer("{\"fechaEvento\":5,\"version\":1}").fechaEvento()).isNull();
    }

    @Test
    void puntosQueNoEsUnObjetoSeLeeComoNull() throws Exception {
        assertThat(leer("{\"puntos\":[],\"version\":1}").puntos()).isNull();
        assertThat(leer("{\"puntos\":\"x\",\"version\":1}").puntos()).isNull();
    }

    @Test
    void unValorDePuntosQueNoEsEnteroQuedaComoNullDentroDelMapa() throws Exception {
        ConfiguracionRequest r = leer("{\"puntos\":{\"BLOQUE_INTENTO_1\":\"x\",\"VIA_ZONA_1\":2.5,"
                + "\"VIA_ZONA_2\":7},\"version\":1}");
        Map<String, Integer> esperado = new HashMap<>();
        esperado.put("BLOQUE_INTENTO_1", null);
        esperado.put("VIA_ZONA_1", null);
        esperado.put("VIA_ZONA_2", 7);
        assertThat(r.puntos()).isEqualTo(esperado);
    }
}
