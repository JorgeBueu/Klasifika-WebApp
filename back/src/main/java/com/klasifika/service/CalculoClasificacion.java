package com.klasifika.service;

import com.klasifika.dto.CategoriaClasificacionDto;
import com.klasifika.dto.CategoriaParticipanteDto;
import com.klasifika.dto.FilaClasificacionDto;
import com.klasifika.dto.FilaParticipanteDto;
import com.klasifika.dto.IntegranteDto;
import com.klasifika.entity.Categoria;
import com.klasifika.entity.Competicion;
import com.klasifika.entity.Equipo;
import com.klasifika.entity.Participante;
import com.klasifika.repository.CategoriaRepository;
import com.klasifika.repository.EquipoRepository;
import com.klasifika.repository.ParticipanteRepository;
import com.klasifika.repository.PuntosEquipo;
import com.klasifika.repository.ResultadoRepository;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

/**
 * Clasificación de toda la competición (spec 009, RF1 a RF3). Los puntos no se guardan: se suman en
 * PostgreSQL desde PUNTUACION con una sola consulta agregada. Son cuatro consultas en total, sin
 * una por equipo. El orden y las posiciones los pone {@link OrdenClasificacion}. Hay que llamarlo
 * dentro de una transacción (la de lectura coherente de T-3).
 */
@Component
public class CalculoClasificacion {

    private final CategoriaRepository categorias;
    private final EquipoRepository equipos;
    private final ParticipanteRepository participantes;
    private final ResultadoRepository resultados;

    public CalculoClasificacion(CategoriaRepository categorias, EquipoRepository equipos,
                                ParticipanteRepository participantes, ResultadoRepository resultados) {
        this.categorias = categorias;
        this.equipos = equipos;
        this.participantes = participantes;
        this.resultados = resultados;
    }

    /** Un equipo con sus puntos y sus integrantes, antes de ordenar. */
    private record Candidato(Equipo equipo, int puntos, List<IntegranteDto> integrantes) { }

    /** Una categoría con sus candidatos, sin ordenar. */
    private record Grupo(Categoria categoria, List<Candidato> candidatos) { }

    /** Todas las categorías en el orden de la configuración, cada una con sus equipos ya ordenados. */
    public List<CategoriaClasificacionDto> calcular(Competicion c) {
        List<CategoriaClasificacionDto> resultado = new ArrayList<>();
        for (Grupo g : cargar(c)) {
            List<FilaClasificacionDto> filas = OrdenClasificacion.ordenar(entradas(g.candidatos())).stream()
                    .map(p -> {
                        List<IntegranteDto> dentro = integrantesDe(g.candidatos(), p.entrada().equipoId());
                        return new FilaClasificacionDto(p.entrada().equipoId(), p.entrada().nombre(),
                                p.posicion(), p.empate(), dentro.isEmpty(), dentro, p.entrada().puntos());
                    })
                    .toList();
            resultado.add(new CategoriaClasificacionDto(g.categoria().getId(), g.categoria().getNombre(), filas));
        }
        return resultado;
    }

    /**
     * Spec 010, RF4, D45, D70: como {@link #calcular}, pero sin las inscripciones individuales sin
     * nadie dentro ("Pendente"), que se quitan ANTES de ordenar para que las posiciones salgan sin
     * huecos. Las parejas sin nadie dentro se quedan (RF8). Las filas solo llevan lo que el
     * participante puede ver (D5, D15): id, nombre, posición, empate y puntos.
     */
    public List<CategoriaParticipanteDto> calcularParaParticipante(Competicion c) {
        boolean individual = c.getPersonasPorEquipo() == 1;
        List<CategoriaParticipanteDto> resultado = new ArrayList<>();
        for (Grupo g : cargar(c)) {
            List<Candidato> visibles = g.candidatos().stream()
                    .filter(x -> !(individual && x.integrantes().isEmpty()))
                    .toList();
            List<FilaParticipanteDto> filas = OrdenClasificacion.ordenar(entradas(visibles)).stream()
                    .map(p -> new FilaParticipanteDto(p.entrada().equipoId(), p.entrada().nombre(),
                            p.posicion(), p.empate(), p.entrada().puntos()))
                    .toList();
            resultado.add(new CategoriaParticipanteDto(g.categoria().getId(), g.categoria().getNombre(), filas));
        }
        return resultado;
    }

    private static List<OrdenClasificacion.Entrada> entradas(List<Candidato> candidatos) {
        return candidatos.stream()
                .map(x -> new OrdenClasificacion.Entrada(x.equipo().getId(), x.equipo().getNombre(), x.puntos()))
                .toList();
    }

    private static List<IntegranteDto> integrantesDe(List<Candidato> candidatos, Long equipoId) {
        return candidatos.stream().filter(x -> x.equipo().getId().equals(equipoId)).findFirst()
                .map(Candidato::integrantes).orElse(List.of());
    }

    /** Las cuatro consultas de siempre: puntos por equipo, integrantes, equipos y categorías. */
    private List<Grupo> cargar(Competicion c) {
        Map<Long, Integer> puntos = new HashMap<>();
        for (PuntosEquipo pe : resultados.sumarPorEquipo(c.getId())) {
            puntos.put(pe.equipoId(), pe.puntos().intValue());
        }
        Map<Long, List<IntegranteDto>> integrantes = new HashMap<>();
        for (Participante p : participantes.findByEquipoCompeticionIdOrderByFechaAltaAscIdAsc(c.getId())) {
            integrantes.computeIfAbsent(p.getEquipo().getId(), k -> new ArrayList<>())
                    .add(new IntegranteDto(p.getId(), p.getNombre()));
        }
        Map<Long, List<Equipo>> porCategoria = new HashMap<>();
        for (Equipo e : equipos.listarConCategoria(c.getId())) {
            porCategoria.computeIfAbsent(e.getCategoria().getId(), k -> new ArrayList<>()).add(e);
        }

        List<Grupo> grupos = new ArrayList<>();
        for (Categoria cat : categorias.findByCompeticionIdOrderByIdAsc(c.getId())) {
            List<Candidato> candidatos = porCategoria.getOrDefault(cat.getId(), List.of()).stream()
                    .map(e -> new Candidato(e, puntos.getOrDefault(e.getId(), 0),
                            integrantes.getOrDefault(e.getId(), List.of())))
                    .toList();
            grupos.add(new Grupo(cat, candidatos));
        }
        return grupos;
    }
}
