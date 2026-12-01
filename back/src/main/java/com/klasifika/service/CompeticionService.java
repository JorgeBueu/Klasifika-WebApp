package com.klasifika.service;

import com.klasifika.dto.CambiarEstadoRequest;
import com.klasifika.dto.CompeticionDetalleDto;
import com.klasifika.dto.CompeticionResumenDto;
import com.klasifika.dto.CrearCompeticionRequest;
import com.klasifika.entity.Competicion;
import com.klasifika.entity.EstadoCompeticion;
import com.klasifika.entity.NivelPuntuacion;
import com.klasifika.entity.Puntuacion;
import com.klasifika.entity.TipoPrueba;
import com.klasifika.error.CodigoError;
import com.klasifika.error.NegocioException;
import com.klasifika.repository.CategoriaRepository;
import com.klasifika.repository.CompeticionRepository;
import com.klasifika.repository.EquipoRepository;
import com.klasifika.repository.OrganizacionRepository;
import com.klasifika.repository.ParticipanteRepository;
import com.klasifika.repository.PruebaRepository;
import com.klasifika.repository.PuntuacionRepository;
import com.klasifika.repository.Recuento;
import com.klasifika.repository.ResultadoRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Crear, consultar y cambiar de estado una competición. El guardado de la configuración (nombre,
 * fecha, modalidad, pruebas y puntos) vive en {@link ConfiguracionService}: desde la spec 003 solo
 * hay un guardado único, sin operaciones que guarden una parte.
 */
@Service
public class CompeticionService {

    private static final int MAX_NOMBRE = 100;

    private final AccesoCompeticion acceso;
    private final CompeticionRepository competiciones;
    private final OrganizacionRepository organizaciones;
    private final CategoriaRepository categorias;
    private final PruebaRepository pruebas;
    private final PuntuacionRepository puntuaciones;
    private final EquipoRepository equipos;
    private final ParticipanteRepository participantes;
    private final ResultadoRepository resultados;
    private final DetalleCompeticion detalle;
    private final Clock reloj;
    private final ApplicationEventPublisher eventos;

    public CompeticionService(AccesoCompeticion acceso, CompeticionRepository competiciones,
                              OrganizacionRepository organizaciones, CategoriaRepository categorias,
                              PruebaRepository pruebas, PuntuacionRepository puntuaciones,
                              EquipoRepository equipos, ParticipanteRepository participantes,
                              ResultadoRepository resultados, DetalleCompeticion detalle, Clock reloj,
                              ApplicationEventPublisher eventos) {
        this.resultados = resultados;
        this.equipos = equipos;
        this.participantes = participantes;
        this.acceso = acceso;
        this.competiciones = competiciones;
        this.organizaciones = organizaciones;
        this.categorias = categorias;
        this.pruebas = pruebas;
        this.puntuaciones = puntuaciones;
        this.detalle = detalle;
        this.reloj = reloj;
        this.eventos = eventos;
    }

    /**
     * Competiciones de la organización, de la más reciente a la más antigua (RF14, RF15), con las
     * cifras de equipos y participantes (RF3). Las cifras salen de dos consultas agrupadas por
     * competición, no de una consulta por fila; una competición sin equipos no aparece en ellas y
     * cuenta 0.
     */
    @Transactional(readOnly = true)
    public List<CompeticionResumenDto> listar(Long organizacionId) {
        Map<Long, Long> totalEquipos = comoMapa(equipos.contarPorCompeticion(organizacionId));
        Map<Long, Long> totalParticipantes = comoMapa(participantes.contarPorCompeticion(organizacionId));
        Instant ahora = reloj.instant();
        return competiciones.findByOrganizacionIdOrderByFechaEventoDesc(organizacionId).stream()
                .map(c -> new CompeticionResumenDto(c.getId(), c.getNombre(), c.getFechaEvento(),
                        c.getEstado().name(), c.getPersonasPorEquipo(), totalEquipos.getOrDefault(c.getId(), 0L),
                        totalParticipantes.getOrDefault(c.getId(), 0L),
                        PlazoBorrado.sinFinalizar(c.getEstado(), c.getFechaEvento(), ahora)))
                .toList();
    }

    private static Map<Long, Long> comoMapa(List<Recuento> recuentos) {
        return recuentos.stream().collect(Collectors.toMap(Recuento::competicionId, Recuento::total));
    }

