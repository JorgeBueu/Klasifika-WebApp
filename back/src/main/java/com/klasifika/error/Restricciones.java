package com.klasifika.error;

import org.hibernate.exception.ConstraintViolationException;

/** Ayuda para saber qué índice o restricción de la base de datos ha saltado. */
public final class Restricciones {

    private Restricciones() {
    }

    /** Nombre de la restricción violada (recorriendo las causas), o null si no hay ninguna. */
    public static String nombre(Throwable error) {
        for (Throwable t = error; t != null; t = t.getCause()) {
            if (t instanceof ConstraintViolationException cve) {
                return cve.getConstraintName();
            }
        }
        return null;
    }
}
