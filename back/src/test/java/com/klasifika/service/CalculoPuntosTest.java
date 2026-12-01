package com.klasifika.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.klasifika.dto.PuntosIntegranteDto;
import com.klasifika.dto.ResultadosParticipanteDto;
import com.klasifika.entity.Categoria;
import com.klasifika.entity.Competicion;
import com.klasifika.entity.Equipo;
import com.klasifika.entity.NivelPuntuacion;
import com.klasifika.entity.Organizacion;
import com.klasifika.entity.Participante;
import com.klasifika.entity.Prueba;
import com.klasifika.entity.Puntuacion;
import com.klasifika.entity.Resultado;
import com.klasifika.entity.TipoPrueba;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

/**
 * RF12, RF19, RF22 (servidor): los puntos se calculan desde el nivel de cada resultado, nunca se
 * guardan. Prueba pura, sin Spring ni base de datos: se montan las entidades a mano y se les pone
 * el id con reflexión (en la aplicación lo genera la base de datos).
 */
class CalculoPuntosTest {

    private static final int[] PUNTOS_BLOQUE = {10, 8, 5, 3, 1};
    private static final int[] PUNTOS_ZONA = {5, 10, 20, 30, 40};

    private long siguienteId;
    private Competicion comp;
    private Equipo equipo;
    private Participante marta;
    private Participante lucia;

    @BeforeEach
    void preparar() {
        siguienteId = 1;
        comp = new Competicion(new Organizacion("bonobo"), "San Granito", LocalDate.of(2027, 6, 19));
        equipo = new Equipo(comp, new Categoria(comp, "Mixta"), "Rocainómanas", "ROCA7K");
        marta = persona("Marta");
        lucia = persona("Lucía");
    }

    private <T> T conId(T entidad) {
        ReflectionTestUtils.setField(entidad, "id", siguienteId++);
        return entidad;
    }

    private Participante persona(String nombre) {
        return conId(new Participante(equipo, nombre, null, "hash", Instant.now()));
    }

    /** Niveles de la competición: bloques 10/8/5/3/1 y zonas 5/10/20/30/40, "Sen zona" a 0. */
    private List<Puntuacion> niveles(int intentos, int zonas) {
        List<Puntuacion> lista = new ArrayList<>();
        for (NivelPuntuacion n : NivelPuntuacion.activos(TipoPrueba.BLOQUE, intentos)) {
            lista.add(conId(new Puntuacion(comp, n, PUNTOS_BLOQUE[n.getPosicion() - 1], n.orden(intentos))));
        }
        for (NivelPuntuacion n : NivelPuntuacion.activos(TipoPrueba.VIA, zonas)) {
            lista.add(conId(new Puntuacion(comp, n, n.esSinZona() ? 0 : PUNTOS_ZONA[n.getPosicion() - 1],
                    n.orden(zonas))));
        }
        return lista;
    }

    private static Puntuacion nivel(List<Puntuacion> niveles, NivelPuntuacion n) {
        return niveles.stream().filter(p -> p.getEtiqueta().equals(n.name())).findFirst().orElseThrow();
    }

    private List<Prueba> pruebas(int bloques, int vias) {
        List<Prueba> lista = new ArrayList<>();
        for (int i = 1; i <= bloques; i++) {
            lista.add(conId(new Prueba(comp, TipoPrueba.BLOQUE, i)));
        }
        for (int i = 1; i <= vias; i++) {
            lista.add(conId(new Prueba(comp, TipoPrueba.VIA, i)));
        }
        return lista;
    }

    private static Prueba prueba(List<Prueba> pruebas, TipoPrueba tipo, int numero) {
        return pruebas.stream().filter(p -> p.getTipo() == tipo && p.getNumero() == numero)
                .findFirst().orElseThrow();
    }

    private static Resultado resultado(Participante p, Prueba prueba, Puntuacion nivel) {
        return new Resultado(p, prueba, nivel, null, Instant.now());
    }

    @Test
    void unBloqueAlPrimerIntentoYUnaViaHastaLaZona2Suman20() {
        List<Puntuacion> niveles = niveles(3, 3);
        List<Prueba> pruebas = pruebas(16, 5);
        List<Resultado> resultados = List.of(
                resultado(marta, prueba(pruebas, TipoPrueba.BLOQUE, 1), nivel(niveles, NivelPuntuacion.BLOQUE_INTENTO_1)),
                resultado(marta, prueba(pruebas, TipoPrueba.VIA, 4), nivel(niveles, NivelPuntuacion.VIA_ZONA_2)));

        ResultadosParticipanteDto dto = CalculoPuntos.calcular(niveles, pruebas, List.of(marta, lucia),
                resultados, marta.getId(), "EN_CURSO");

        PuntosIntegranteDto m = dto.integrantes().get(0);
        assertThat(m.puntosBloques()).isEqualTo(10);
        assertThat(m.puntosVias()).isEqualTo(10);
        assertThat(m.total()).isEqualTo(20);
        assertThat(dto.totalEquipo()).isEqualTo(20);
    }

