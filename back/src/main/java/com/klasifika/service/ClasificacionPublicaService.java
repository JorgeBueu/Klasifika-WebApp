package com.klasifika.service;

import com.klasifika.dto.ClasificacionPublicaDto;
import com.klasifika.entity.Competicion;
import com.klasifika.entity.EstadoCompeticion;
import com.klasifika.directo.CanalPublico;
import com.klasifika.error.CodigoError;
import com.klasifika.error.NegocioException;
import com.klasifika.repository.CompeticionRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * Clasificación pública, sin credencial (spec 011, RF3 a RF5, RF8). Orden de errores:
 * CLASIFICACION_PUBLICA_NO_ENCONTRADA (formato no válido, código inexistente o competición
 * eliminada) -> CLASIFICACION_PUBLICA_CADUCADA (pasado el plazo de la 010). No recibe nada de la
 * sesión: no hay "equipo propio". Sin límite de intentos fallidos (D44). El canal en directo
 * añade, tras los dos anteriores, RESULTADOS_CERRADOS (409) y DIRECTO_COMPLETO (503).
 */
@Service
public class ClasificacionPublicaService {

    private final CompeticionRepository competiciones;
    private final CalculoClasificacion calculo;
    private final CanalPublico canal;
    private final Clock reloj;

    public ClasificacionPublicaService(CompeticionRepository competiciones, CalculoClasificacion calculo,
                                       CanalPublico canal, Clock reloj) {
        this.competiciones = competiciones;
        this.calculo = calculo;
        this.canal = canal;
        this.reloj = reloj;
    }

    /**
     * REPEATABLE_READ como la clasificación del organizador y la del participante: las consultas ven
     * la base de datos del mismo instante. No toma el bloqueo de la fila: es una lectura sin escribir.
     * Con la clasificación oculta, o antes de empezar, no se calcula nada (RF4, RF5).
     */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public ClasificacionPublicaDto leer(String codigo) {
        Competicion c = cargar(codigo);
        comprobarVigente(c);
        boolean conDatos = !c.isClasificacionOculta()
                && (c.getEstado() == EstadoCompeticion.EN_CURSO || c.getEstado() == EstadoCompeticion.FINALIZADA);
        return new ClasificacionPublicaDto(c.getNombre(), c.getOrganizacion().getNombre(),
                c.getPersonasPorEquipo() == 1, c.getEstado().name(), c.isClasificacionOculta(), caducaEn(c),
                conDatos ? calculo.calcularParaParticipante(c) : List.of());
    }

    /**
     * Abre el canal en directo (RF6, RF31). Como {@code abrirDirecto} de la 010, toma el bloqueo de la
     * fila de la competición: abrir y "Finalizar", "Publicar" o "Eliminar" van uno detrás de otro. O la
     * suscripción entra antes y recibe el aviso y el cierre, o llega después y recibe 409 o 404 (P9).
     * Se abre en EN_CURSO (visible u oculta) y en FINALIZADA mientras siga oculta; en cualquier otro
     * caso, 409 RESULTADOS_CERRADOS. Si ya hay 500 abiertas, el canal lanza 503 DIRECTO_COMPLETO.
     */
    @Transactional
    public SseEmitter abrirDirecto(String codigo) {
        if (!CodigoPublico.valido(codigo)) {
            throw noEncontrada();
        }
        Competicion c = competiciones.findParaModificarPorCodigoPublico(codigo)
                .orElseThrow(ClasificacionPublicaService::noEncontrada);
        comprobarVigente(c);
        boolean abierto = c.getEstado() == EstadoCompeticion.EN_CURSO
                || (c.getEstado() == EstadoCompeticion.FINALIZADA && c.isClasificacionOculta());
        if (!abierto) {
            throw new NegocioException(HttpStatus.CONFLICT, CodigoError.RESULTADOS_CERRADOS);
        }
        // en FINALIZADA oculta el canal se cierra solo cuando acaba el plazo (RF6)
        Instant fin = c.getEstado() == EstadoCompeticion.FINALIZADA ? PlazoLectura.cierre(c.getFechaFin()) : null;
        return canal.abrir(c.getId(), fin);
    }

    /** 404 si el formato no es válido (sin ir a la base de datos) o si no existe. */
    private Competicion cargar(String codigo) {
        if (!CodigoPublico.valido(codigo)) {
            throw noEncontrada();
        }
        return competiciones.findByCodigoPublico(codigo).orElseThrow(ClasificacionPublicaService::noEncontrada);
    }

    /**
     * 410 si está FINALIZADA y el plazo ya no está vigente (RF8, D36). Eso incluye fecha_fin vacía
     * (D57 de la 010). En los demás estados la dirección vale siempre.
     */
    private void comprobarVigente(Competicion c) {
        if (c.getEstado() == EstadoCompeticion.FINALIZADA
                && !PlazoLectura.vigente(c.getEstado(), c.getFechaFin(), reloj.instant())) {
            throw new NegocioException(HttpStatus.GONE, CodigoError.CLASIFICACION_PUBLICA_CADUCADA);
        }
    }

    /** Primer instante en que ya no vale, solo en FINALIZADA con fecha_fin (D45); si no, null. */
    private static Instant caducaEn(Competicion c) {
        return c.getEstado() == EstadoCompeticion.FINALIZADA && c.getFechaFin() != null
                ? PlazoLectura.cierre(c.getFechaFin()) : null;
    }

    private static NegocioException noEncontrada() {
        return new NegocioException(HttpStatus.NOT_FOUND, CodigoError.CLASIFICACION_PUBLICA_NO_ENCONTRADA);
    }
}
