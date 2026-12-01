package com.klasifika.service;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Orden y posiciones de una categoría de la clasificación (spec 009, RF2, D21, D32). Es una clase
 * pura, sin Spring ni base de datos, para probarla a mano como {@link CalculoPuntos#calcular}.
 */
public final class OrdenClasificacion {

    /** Lo que hace falta de un equipo para ordenarlo: su id, su nombre y sus puntos. */
    public record Entrada(Long equipoId, String nombre, int puntos) { }

    /** Un equipo ya colocado: su posición y si comparte puntos (solo con más de 0) con otro. */
    public record Puesto(Entrada entrada, int posicion, boolean empate) { }

    /** El carácter más alto posible: "n" + este va detrás de "nz", "nzzz"... y delante de la "o". */
    private static final char DESPUES_DE_LA_N = Character.MAX_VALUE;

    private OrdenClasificacion() { }

    /**
     * Ordena por puntos (de mayor a menor), después por el nombre con la clave de D32 y por último
     * por el id (el más antiguo primero). Los equipos con más de 0 puntos e iguales comparten
     * posición y quedan marcados como empate; los de 0 puntos tienen posición consecutiva y nunca
     * empate. No modifica la lista recibida.
     */
    public static List<Puesto> ordenar(List<Entrada> entradas) {
        List<Entrada> ordenadas = new ArrayList<>(entradas);
        ordenadas.sort(Comparator.comparingInt(Entrada::puntos).reversed()
                .thenComparing(e -> claveOrden(e.nombre()))
                .thenComparing(Entrada::equipoId));

        List<Puesto> puestos = new ArrayList<>(ordenadas.size());
        int posicion = 0;
        for (int i = 0; i < ordenadas.size(); i++) {
            Entrada actual = ordenadas.get(i);
            boolean igualAlAnterior = i > 0 && actual.puntos() > 0
                    && actual.puntos() == ordenadas.get(i - 1).puntos();
            if (!igualAlAnterior) {
                posicion = i + 1;
            }
            boolean igualAlSiguiente = i + 1 < ordenadas.size() && actual.puntos() > 0
                    && actual.puntos() == ordenadas.get(i + 1).puntos();
            puestos.add(new Puesto(actual, posicion, igualAlAnterior || igualAlSiguiente));
        }
        return puestos;
    }

    /**
     * Clave de comparación alfabética (D32): sin espacios en los extremos, en minúsculas y sin
     * tildes ni diéresis ("á" = "a", "ü" = "u"). La "ñ" se conserva como letra propia detrás de
     * toda la "n": se sustituye por una "n" seguida de un carácter mayor que cualquier otro.
     * No usa Collator para que el orden no dependa de los datos de idioma del JDK instalado.
     */
    static String claveOrden(String nombre) {
        String minusculas = Normalizer.normalize(nombre.strip(), Normalizer.Form.NFC).toLowerCase(Locale.ROOT);
        String conEnhe = minusculas.replace("ñ", "n" + DESPUES_DE_LA_N);
        return Normalizer.normalize(conEnhe, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
    }
}