    @Test
    void subtotalesYTotalesDeCadaIntegranteYDelEquipo() {
        List<Puntuacion> niveles = niveles(3, 3);
        List<Prueba> pruebas = pruebas(4, 3);
        List<Resultado> resultados = List.of(
                resultado(marta, prueba(pruebas, TipoPrueba.BLOQUE, 1), nivel(niveles, NivelPuntuacion.BLOQUE_INTENTO_2)),
                resultado(marta, prueba(pruebas, TipoPrueba.BLOQUE, 2), nivel(niveles, NivelPuntuacion.BLOQUE_INTENTO_1)),
                resultado(marta, prueba(pruebas, TipoPrueba.VIA, 1), nivel(niveles, NivelPuntuacion.VIA_ZONA_1)),
                resultado(lucia, prueba(pruebas, TipoPrueba.BLOQUE, 1), nivel(niveles, NivelPuntuacion.BLOQUE_INTENTO_3)),
                resultado(lucia, prueba(pruebas, TipoPrueba.VIA, 1), nivel(niveles, NivelPuntuacion.VIA_SIN_ZONA)),
                resultado(lucia, prueba(pruebas, TipoPrueba.VIA, 3), nivel(niveles, NivelPuntuacion.VIA_ZONA_3)));

        ResultadosParticipanteDto dto = CalculoPuntos.calcular(niveles, pruebas, List.of(marta, lucia),
                resultados, marta.getId(), "EN_CURSO");

        PuntosIntegranteDto m = dto.integrantes().get(0);
        assertThat(m.nombre()).isEqualTo("Marta");
        assertThat(m.puntosBloques()).isEqualTo(18);
        assertThat(m.puntosVias()).isEqualTo(5);
        assertThat(m.total()).isEqualTo(23);
        PuntosIntegranteDto l = dto.integrantes().get(1);
        assertThat(l.nombre()).isEqualTo("Lucía");
        assertThat(l.puntosBloques()).isEqualTo(5);
        assertThat(l.puntosVias()).isEqualTo(20);
        assertThat(l.total()).isEqualTo(25);
        assertThat(dto.totalEquipo()).isEqualTo(48);
    }

    @Test
    void senZonaVale0PeroCuentaComoResultado() {
        List<Puntuacion> niveles = niveles(3, 3);
        List<Prueba> pruebas = pruebas(2, 2);
        List<Resultado> resultados = List.of(
                resultado(lucia, prueba(pruebas, TipoPrueba.VIA, 1), nivel(niveles, NivelPuntuacion.VIA_SIN_ZONA)));

        ResultadosParticipanteDto dto = CalculoPuntos.calcular(niveles, pruebas, List.of(marta, lucia),
                resultados, lucia.getId(), "EN_CURSO");

        PuntosIntegranteDto l = dto.integrantes().get(0);
        assertThat(l.resultados()).hasSize(1);
        assertThat(l.resultados().get(0).etiqueta()).isEqualTo("VIA_SIN_ZONA");
        assertThat(l.resultados().get(0).puntos()).isZero();
        assertThat(l.puntosVias()).isZero();
        // la otra persona no tiene nada: lista vacía, no un resultado a 0
        assertThat(dto.integrantes().get(1).resultados()).isEmpty();
    }

    @Test
    void elPropioVaPrimeroYSeMarcaComoPropio() {
        List<Puntuacion> niveles = niveles(3, 3);
        List<Prueba> pruebas = pruebas(2, 1);

        ResultadosParticipanteDto dto = CalculoPuntos.calcular(niveles, pruebas, List.of(marta, lucia),
                List.of(), lucia.getId(), "EN_CURSO");

        assertThat(dto.integrantes()).extracting(PuntosIntegranteDto::nombre).containsExactly("Lucía", "Marta");
        assertThat(dto.integrantes()).extracting(PuntosIntegranteDto::propio).containsExactly(true, false);
        assertThat(dto.integrantes()).extracting(PuntosIntegranteDto::participanteId)
                .containsExactly(lucia.getId(), marta.getId());
    }

    @Test
    void sinResultadosTodoVale0() {
        List<Puntuacion> niveles = niveles(3, 3);
        List<Prueba> pruebas = pruebas(16, 5);

        ResultadosParticipanteDto dto = CalculoPuntos.calcular(niveles, pruebas, List.of(marta, lucia),
                List.of(), marta.getId(), "EN_CURSO");

        assertThat(dto.totalEquipo()).isZero();
        assertThat(dto.integrantes()).allSatisfy(i -> {
            assertThat(i.total()).isZero();
            assertThat(i.resultados()).isEmpty();
        });
        assertThat(dto.bloques()).hasSize(16);
        assertThat(dto.vias()).hasSize(5);
    }

