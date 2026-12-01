package com.klasifika.service;

import com.klasifika.entity.EstadoCompeticion;
import com.klasifika.repository.CandidataBorrado;
import com.klasifika.repository.CompeticionRepository;
import java.time.Clock;
import java.sql.SQLException;
import java.time.Instant;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * Spec 012, B5: recorre las competiciones pendientes de borrado. NO es transaccional: cada
 * competición se trata en su propia transacción ({@link BorradoCompeticion#borrar}), así una que
 * falle no deshace las demás (D11). El registro nunca lleva datos personales (D13, D26): solo el id
 * de la competición, las cifras y, si falla, el tipo de error (clase y SQLState), nunca su mensaje.
 */
@Service
public class BorradoDatosService {

    private static final Logger log = LoggerFactory.getLogger(BorradoDatosService.class);

    private final CompeticionRepository competiciones;
    private final BorradoCompeticion borradoCompeticion;
    private final Clock reloj;

    public BorradoDatosService(CompeticionRepository competiciones, BorradoCompeticion borradoCompeticion,
                               Clock reloj) {
        this.competiciones = competiciones;
        this.borradoCompeticion = borradoCompeticion;
        this.reloj = reloj;
    }

    /** RF6: trata todas las pendientes a las que ya les toca. Devuelve cuántas borró. */
    public int ejecutarPendientes() {
        Instant ahora = reloj.instant();
        int borradas = 0;
        for (CandidataBorrado candidata : competiciones.candidatasBorrado()) {
            if (!PlazoBorrado.toca(EstadoCompeticion.FINALIZADA, candidata.fechaFin(),
                    null, ahora)) {
                continue;
            }
            try {
                Optional<BorradoCompeticion.ResumenBorrado> resumen = borradoCompeticion.borrar(candidata.id());
                if (resumen.isPresent()) {
                    borradas++;
                    log.info("Borrado de datos persoais: competición {}, {} participantes, {} inscricións",
                            resumen.get().competicionId(), resumen.get().participantes(),
                            resumen.get().inscripciones());
                }
            } catch (RuntimeException e) {
                // RF6, RF8, D27: una que falle no corta el recorrido; la de las siguientes horas lo reintenta.
                // Sin getMessage() ni la excepción como argumento del logger: el mensaje de PostgreSQL
                // puede llevar valores de la fila, es decir, nombres (D26).
                log.error("Fallou o borrado de datos persoais da competición {}: {}", candidata.id(),
                        tipoError(e));
            }
        }
        return borradas;
    }

    /** Clase de la excepción más interna y, si la cadena de causas tiene una SQLException, su SQLState. */
    private static String tipoError(Throwable error) {
        Throwable interna = error;
        String sqlState = null;
        for (Throwable t = error; t != null; t = t.getCause()) {
            interna = t;
            if (sqlState == null && t instanceof SQLException sql) {
                sqlState = sql.getSQLState();
            }
            if (t.getCause() == t) {
                break;
            }
        }
        return interna.getClass().getSimpleName() + (sqlState == null ? "" : " SQLState=" + sqlState);
    }
}
