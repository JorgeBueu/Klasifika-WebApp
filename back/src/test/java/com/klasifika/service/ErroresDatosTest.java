package com.klasifika.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

import com.klasifika.error.CodigoError;
import com.klasifika.error.NegocioException;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

/** RF11: un código por dato, en orden fijo, sin repetir, y el estado HTTP según el tipo de código. */
class ErroresDatosTest {

    private static NegocioException lanzada(ErroresDatos e) {
        try {
            e.lanzarSiHay();
        } catch (NegocioException ex) {
            return ex;
        }
        throw new AssertionError("Debería haber lanzado NegocioException");
    }

    @Test
    void sinErroresNoLanzaNada() {
        assertThatCode(() -> new ErroresDatos().lanzarSiHay()).doesNotThrowAnyException();
    }

    @Test
    void soloSeGuardaElPrimerCodigoDeCadaCampo() {
        ErroresDatos e = new ErroresDatos();
        e.anadir(ErroresDatos.FECHA, CodigoError.FECHA_EVENTO_INVALIDA);
        e.anadir(ErroresDatos.FECHA, CodigoError.FECHA_EVENTO_PASADA);

        NegocioException ex = lanzada(e);
        assertThat(ex.getCodigos()).containsExactly("FECHA_EVENTO_INVALIDA");
        assertThat(ex.getCampos()).containsExactly(Map.entry("fechaEvento", "FECHA_EVENTO_INVALIDA"));
        assertThat(e.tiene(ErroresDatos.FECHA)).isTrue();
        assertThat(e.tiene(ErroresDatos.NOMBRE)).isFalse();
    }

    @Test
    void losCamposSalenEnOrdenFijoAunqueSeAnadanDesordenados() {
        ErroresDatos e = new ErroresDatos();
        e.anadir(ErroresDatos.PUNTOS, CodigoError.PUNTOS_INVALIDOS);
        e.anadir(ErroresDatos.ZONAS, CodigoError.NUMERO_NIVELES_INVALIDO);
        e.anadir(ErroresDatos.INTENTOS, CodigoError.NUMERO_NIVELES_INVALIDO);
        e.anadir(ErroresDatos.VIAS, CodigoError.NUMERO_PRUEBAS_EXCEDE_MAXIMO);
        e.anadir(ErroresDatos.FECHA, CodigoError.FECHA_EVENTO_PASADA);
        e.anadir(ErroresDatos.NOMBRE, CodigoError.NOMBRE_COMPETICION_VACIO);
        e.anadir(ErroresDatos.BLOQUES, CodigoError.NUMERO_PRUEBAS_INVALIDO);
        e.anadir(ErroresDatos.MODALIDAD, CodigoError.MODALIDAD_INVALIDA);

        NegocioException ex = lanzada(e);
        assertThat(ex.getCampos().keySet()).containsExactly(
                "nombre", "fechaEvento", "personasPorEquipo", "numBloques", "numVias", "numIntentos",
                "numZonas", "puntos");
        // NUMERO_NIVELES_INVALIDO sale una sola vez aunque fallen los dos campos
        assertThat(ex.getCodigos()).containsExactly("NOMBRE_COMPETICION_VACIO", "FECHA_EVENTO_PASADA",
                "MODALIDAD_INVALIDA", "NUMERO_PRUEBAS_INVALIDO", "NUMERO_PRUEBAS_EXCEDE_MAXIMO",
                "NUMERO_NIVELES_INVALIDO", "PUNTOS_INVALIDOS");
    }

    @Test
    void laListaDeCodigosNoRepiteElMismoCodigoDeDosCampos() {
        ErroresDatos e = new ErroresDatos();
        e.anadir(ErroresDatos.BLOQUES, CodigoError.NUMERO_PRUEBAS_INVALIDO);
        e.anadir(ErroresDatos.VIAS, CodigoError.NUMERO_PRUEBAS_INVALIDO);

        NegocioException ex = lanzada(e);
        assertThat(ex.getCodigos()).containsExactly("NUMERO_PRUEBAS_INVALIDO");
        // en cambio "campos" sí dice los dos datos
        assertThat(ex.getCampos()).containsOnlyKeys("numBloques", "numVias");
    }

