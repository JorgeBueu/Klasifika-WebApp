package com.klasifika.service;

import com.klasifika.config.ParticipanteSesion;
import com.klasifika.dto.NivelRequest;
import com.klasifika.dto.ResultadosParticipanteDto;
import com.klasifika.entity.Competicion;
import com.klasifika.entity.EstadoCompeticion;
import com.klasifika.entity.Participante;
import com.klasifika.entity.Prueba;
import com.klasifika.entity.Puntuacion;
import com.klasifika.entity.TipoPrueba;
import com.klasifika.error.CodigoError;
import com.klasifika.error.NegocioException;
import com.klasifika.repository.ParticipanteRepository;
import com.klasifika.repository.PruebaRepository;
import java.time.Clock;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Bloques, vías y puntos del participante (RF16 a RF18, RF21, RF22). Ninguna operación recibe un
 * id de participante: actúan siempre sobre el de la sesión (RF16). Orden de errores (RF33):
 * SESION_NO_VALIDA -> SESION_FINALIZADA -> RESULTADOS_CERRADOS -> PRUEBA_NO_ENCONTRADA ->
 * NO_AUTORIZADO (la prueba es una vía) -> NIVEL_NO_VALIDO (registro) o RESULTADO_NO_ENCONTRADO
 * (borrado). Las escrituras toman el bloqueo de la competición (D3) y comprueban la sesión otra
 * vez con él, igual que {@link ParticipanteService#corregirDatos}. Spec 010 (RF17): en FINALIZADA,
 * dentro del periodo de solo lectura, la consulta funciona y registrar o borrar dan
 * RESULTADOS_CERRADOS; pasado el plazo, SESION_FINALIZADA.
 */
@Service
public class ResultadosParticipanteService {

    private final AccesoCompeticion acceso;
    private final ParticipanteRepository participantes;
    private final PruebaRepository pruebas;
    private final RegistroResultados registro;
    private final CalculoPuntos calculo;
    private final Clock reloj;

    public ResultadosParticipanteService(AccesoCompeticion acceso, ParticipanteRepository participantes,
                                         PruebaRepository pruebas, RegistroResultados registro,
                                         CalculoPuntos calculo, Clock reloj) {
        this.acceso = acceso;
        this.participantes = participantes;
        this.pruebas = pruebas;
        this.registro = registro;
        this.calculo = calculo;
        this.reloj = reloj;
    }

    /** Pantallas "Bloques", "Vías" y "Puntos": lectura sin bloqueo (el filtro ya validó la sesión). */
    @Transactional(readOnly = true)
    public ResultadosParticipanteDto consultar(ParticipanteSesion sesion) {
        Participante p = participantes.findById(sesion.participanteId())
                .orElseThrow(ResultadosParticipanteService::sesionNoValida);
        Competicion c = p.getEquipo().getCompeticion();
        PlazoLectura.comprobarSesion(c, reloj);
        // BORRADOR e INSCRIPCION_ABIERTA no tienen resultados; EN_CURSO y el periodo de FINALIZADA sí
        if (c.getEstado() != EstadoCompeticion.EN_CURSO && c.getEstado() != EstadoCompeticion.FINALIZADA) {
            throw new NegocioException(HttpStatus.CONFLICT, CodigoError.RESULTADOS_CERRADOS);
        }
        return calculo.de(c, p);
    }

    /** RF16: registra o cambia el nivel de un bloque del participante de la sesión. */
    @Transactional
    public ResultadosParticipanteDto registrar(ParticipanteSesion sesion, Long pruebaId, NivelRequest req) {
        Competicion c = bloquearCompeticion(sesion);
        Participante p = participanteDeLaSesion(sesion);
        comprobarAbierta(c);
        Prueba prueba = bloque(c, pruebaId);
        Puntuacion nivel = registro.nivel(c, prueba, req == null ? null : req.etiqueta());
        registro.registrar(prueba, p, nivel, null);   // autor vacío = el propio participante
        return calculo.de(c, p);
    }

    /** RF17: deshace el resultado de uno de sus bloques (también si lo registró el organizador). */
    @Transactional
    public ResultadosParticipanteDto borrar(ParticipanteSesion sesion, Long pruebaId) {
        Competicion c = bloquearCompeticion(sesion);
        Participante p = participanteDeLaSesion(sesion);
        comprobarAbierta(c);
        Prueba prueba = bloque(c, pruebaId);
        registro.borrar(prueba, p);
        return calculo.de(c, p);
    }

    private Competicion bloquearCompeticion(ParticipanteSesion sesion) {
        return acceso.bloquear(sesion.competicionId()).orElseThrow(ResultadosParticipanteService::sesionNoValida);
    }

    /** La sesión se vuelve a comprobar ya con el bloqueo: pudo cambiar el PIN o eliminarse al participante. */
    private Participante participanteDeLaSesion(ParticipanteSesion sesion) {
        return participantes.findById(sesion.participanteId())
                .filter(x -> sesion.resumenSesion().equals(x.getHashTokenSesion()))
                .orElseThrow(ResultadosParticipanteService::sesionNoValida);
    }

    /**
     * Para escribir: SESION_FINALIZADA (solo pasado el plazo) antes que RESULTADOS_CERRADOS (RF10),
     * que en el periodo de solo lectura de FINALIZADA también sale de aquí (RF17).
     */
    private void comprobarAbierta(Competicion c) {
        PlazoLectura.comprobarSesion(c, reloj);
        registro.comprobarEnCurso(c);
    }

    /** La prueba tiene que ser de la competición (404) y un bloque: las vías las registra el monitor (RF18). */
    private Prueba bloque(Competicion c, Long pruebaId) {
        Prueba prueba = pruebas.findByIdAndCompeticionId(pruebaId, c.getId())
                .orElseThrow(() -> new NegocioException(HttpStatus.NOT_FOUND, CodigoError.PRUEBA_NO_ENCONTRADA));
        if (prueba.getTipo() == TipoPrueba.VIA) {
            throw new NegocioException(HttpStatus.FORBIDDEN, CodigoError.NO_AUTORIZADO);
        }
        return prueba;
    }

    private static NegocioException sesionNoValida() {
        return new NegocioException(HttpStatus.UNAUTHORIZED, CodigoError.SESION_NO_VALIDA);
    }
}