    /**
     * RF1, RF2, RF4 y RF5: elimina la competición con todo lo suyo. Mismo bloqueo de fila que el
     * resto de operaciones (cargarParaModificar): si "Empezar" llega a la vez, una de las dos
     * espera a la otra. No usa la versión (RF4). En EN_CURSO no se elimina; se comprueba después
     * de cargar con la organización, así otra organización recibe 404 y no 409.
     * El orden de los borrados lo marcan las claves foráneas, que no tienen ON DELETE CASCADE
     * (decisión de la 002): nunca se borra una fila a la que otra todavía apunta. Todo va en una
     * sola transacción: si algo falla, no se borra nada.
     * Los RESULTADO se borran los primeros (RF34 de la 005). Cuando existan TURNO e HISTORIAL,
     * también aquí, antes que lo que referencian
     * (spec 003, Fuera de alcance).
     */
    @Transactional
    public void eliminar(Long organizacionId, Long id) {
        Competicion c = acceso.cargarParaModificar(organizacionId, id);
        if (c.getEstado() == EstadoCompeticion.EN_CURSO) {
            throw new NegocioException(HttpStatus.CONFLICT, CodigoError.COMPETICION_NO_ELIMINABLE);
        }
        resultados.borrarDeCompeticion(id);
        participantes.borrarDeCompeticion(id);
        equipos.borrarDeCompeticion(id);
        puntuaciones.borrarDeCompeticion(id);
        pruebas.borrarDeCompeticion(id);
        categorias.borrarDeCompeticion(id);
        competiciones.borrarPorId(id);
        // spec 011, P8: tras el commit, el canal público cierra sus conexiones (D60)
        eventos.publishEvent(CambioCompeticion.eliminada(id));
    }

    /**
     * RF13 y RF31: nace en BORRADOR, por parejas, con 3 + 4 niveles de puntuación a 0 y versión 0.
     * RF7: la fecha del evento no puede ser anterior a hoy (en Europe/Madrid).
     */
    @Transactional
    public CompeticionDetalleDto crear(Long organizacionId, CrearCompeticionRequest req) {
        List<String> errores = new ArrayList<>();
        String nombre = validarNombreYFecha(req.nombre(), req.fechaEvento(), errores);
        lanzarSiHayErrores(errores);
        comprobarDuplicado(organizacionId, nombre, null);

        Competicion c = new Competicion(organizaciones.getReferenceById(organizacionId), nombre,
                req.fechaEvento());
        // saveAndFlush: el INSERT se envía ya, así un choque con el índice único salta aquí
        c = competiciones.saveAndFlush(c);
        // RF16: 3 niveles de bloque y 3 zonas + "Sen zona", todos a 0, cada uno con su orden
        int n = NivelPuntuacion.NIVELES_POR_DEFECTO;
        for (TipoPrueba tipo : TipoPrueba.values()) {
            for (NivelPuntuacion nivel : NivelPuntuacion.activos(tipo, n)) {
                puntuaciones.save(new Puntuacion(c, nivel, 0, nivel.orden(n)));
            }
        }
        puntuaciones.flush();
        return detalle.de(c);
    }

    @Transactional(readOnly = true)
    public CompeticionDetalleDto obtener(Long organizacionId, Long id) {
        return detalle.de(acceso.cargarParaLeer(organizacionId, id));
    }

    /**
     * RF18 a RF21 (001) y RF21 (003). Solo se avanza al estado siguiente de la secuencia; no hay
     * marcha atrás ni saltos. Desde la spec 003 este cambio solo sirve para EN_CURSO y FINALIZADA:
     * pasar a INSCRIPCION_ABIERTA se hace únicamente con "Abrir inscricións" (que valida y guarda
     * todos los datos a la vez), así que pedirlo aquí es siempre TRANSICION_NO_PERMITIDA.
     * No llama a comprobarEditable: de EN_CURSO a FINALIZADA se puede pasar aunque la
     * configuración esté bloqueada (RF34). Con el bloqueo de la fila, un cambio de configuración
     * que llegue a la vez espera a que esta transacción acabe y entonces ve el estado nuevo.
     * Cada cambio de estado sube la versión (RF20).
     */
    @Transactional
    public CompeticionDetalleDto cambiarEstado(Long organizacionId, Long id, CambiarEstadoRequest req) {
        Competicion c = acceso.cargarParaModificar(organizacionId, id);

        EstadoCompeticion destino = parsearEstado(req.estado());
        // INSCRIPCION_ABIERTA se rechaza siempre (RF21), aunque sea el estado siguiente
        if (destino == null || destino == EstadoCompeticion.INSCRIPCION_ABIERTA
                || destino != c.getEstado().siguiente()) {
            throw new NegocioException(HttpStatus.CONFLICT, CodigoError.TRANSICION_NO_PERMITIDA);
        }
        if (destino == EstadoCompeticion.EN_CURSO) {
            comprobarRequisitosParaEmpezar(c);
            c.setFechaInicio(reloj.instant());
        } else if (destino == EstadoCompeticion.FINALIZADA) {
            // Spec 010 (D65): la casilla es obligatoria y booleana, y se exige DESPUÉS de comprobar la
            // transición (un cliente desactualizado recibe antes TRANSICION_NO_PERMITIDA) y antes de cambiar nada
            if (req.ocultarClasificacion() == null) {
                throw new NegocioException(HttpStatus.BAD_REQUEST, CodigoError.PETICION_INVALIDA);
            }
            c.setFechaFin(reloj.instant());
            c.setClasificacionOculta(req.ocultarClasificacion());   // D27: en la misma operación
        }
        c.setEstado(destino);
        c.incrementarVersion();
        CompeticionDetalleDto dto = detalle.de(competiciones.saveAndFlush(c));
        if (destino == EstadoCompeticion.FINALIZADA) {
            // Spec 009, T-5 (D31): el canal en directo avisa del estado y cierra, tras el commit
            eventos.publishEvent(CambioCompeticion.finalizada(c));
        }
        return dto;
    }