    @Test
    void numeroDeNivelesInvalidoEnLosDosCamposSaleUnaVezEnCodigosYDosEnCampos() {
        ErroresDatos e = new ErroresDatos();
        e.anadir(ErroresDatos.INTENTOS, CodigoError.NUMERO_NIVELES_INVALIDO);
        e.anadir(ErroresDatos.ZONAS, CodigoError.NUMERO_NIVELES_INVALIDO);

        NegocioException ex = lanzada(e);
        assertThat(ex.getCodigos()).containsExactly("NUMERO_NIVELES_INVALIDO");
        assertThat(ex.getCampos()).containsOnlyKeys("numIntentos", "numZonas");
        assertThat(ex.getEstado()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void esConflictoSoloSiTodosLosCodigosSonDuplicadaOModalidadConEquipos() {
        ErroresDatos solo = new ErroresDatos();
        solo.anadir(ErroresDatos.NOMBRE, CodigoError.COMPETICION_DUPLICADA);
        assertThat(lanzada(solo).getEstado()).isEqualTo(HttpStatus.CONFLICT);

        ErroresDatos ambos = new ErroresDatos();
        ambos.anadir(ErroresDatos.NOMBRE, CodigoError.COMPETICION_DUPLICADA);
        ambos.anadir(ErroresDatos.MODALIDAD, CodigoError.MODALIDAD_CON_EQUIPOS);
        assertThat(lanzada(ambos).getEstado()).isEqualTo(HttpStatus.CONFLICT);

        ErroresDatos modalidad = new ErroresDatos();
        modalidad.anadir(ErroresDatos.MODALIDAD, CodigoError.MODALIDAD_CON_EQUIPOS);
        assertThat(lanzada(modalidad).getEstado()).isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    void cualquierOtroCodigoLoConvierteEn400() {
        ErroresDatos mezcla = new ErroresDatos();
        mezcla.anadir(ErroresDatos.NOMBRE, CodigoError.COMPETICION_DUPLICADA);
        mezcla.anadir(ErroresDatos.VIAS, CodigoError.NUMERO_PRUEBAS_EXCEDE_MAXIMO);
        assertThat(lanzada(mezcla).getEstado()).isEqualTo(HttpStatus.BAD_REQUEST);

        // FECHA_EVENTO_PASADA sola tampoco es un conflicto
        ErroresDatos fecha = new ErroresDatos();
        fecha.anadir(ErroresDatos.FECHA, CodigoError.FECHA_EVENTO_PASADA);
        assertThat(lanzada(fecha).getEstado()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void unErrorGeneralSaleEnCodigosDespuesDeLosDeCampoYNoEnCampos() {
        ErroresDatos e = new ErroresDatos();
        e.anadirGeneral(CodigoError.SIN_CATEGORIAS);
        e.anadir(ErroresDatos.VIAS, CodigoError.NUMERO_PRUEBAS_EXCEDE_MAXIMO);
        e.anadir(ErroresDatos.NOMBRE, CodigoError.NOMBRE_COMPETICION_VACIO);

        NegocioException ex = lanzada(e);
        assertThat(ex.getCodigos()).containsExactly("NOMBRE_COMPETICION_VACIO",
                "NUMERO_PRUEBAS_EXCEDE_MAXIMO", "SIN_CATEGORIAS");
        assertThat(ex.getCampos()).containsOnlyKeys("nombre", "numVias");
    }

    @Test
    void soloSinCategoriasEsUnConflicto409YConUnErrorDeDatosEs400() {
        ErroresDatos solo = new ErroresDatos();
        solo.anadirGeneral(CodigoError.SIN_CATEGORIAS);
        NegocioException ex = lanzada(solo);
        assertThat(ex.getEstado()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(ex.getCodigos()).containsExactly("SIN_CATEGORIAS");
        assertThat(ex.getCampos()).isNull();

        ErroresDatos mezcla = new ErroresDatos();
        mezcla.anadirGeneral(CodigoError.SIN_CATEGORIAS);
        mezcla.anadir(ErroresDatos.VIAS, CodigoError.NUMERO_PRUEBAS_EXCEDE_MAXIMO);
        assertThat(lanzada(mezcla).getEstado()).isEqualTo(HttpStatus.BAD_REQUEST);
    }
}
