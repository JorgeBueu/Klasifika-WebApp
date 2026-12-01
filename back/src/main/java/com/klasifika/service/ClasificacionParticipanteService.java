package com.klasifika.service;

import com.klasifika.config.ParticipanteSesion;
import com.klasifika.directo.CanalParticipante;
import com.klasifika.dto.ClasificacionParticipanteDto;
import com.klasifika.entity.Competicion;
import com.klasifika.entity.EstadoCompeticion;
import com.klasifika.entity.Participante;
import com.klasifika.error.CodigoError;
import com.klasifika.error.NegocioException;
import com.klasifika.repository.ParticipanteRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * Clasificación de la competición vista por un participante (spec 010, RF4, RF5). Orden de errores:
 * SESION_NO_VALIDA (la comprueba el filtro y, otra vez, aquí) -> SESION_FINALIZADA (pasado el plazo
 * de solo lectura) -> RESULTADOS_CERRADOS (BORRADOR e INSCRIPCION_ABIERTA). Con la clasificación
 * oculta no se calcula nada: solo se devuelve el estado y que está oculta (D21).
 */
@Service
public class ClasificacionParticipanteService {

    private final ParticipanteRepository participantes;
    private final CalculoClasificacion calculo;
    private final Clock reloj;
    private final AccesoCompeticion acceso;
    private final CanalParticipante canal;

    public ClasificacionParticipanteService(ParticipanteRepository participantes, CalculoClasificacion calculo,
                                            Clock reloj, AccesoCompeticion acceso, CanalParticipante canal) {
        this.participantes = participantes;
        this.calculo = calculo;
        this.reloj = reloj;
        this.acceso = acceso;
        this.canal = canal;
    }

    /**
     * REPEATABLE_READ como la clasificación del organizador (009): las cuatro consultas ven la base
     * de datos del mismo instante, así que un registro simultáneo se ve entero o no se ve.
     */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public ClasificacionParticipanteDto leer(ParticipanteSesion sesion) {
        Participante p = participantes.findById(sesion.participanteId())
                .orElseThrow(() -> new NegocioException(HttpStatus.UNAUTHORIZED, CodigoError.SESION_NO_VALIDA));
        Competicion c = p.getEquipo().getCompeticion();
        PlazoLectura.comprobarSesion(c, reloj);
        if (c.getEstado() != EstadoCompeticion.EN_CURSO && c.getEstado() != EstadoCompeticion.FINALIZADA) {
            throw new NegocioException(HttpStatus.CONFLICT, CodigoError.RESULTADOS_CERRADOS);
        }
        String estado = c.getEstado().name();
        if (c.isClasificacionOculta()) {
            return new ClasificacionParticipanteDto(estado, true, null, null, List.of());
        }
        return new ClasificacionParticipanteDto(estado, false, p.getEquipo().getId(),
                p.getEquipo().getCategoria().getId(), calculo.calcularParaParticipante(c));
    }

    /**
     * Abre el canal en directo del participante (RF13, RF23, D66). Orden de errores: SESION_NO_VALIDA
     * -> SESION_FINALIZADA -> RESULTADOS_CERRADOS (BORRADOR, INSCRIPCION_ABIERTA o FINALIZADA ya
     * publicada). Toma el bloqueo de la fila de la competición (FOR UPDATE), el mismo que "Finalizar"
     * y "Publicar clasificación": o la suscripción entra antes y recibe el aviso y el cierre, o llega
     * después y recibe RESULTADOS_CERRADOS. Por eso la sesión se vuelve a comprobar aquí, con el
     * bloqueo tomado: el filtro de seguridad la comprobó fuera de esta transacción.
     */
    @Transactional
    public SseEmitter abrirDirecto(ParticipanteSesion sesion) {
        Competicion c = acceso.bloquear(sesion.competicionId())
                .orElseThrow(ClasificacionParticipanteService::sesionNoValida);
        Participante p = participantes.findById(sesion.participanteId())
                .filter(x -> sesion.resumenSesion().equals(x.getHashTokenSesion()))
                .orElseThrow(ClasificacionParticipanteService::sesionNoValida);
        PlazoLectura.comprobarSesion(c, reloj);
        // EN_CURSO siempre; FINALIZADA solo mientras siga oculta (el canal espera la publicación)
        boolean abierto = c.getEstado() == EstadoCompeticion.EN_CURSO
                || (c.getEstado() == EstadoCompeticion.FINALIZADA && c.isClasificacionOculta());
        if (!abierto) {
            throw new NegocioException(HttpStatus.CONFLICT, CodigoError.RESULTADOS_CERRADOS);
        }
        // en el periodo de solo lectura el canal se cierra solo cuando acaba el plazo (RF14)
        Instant fin = c.getEstado() == EstadoCompeticion.FINALIZADA ? PlazoLectura.cierre(c.getFechaFin()) : null;
        return canal.abrir(c.getId(), p.getId(), p.getEquipo().getId(), sesion.resumenSesion(), fin);
    }

    private static NegocioException sesionNoValida() {
        return new NegocioException(HttpStatus.UNAUTHORIZED, CodigoError.SESION_NO_VALIDA);
    }
}
