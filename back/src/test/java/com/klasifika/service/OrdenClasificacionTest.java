package com.klasifika.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.klasifika.service.OrdenClasificacion.Entrada;
import com.klasifika.service.OrdenClasificacion.Puesto;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** RF2, D21, D32: orden, posiciones compartidas y empates de la clasificación, sin base de datos. */
class OrdenClasificacionTest {

    private static Entrada e(long id, String nombre, int puntos) {
        return new Entrada(id, nombre, puntos);
    }

    private static List<Integer> posiciones(List<Puesto> puestos) {
        return puestos.stream().map(Puesto::posicion).toList();
    }

    private static List<Boolean> empates(List<Puesto> puestos) {
        return puestos.stream().map(Puesto::empate).toList();
    }

    private static List<String> nombres(List<Puesto> puestos) {
        return puestos.stream().map(p -> p.entrada().nombre()).toList();
    }

    @Test
    void conPuntosIgualesComparteLaPosicionYElSiguienteSaltaComoEnElEjemploDeLaSpec() {
        List<Puesto> r = OrdenClasificacion.ordenar(List.of(
                e(1, "Rocainómanas", 61), e(2, "As Xabarinas da Rocha", 48),
                e(3, "Gatas do Granito", 48), e(4, "Croquis", 36)));

        assertThat(nombres(r)).containsExactly("Rocainómanas", "As Xabarinas da Rocha", "Gatas do Granito",
                "Croquis");
        assertThat(posiciones(r)).containsExactly(1, 2, 2, 4);
        assertThat(empates(r)).containsExactly(false, true, true, false);
    }

    @Test
    void ordenaPorPuntosDeMayorAMenorAunqueLleguenDesordenados() {
        List<Puesto> r = OrdenClasificacion.ordenar(List.of(
                e(1, "Croquis", 36), e(2, "Rocainómanas", 61), e(3, "Gatas do Granito", 48)));

        assertThat(nombres(r)).containsExactly("Rocainómanas", "Gatas do Granito", "Croquis");
        assertThat(posiciones(r)).containsExactly(1, 2, 3);
    }

    @Test
    void losEquiposACeroVanDetrasConPosicionConsecutivaYSinEmpate() {
        List<Puesto> r = OrdenClasificacion.ordenar(List.of(
                e(1, "Rocainómanas", 20), e(2, "As Xabarinas da Rocha", 0), e(3, "Desplome", 0),
                e(4, "Gatas do Granito", 0)));

        assertThat(nombres(r)).containsExactly("Rocainómanas", "As Xabarinas da Rocha", "Desplome",
                "Gatas do Granito");
        assertThat(posiciones(r)).containsExactly(1, 2, 3, 4);
        assertThat(empates(r)).containsOnly(false);
    }

    @Test
    void todosACeroSonLaListaAlfabeticaConPosicionesConsecutivas() {
        List<Puesto> r = OrdenClasificacion.ordenar(List.of(
                e(1, "Gatas do Granito", 0), e(2, "Desplome", 0), e(3, "As Xabarinas da Rocha", 0)));

        assertThat(nombres(r)).containsExactly("As Xabarinas da Rocha", "Desplome", "Gatas do Granito");
        assertThat(posiciones(r)).containsExactly(1, 2, 3);
        assertThat(empates(r)).containsOnly(false);
    }

    @Test
    void elEmpateConPuntosYLosEquiposACeroConviven() {
        List<Puesto> r = OrdenClasificacion.ordenar(List.of(
                e(1, "Rocainómanas", 30), e(2, "Croquis", 30), e(3, "Desplome", 0), e(4, "Os do Morrazo", 0)));

        assertThat(nombres(r)).containsExactly("Croquis", "Rocainómanas", "Desplome", "Os do Morrazo");
        assertThat(posiciones(r)).containsExactly(1, 1, 3, 4);
        assertThat(empates(r)).containsExactly(true, true, false, false);
    }

    @Test
    void unEquipoSoloConPuntosNoEstaEmpatado() {
        List<Puesto> r = OrdenClasificacion.ordenar(List.of(e(1, "Rocainómanas", 10)));

        assertThat(posiciones(r)).containsExactly(1);
        assertThat(empates(r)).containsExactly(false);
    }

    @Test
    void laListaVaciaDaUnaListaVacia() {
        assertThat(OrdenClasificacion.ordenar(List.of())).isEmpty();
    }

    @Test
    void elOrdenAlfabeticoIgnoraMayusculasYTildesYPoneLaEnheDetrasDeLaEne() {
        List<Puesto> r = OrdenClasificacion.ordenar(List.of(
                e(1, "Ñandú", 0), e(2, "Oso", 0), e(3, "Nube", 0), e(4, "ánima", 0)));

        assertThat(nombres(r)).containsExactly("ánima", "Nube", "Ñandú", "Oso");
    }

    @Test
    void laEnheVaDetrasDeTodasLasPalabrasQueEmpiezanPorNEnLaMismaPosicion() {
        // "nz" < "ñ": la ñ no se mezcla con la n (D32)
        List<Puesto> r = OrdenClasificacion.ordenar(List.of(e(1, "Ñu", 0), e(2, "Nzo", 0), e(3, "Na", 0)));

        assertThat(nombres(r)).containsExactly("Na", "Nzo", "Ñu");
    }

    @Test
    void elArticuloCuentaYLasMayusculasNo() {
        List<Puesto> r = OrdenClasificacion.ordenar(List.of(
                e(1, "gatas do Granito", 0), e(2, "As Xabarinas da Rocha", 0)));

        assertThat(nombres(r)).containsExactly("As Xabarinas da Rocha", "gatas do Granito");
    }

    @Test
    void conNombresIgualesDecideElIdMasAntiguoYLosEspaciosDeLosExtremosNoCuentan() {
        List<Puesto> r = OrdenClasificacion.ordenar(List.of(e(9, "croquis ", 5), e(3, "Croquis", 5)));

        assertThat(r.stream().map(p -> p.entrada().equipoId()).toList()).containsExactly(3L, 9L);
        assertThat(posiciones(r)).containsExactly(1, 1);
        assertThat(empates(r)).containsExactly(true, true);
    }

    @Test
    void noModificaLaListaRecibida() {
        List<Entrada> entrada = new ArrayList<>(List.of(e(1, "Croquis", 1), e(2, "Rocainómanas", 9)));
        List<Entrada> copia = List.copyOf(entrada);

        OrdenClasificacion.ordenar(entrada);

        assertThat(entrada).isEqualTo(copia);
    }

    @Test
    void laClaveQuitaTildesDieresisYMayusculasYConservaLaEnhe() {
        assertThat(OrdenClasificacion.claveOrden("  Ánima ")).isEqualTo(OrdenClasificacion.claveOrden("anima"));
        assertThat(OrdenClasificacion.claveOrden("Pingüino")).isEqualTo(OrdenClasificacion.claveOrden("pinguino"));
        assertThat(OrdenClasificacion.claveOrden("Ñandú")).isNotEqualTo(OrdenClasificacion.claveOrden("Nandu"));
    }
}
