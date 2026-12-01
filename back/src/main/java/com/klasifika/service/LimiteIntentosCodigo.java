package com.klasifika.service;

import com.klasifika.error.CodigoError;
import com.klasifika.error.NegocioException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

/**
 * Límite de códigos fallidos por origen (RF39, D9). Ventana fija: el primer fallo abre una
 * ventana; si dentro de ella se llega al máximo, el origen queda bloqueado desde ese fallo.
 * Todo en memoria (una sola instancia del back): si se reinicia, los contadores se pierden.
 * Los códigos válidos no pasan por aquí: solo se llama a registrarFallo con un código no válido.
 */
@Component
public class LimiteIntentosCodigo {

    private static final int LIMPIEZA_A_PARTIR_DE = 5_000;

    /** Estado de un origen: cuándo abrió la ventana, cuántos fallos y, si lo hay, hasta cuándo está bloqueado. */
    record Registro(Instant inicioVentana, int fallos, Instant bloqueadoHasta) {
    }

    private final ConcurrentHashMap<String, Registro> registros = new ConcurrentHashMap<>();
    private final Clock reloj;
    private final int maxFallos;
    private final Duration ventana;
    private final Duration bloqueo;

    @Autowired
    public LimiteIntentosCodigo(Clock reloj,
                                @Value("${klasifika.intentos-codigo.max-fallos}") int maxFallos,
                                @Value("${klasifika.intentos-codigo.ventana}") Duration ventana,
                                @Value("${klasifika.intentos-codigo.bloqueo}") Duration bloqueo) {
        this.reloj = reloj;
        this.maxFallos = maxFallos;
        this.ventana = ventana;
        this.bloqueo = bloqueo;
    }

    /**
     * Se llama antes de mirar el código. Si el origen está bloqueado, 429 con la hora de
     * reintento (sin contar nada: el bloqueo no se alarga). Si el bloqueo ya venció, se borra el
     * registro y el origen empieza de cero.
     */
    public void comprobar(String origen) {
        Registro r = registros.get(origen);
        if (r == null || r.bloqueadoHasta() == null) {
            return;
        }
        if (reloj.instant().isBefore(r.bloqueadoHasta())) {
            throw new NegocioException(HttpStatus.TOO_MANY_REQUESTS,
                    CodigoError.DEMASIADOS_INTENTOS_CODIGO, r.bloqueadoHasta());
        }
        registros.remove(origen, r);
    }

    /** Suma un código no válido. compute() hace la actualización atómica aunque lleguen varias a la vez. */
    public void registrarFallo(String origen) {
        Instant ahora = reloj.instant();
        registros.compute(origen, (clave, r) -> {
            if (r != null && r.bloqueadoHasta() != null && ahora.isBefore(r.bloqueadoHasta())) {
                return r;   // ya bloqueado: no se cuenta ni se alarga
            }
            boolean ventanaVencida = r == null || r.bloqueadoHasta() != null
                    || !ahora.isBefore(r.inicioVentana().plus(ventana));
            Registro nuevo = ventanaVencida
                    ? new Registro(ahora, 1, null)
                    : new Registro(r.inicioVentana(), r.fallos() + 1, null);
            return nuevo.fallos() >= maxFallos
                    ? new Registro(nuevo.inicioVentana(), nuevo.fallos(), ahora.plus(bloqueo))
                    : nuevo;
        });
        if (registros.size() > LIMPIEZA_A_PARTIR_DE) {
            limpiarCaducados(ahora);
        }
    }

    /** Evita que el mapa crezca sin límite: se borran los registros cuya ventana o bloqueo ya pasó. */
    private void limpiarCaducados(Instant ahora) {
        registros.entrySet().removeIf(e -> {
            Registro r = e.getValue();
            Instant caduca = r.bloqueadoHasta() != null ? r.bloqueadoHasta()
                    : r.inicioVentana().plus(ventana);
            return !ahora.isBefore(caduca);
        });
    }
}
