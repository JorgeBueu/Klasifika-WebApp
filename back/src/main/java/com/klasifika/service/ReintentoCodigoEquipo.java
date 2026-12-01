package com.klasifika.service;

import com.klasifika.error.Restricciones;
import java.util.function.Supplier;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;

/**
 * Repite una operación que crea un código de equipo si dos altas simultáneas generan el mismo
 * código y la segunda choca con el índice único (D2). Es deliberadamente NO transaccional: tras un
 * error de PostgreSQL la transacción queda inservible, así que hay que repetirla entera, y eso
 * solo se puede hacer desde fuera de ella.
 */
@Component
public class ReintentoCodigoEquipo {

    static final int MAX_INTENTOS = 3;
    private static final String INDICE_CODIGO = "uk_equipo_codigo";

    public <T> T ejecutar(Supplier<T> operacion) {
        for (int intento = 1; ; intento++) {
            try {
                return operacion.get();
            } catch (DataIntegrityViolationException e) {
                boolean choqueDeCodigo = INDICE_CODIGO.equalsIgnoreCase(Restricciones.nombre(e));
                if (!choqueDeCodigo || intento >= MAX_INTENTOS) {
                    throw e;
                }
            }
        }
    }
}
