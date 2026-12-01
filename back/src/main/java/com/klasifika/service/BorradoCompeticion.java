package com.klasifika.service;

import com.klasifika.entity.Competicion;
import com.klasifika.entity.Equipo;
import com.klasifika.entity.Participante;
import com.klasifika.repository.CompeticionRepository;
import com.klasifika.repository.EquipoRepository;
import com.klasifika.repository.ParticipanteRepository;
import java.time.Clock;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Spec 012, B4: borra los datos personales de UNA competición, en una sola transacción (todo o
 * nada, D11). Las filas de PARTICIPANTE y EQUIPO no se eliminan: los resultados apuntan a
 * PARTICIPANTE y los puntos se calculan desde ellos. Se queda el nombre neutro y se vacía el resto.
 * Es un bean aparte de BorradoDatosService para que cada llamada tenga su propia transacción.
 */
@Component
public class BorradoCompeticion {

    /** Se guardan en la base de datos tal cual, no pasan por el catálogo del cliente (D36). */
    static final String PREFIJO_INTEGRANTE = "Integrante ";
    static final String PREFIJO_PARTICIPANTE = "Participante ";
    /**
     * Nombre provisional de la fase 1: tabulador + id. Un nombre real se valida con strip(), que quita
     * los espacios Unicode (tabulador incluido) del principio, así que nunca puede empezar por tabulador;
     * y el índice único de la base (lower(trim(nombre))) solo quita espacios normales, así que el
     * provisional no se confunde con ningún nombre real. Cabe en el VARCHAR(50).
     */
    private static final String PROVISIONAL = "\t";

    /** Resultado de un borrado hecho. */
    public record ResumenBorrado(long competicionId, int participantes, int inscripciones) {}

    private final CompeticionRepository competiciones;
    private final EquipoRepository equipos;
    private final ParticipanteRepository participantes;
    private final Clock reloj;

    public BorradoCompeticion(CompeticionRepository competiciones, EquipoRepository equipos,
                              ParticipanteRepository participantes, Clock reloj) {
        this.competiciones = competiciones;
        this.equipos = equipos;
        this.participantes = participantes;
        this.reloj = reloj;
    }

    /**
     * Devuelve vacío si ya no tocaba (otra ejecución se adelantó o la competición se eliminó, D7):
     * se vuelve a comprobar con la fila bloqueada, así dos ejecuciones a la vez son idempotentes.
     */
    @Transactional
    public Optional<ResumenBorrado> borrar(Long competicionId) {
        // el mismo bloqueo que "Finalizar", "Publicar clasificación" y "Eliminar" (D12)
        Optional<Competicion> bloqueada = competiciones.findParaModificarPorId(competicionId);
        if (bloqueada.isEmpty()) {
            return Optional.empty();
        }
        Competicion c = bloqueada.get();
        if (!PlazoBorrado.toca(c.getEstado(), c.getFechaFin(), c.getFechaBorradoDatos(), reloj.instant())) {
            return Optional.empty();
        }
        List<Equipo> inscripciones = equipos.listarConCategoria(competicionId);          // por id
        List<Participante> personas =
                participantes.findByEquipoCompeticionIdOrderByFechaAltaAscIdAsc(competicionId);
        boolean individual = c.getPersonasPorEquipo() == 1;

        // Fase 1 (D26, D37): nombres provisionales únicos, para que la fase 2 no choque nunca con un
        // nombre real aunque coincida con uno neutro en orden cruzado.
        for (Participante p : personas) {
            p.setNombre(PROVISIONAL + p.getId());
        }
        if (individual) {
            for (Equipo e : inscripciones) {
                e.setNombre(PROVISIONAL + e.getId());
            }
        }
        participantes.flush();

        // Fase 2: nombres neutros y vaciado del resto.
        if (individual) {
            anonimizarIndividual(inscripciones, personas);
        } else {
            anonimizarParejas(personas);
        }
        c.registrarBorradoDatos(reloj.instant());
        participantes.flush();
        return Optional.of(new ResumenBorrado(competicionId, personas.size(), inscripciones.size()));
    }

    /** D17, D30: "Participante N" por id del equipo; su participante (si hay) recibe el mismo nombre. */
    private void anonimizarIndividual(List<Equipo> inscripciones, List<Participante> personas) {
        Map<Long, Participante> porEquipo = new LinkedHashMap<>();
        for (Participante p : personas) {
            porEquipo.put(p.getEquipo().getId(), p);
        }
        int n = 1;
        for (Equipo e : inscripciones) {
            String nombre = PREFIJO_PARTICIPANTE + n++;
            e.setNombre(nombre);
            Participante p = porEquipo.get(e.getId());
            if (p != null) {
                p.anonimizar(nombre);
            }
        }
    }

    /** D18, D30: "Integrante N" por fecha_alta e id dentro de cada equipo; el equipo conserva su nombre. */
    private void anonimizarParejas(List<Participante> personas) {
        Map<Long, List<Participante>> porEquipo = new LinkedHashMap<>();
        for (Participante p : personas) {   // ya vienen por fecha_alta, id
            porEquipo.computeIfAbsent(p.getEquipo().getId(), k -> new ArrayList<>()).add(p);
        }
        for (List<Participante> deEquipo : porEquipo.values()) {
            int n = 1;
            for (Participante p : deEquipo) {
                p.anonimizar(PREFIJO_INTEGRANTE + n++);
            }
        }
    }
}