    @Test
    void individualSinCompanero() {
        List<Puntuacion> niveles = niveles(3, 3);
        List<Prueba> pruebas = pruebas(12, 0);
        List<Resultado> resultados = List.of(
                resultado(lucia, prueba(pruebas, TipoPrueba.BLOQUE, 3), nivel(niveles, NivelPuntuacion.BLOQUE_INTENTO_1)));

        ResultadosParticipanteDto dto = CalculoPuntos.calcular(niveles, pruebas, List.of(lucia),
                resultados, lucia.getId(), "EN_CURSO");

        assertThat(dto.integrantes()).hasSize(1);
        assertThat(dto.integrantes().get(0).total()).isEqualTo(10);
        assertThat(dto.totalEquipo()).isEqualTo(10);
        assertThat(dto.vias()).isEmpty();
    }

    @Test
    void conUnNivelDeBloqueSoloHayTop() {
        List<Puntuacion> niveles = niveles(1, 1);
        List<Prueba> pruebas = pruebas(2, 1);
        List<Resultado> resultados = List.of(
                resultado(marta, prueba(pruebas, TipoPrueba.BLOQUE, 1), nivel(niveles, NivelPuntuacion.BLOQUE_INTENTO_1)),
                resultado(marta, prueba(pruebas, TipoPrueba.VIA, 1), nivel(niveles, NivelPuntuacion.VIA_ZONA_1)));

        ResultadosParticipanteDto dto = CalculoPuntos.calcular(niveles, pruebas, List.of(marta),
                resultados, marta.getId(), "EN_CURSO");

        assertThat(dto.numIntentos()).isEqualTo(1);
        // 1 nivel de bloque + 1 zona + "Sen zona"
        assertThat(dto.niveles()).hasSize(3);
        assertThat(dto.integrantes().get(0).total()).isEqualTo(15);
    }

    @Test
    void conCincoNivelesSePuntuaElQuintoIntentoYLaZona5() {
        List<Puntuacion> niveles = niveles(5, 5);
        List<Prueba> pruebas = pruebas(2, 1);
        List<Resultado> resultados = List.of(
                resultado(marta, prueba(pruebas, TipoPrueba.BLOQUE, 1), nivel(niveles, NivelPuntuacion.BLOQUE_INTENTO_5)),
                resultado(marta, prueba(pruebas, TipoPrueba.BLOQUE, 2), nivel(niveles, NivelPuntuacion.BLOQUE_INTENTO_4)),
                resultado(marta, prueba(pruebas, TipoPrueba.VIA, 1), nivel(niveles, NivelPuntuacion.VIA_ZONA_5)));

        ResultadosParticipanteDto dto = CalculoPuntos.calcular(niveles, pruebas, List.of(marta),
                resultados, marta.getId(), "EN_CURSO");

        assertThat(dto.numIntentos()).isEqualTo(5);
        // 5 intentos + 5 zonas + "Sen zona"
        assertThat(dto.niveles()).hasSize(11);
        PuntosIntegranteDto m = dto.integrantes().get(0);
        assertThat(m.puntosBloques()).isEqualTo(1 + 3);
        assertThat(m.puntosVias()).isEqualTo(40);
        assertThat(m.total()).isEqualTo(44);
    }

    @Test
    void lasPruebasYLosResultadosSalenOrdenadosPorNumero() {
        List<Puntuacion> niveles = niveles(3, 3);
        List<Prueba> pruebas = new ArrayList<>(pruebas(3, 2));
        Collections.reverse(pruebas);
        List<Resultado> resultados = List.of(
                resultado(marta, prueba(pruebas, TipoPrueba.BLOQUE, 3), nivel(niveles, NivelPuntuacion.BLOQUE_INTENTO_1)),
                resultado(marta, prueba(pruebas, TipoPrueba.BLOQUE, 1), nivel(niveles, NivelPuntuacion.BLOQUE_INTENTO_1)));

        ResultadosParticipanteDto dto = CalculoPuntos.calcular(niveles, pruebas, List.of(marta),
                resultados, marta.getId(), "EN_CURSO");

        assertThat(dto.bloques()).extracting(b -> b.numero()).containsExactly(1, 2, 3);
        assertThat(dto.vias()).extracting(v -> v.numero()).containsExactly(1, 2);
        assertThat(dto.integrantes().get(0).resultados()).extracting(r -> r.pruebaId())
                .containsExactly(prueba(pruebas, TipoPrueba.BLOQUE, 1).getId(),
                        prueba(pruebas, TipoPrueba.BLOQUE, 3).getId());
    }
}