    private static EstadoCompeticion parsearEstado(String texto) {
        if (texto == null) {
            return null;
        }
        try {
            return EstadoCompeticion.valueOf(texto);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    /** RF20: devuelve todos los códigos que fallan a la vez, no solo el primero. */
    private void comprobarRequisitosParaEmpezar(Competicion c) {
        List<String> errores = new ArrayList<>();
        long bloques = pruebas.countByCompeticionIdAndTipo(c.getId(), TipoPrueba.BLOQUE);
        long vias = pruebas.countByCompeticionIdAndTipo(c.getId(), TipoPrueba.VIA);

        if (categorias.countByCompeticionId(c.getId()) == 0) {
            errores.add(CodigoError.SIN_CATEGORIAS);
        }
        if (bloques + vias == 0) {
            errores.add(CodigoError.SIN_PRUEBAS);
        }
        // Regla de puntos a 0: solo cuenta para un tipo que tiene pruebas. Con 0 vías, que los
        // niveles de vías estén a 0 es irrelevante; y basta con que UN nivel sea > 0 (por
        // ejemplo, solo VIA_SIN_ZONA) para que el tipo se considere puntuado.
        if (bloques > 0 && todosACero(c.getId(), TipoPrueba.BLOQUE)) {
            errores.add(CodigoError.PUNTOS_A_CERO_BLOQUE);
        }
        if (vias > 0 && todosACero(c.getId(), TipoPrueba.VIA)) {
            errores.add(CodigoError.PUNTOS_A_CERO_VIA);
        }
        if (!errores.isEmpty()) {
            throw new NegocioException(HttpStatus.CONFLICT, errores);
        }
    }

    private boolean todosACero(Long competicionId, TipoPrueba tipo) {
        return puntuaciones.findByCompeticionIdAndTipoPrueba(competicionId, tipo).stream()
                .allMatch(p -> p.getPuntos() == 0);
    }

    /**
     * Valida nombre y fecha acumulando códigos; devuelve el nombre ya sin espacios en los extremos.
     * RF7: una fecha anterior a hoy en Madrid es FECHA_EVENTO_PASADA (hoy sí vale).
     */
    private String validarNombreYFecha(String nombreCrudo, LocalDate fecha, List<String> errores) {
        String nombre = nombreCrudo == null ? "" : nombreCrudo.strip();
        if (nombre.isEmpty()) {
            errores.add(CodigoError.NOMBRE_COMPETICION_VACIO);
        } else if (nombre.length() > MAX_NOMBRE) {
            errores.add(CodigoError.NOMBRE_COMPETICION_DEMASIADO_LARGO);
        }
        if (fecha == null) {
            errores.add(CodigoError.FECHA_EVENTO_INVALIDA);
        } else if (fecha.isBefore(CalendarioMadrid.hoy(reloj))) {
            errores.add(CodigoError.FECHA_EVENTO_PASADA);
        }
        return nombre;
    }

    private static void lanzarSiHayErrores(List<String> errores) {
        if (!errores.isEmpty()) {
            throw new NegocioException(HttpStatus.BAD_REQUEST, errores);
        }
    }

    /**
     * Comprobación previa para dar un error limpio en el caso normal. La garantía real es el
     * índice único de la base de datos: si dos peticiones pasan esta comprobación a la vez, una
     * fallará en el INSERT y ManejadorErrores la traducirá al mismo código.
     */
    private void comprobarDuplicado(Long organizacionId, String nombre, Long excluirId) {
        if (competiciones.existsNombreEnOrganizacion(organizacionId, nombre, excluirId)) {
            throw new NegocioException(HttpStatus.CONFLICT, CodigoError.COMPETICION_DUPLICADA);
        }
    }
}
