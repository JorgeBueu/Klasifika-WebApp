package com.klasifika.service;

import com.klasifika.dto.VisibilidadDto;
import com.klasifika.entity.Competicion;
import com.klasifika.entity.EstadoCompeticion;
import com.klasifika.error.CodigoError;
import com.klasifika.error.NegocioException;
import com.klasifika.repository.CompeticionRepository;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Spec 010, D41: las dos operaciones sobre {@code clasificacion_oculta}, el interruptor y "Publicar
 * clasificación". Las dos cargan la competición con el mismo SELECT ... FOR UPDATE que "Finalizar" y
 * que los registros (RF22), así no se mezclan entre ellas ni con un cambio de estado. Ninguna sube
 * la versión (D43) ni comprueba que la configuración sea editable (D11): ocultar no es configuración.
 * Pedir el valor que ya tiene no escribe nada ni avisa (D58). Si cambia, publica el evento que los
 * canales en directo escuchan después del commit: VISIBILIDAD (solo en EN_CURSO, que es cuando hay
 * canal abierto) o PUBLICADA.
 */
@Service
public class VisibilidadClasificacionService {

    private final AccesoCompeticion acceso;
    private final CompeticionRepository competiciones;
    private final ApplicationEventPublisher eventos;

    public VisibilidadClasificacionService(AccesoCompeticion acceso, CompeticionRepository competiciones,
                                           ApplicationEventPublisher eventos) {
        this.acceso = acceso;
        this.competiciones = competiciones;
        this.eventos = eventos;
    }

    /** Interruptor: vale en BORRADOR, INSCRIPCION_ABIERTA y EN_CURSO; en FINALIZADA se rechaza siempre (D62). */
    @Transactional
    public VisibilidadDto cambiar(Long organizacionId, Long competicionId, boolean oculta) {
        Competicion c = acceso.cargarParaModificar(organizacionId, competicionId);   // 404
        if (c.getEstado() == EstadoCompeticion.FINALIZADA) {
            throw new NegocioException(HttpStatus.CONFLICT, CodigoError.COMPETICION_FINALIZADA);
        }
        if (c.isClasificacionOculta() != oculta) {
            c.setClasificacionOculta(oculta);
            competiciones.saveAndFlush(c);   // sin incrementarVersion (D43)
            if (c.getEstado() == EstadoCompeticion.EN_CURSO) {
                eventos.publishEvent(CambioCompeticion.visibilidad(c));
            }
        }
        return new VisibilidadDto(c.getEstado().name(), c.isClasificacionOculta());
    }

    /** "Publicar clasificación": solo en FINALIZADA (D63), también pasado el periodo de solo lectura (D59). */
    @Transactional
    public VisibilidadDto publicar(Long organizacionId, Long competicionId) {
        Competicion c = acceso.cargarParaModificar(organizacionId, competicionId);   // 404
        if (c.getEstado() != EstadoCompeticion.FINALIZADA) {
            throw new NegocioException(HttpStatus.CONFLICT, CodigoError.TRANSICION_NO_PERMITIDA);
        }
        if (c.isClasificacionOculta()) {   // ya publicada: sin cambios (D35, D58)
            c.setClasificacionOculta(false);
            competiciones.saveAndFlush(c);
            eventos.publishEvent(CambioCompeticion.publicada(c));
        }
        return new VisibilidadDto(c.getEstado().name(), c.isClasificacionOculta());
    }
}
