package com.klasifika.service;

import com.klasifika.entity.Competicion;
import com.klasifika.error.CodigoError;
import com.klasifika.error.NegocioException;
import com.klasifika.repository.CompeticionRepository;
import java.util.Optional;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

/**
 * Punto único para cargar una competición comprobando que es de la organización del usuario,
 * de modo que el 404 y el bloqueo de la configuración sean iguales en todas las operaciones.
 */
@Component
public class AccesoCompeticion {

    private final CompeticionRepository competiciones;

    public AccesoCompeticion(CompeticionRepository competiciones) {
        this.competiciones = competiciones;
    }

    /**
     * Si no existe o es de otra organización, la respuesta es la misma (404): así no se revela
     * a otra organización que ese identificador existe (RF15).
     */
    public Competicion cargarParaLeer(Long organizacionId, Long competicionId) {
        return competiciones.findByIdAndOrganizacionId(competicionId, organizacionId)
                .orElseThrow(this::noEncontrada);
    }

    /**
     * Igual que cargarParaLeer, pero con SELECT ... FOR UPDATE (bloqueo pesimista). La fila queda
     * bloqueada hasta que acabe la transacción del servicio que llama, así que dos operaciones
     * sobre la misma competición se ejecutan de una en una: si alguien pulsa "Empezar" mientras
     * otro cambia la configuración, el segundo espera, ve el estado nuevo y se rechaza (RF34).
     * Tiene que llamarse dentro de una transacción (@Transactional del servicio).
     */
    public Competicion cargarParaModificar(Long organizacionId, Long competicionId) {
        return competiciones.findParaModificar(competicionId, organizacionId)
                .orElseThrow(this::noEncontrada);
    }

    /** La configuración solo se puede cambiar en BORRADOR e INSCRIPCION_ABIERTA (RF34). */
    public void comprobarEditable(Competicion competicion) {
        if (!competicion.getEstado().configuracionEditable()) {
            throw new NegocioException(HttpStatus.CONFLICT, CodigoError.CONFIGURACION_BLOQUEADA);
        }
    }

    /**
     * SELECT ... FOR UPDATE de la competición sin filtrar por organización: lo usan las
     * operaciones que no parten de un usuario organizador (entrada con código, sesión de
     * participante). Devuelve Optional porque el código de error lo decide quien llama.
     */
    public Optional<Competicion> bloquear(Long competicionId) {
        return competiciones.findParaModificarPorId(competicionId);
    }

    /** Los equipos solo se gestionan en INSCRIPCION_ABIERTA y EN_CURSO (RF6). */
    public void comprobarInscripcion(Competicion competicion) {
        if (!competicion.getEstado().inscripcionAbierta()) {
            throw new NegocioException(HttpStatus.CONFLICT, CodigoError.INSCRIPCION_CERRADA);
        }
    }

    private NegocioException noEncontrada() {
        return new NegocioException(HttpStatus.NOT_FOUND, CodigoError.COMPETICION_NO_ENCONTRADA);
    }
}
