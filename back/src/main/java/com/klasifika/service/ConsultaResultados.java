package com.klasifika.service;

import com.klasifika.dto.CategoriaClasificacionDto;
import com.klasifika.dto.EquipoBuscadoDto;
import com.klasifika.dto.FichaEquipoDto;
import com.klasifika.dto.FilaClasificacionDto;
import com.klasifika.dto.IntegranteDto;
import com.klasifika.dto.IntegranteResultadoDto;
import com.klasifika.dto.PruebaResultadosDto;
import com.klasifika.dto.PuntuacionDto;
import com.klasifika.dto.RegistroPruebaDto;
import com.klasifika.dto.ResumenPersonaDto;
import com.klasifika.entity.Competicion;
import com.klasifika.entity.Equipo;
import com.klasifika.entity.Participante;
import com.klasifika.entity.Prueba;
import com.klasifika.entity.Puntuacion;
import com.klasifika.entity.Resultado;
import com.klasifika.entity.TipoPrueba;
import com.klasifika.error.CodigoError;
import com.klasifika.error.NegocioException;
import com.klasifika.repository.EquipoRepository;
import com.klasifika.repository.ParticipanteRepository;
import com.klasifika.repository.PruebaRepository;
import com.klasifika.repository.PuntuacionRepository;
import com.klasifika.repository.ResultadoRepository;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

/**
 * Las lecturas que comparten el monitor y el organizador (RF25, RF32): el buscador, la pantalla de
 * registro de una prueba para un equipo y la ficha de un equipo. Solo lee; las comprobaciones de
 * permisos y de estado las hace antes cada servicio, en su orden de errores (RF33). Todo parte de
 * PARTICIPANTE, así que solo aparece quien ha entrado (RF15). Hay que llamarlo dentro de una
 * transacción.
 */
@Component
public class ConsultaResultados {

    private final ParticipanteRepository participantes;
    private final EquipoRepository equipos;
    private final PruebaRepository pruebas;
    private final PuntuacionRepository puntuaciones;
    private final ResultadoRepository resultados;

    public ConsultaResultados(ParticipanteRepository participantes, EquipoRepository equipos,
                              PruebaRepository pruebas, PuntuacionRepository puntuaciones,
                              ResultadoRepository resultados) {
        this.participantes = participantes;
        this.equipos = equipos;
        this.pruebas = pruebas;
        this.puntuaciones = puntuaciones;
        this.resultados = resultados;
    }

    /**
     * Equipos de la competición cuyo nombre, o el de alguno de los que han entrado, contiene el
     * texto (sin distinguir mayúsculas). Sin texto salen todos los que tienen a alguien dentro.
     * Los comodines de LIKE ("%", "_") se buscan como texto normal.
     */
    public List<EquipoBuscadoDto> buscar(Long competicionId, String texto) {
        Map<Long, EquipoBuscadoDto> porEquipo = new LinkedHashMap<>();
        Map<Long, List<IntegranteDto>> integrantes = new HashMap<>();
        for (Participante p : participantes.buscarEnCompeticion(competicionId, patron(texto))) {
            Equipo e = p.getEquipo();
            List<IntegranteDto> lista = integrantes.computeIfAbsent(e.getId(), k -> new ArrayList<>());
            lista.add(new IntegranteDto(p.getId(), p.getNombre()));
            porEquipo.computeIfAbsent(e.getId(), k -> new EquipoBuscadoDto(e.getId(), e.getNombre(),
                    e.getCategoria().getNombre(), lista));
        }
        return new ArrayList<>(porEquipo.values());
    }

    /** Pantalla de registro de una prueba (vía o bloque) para un equipo con alguien dentro. */
    public RegistroPruebaDto registroPrueba(Competicion c, Prueba prueba, Long equipoId) {
        Equipo e = equipoConIntegrantes(c.getId(), equipoId);
        List<Participante> integrantes = participantes.findByEquipoIdOrderByFechaAltaAscIdAsc(e.getId());
        List<Puntuacion> niveles = puntuaciones.findByCompeticionIdOrderByTipoPruebaAscOrdenAsc(c.getId());
        Map<Long, Resultado> suyos = new HashMap<>();
        for (Resultado r : resultados.dePruebaYEquipo(prueba.getId(), e.getId())) {
            suyos.put(r.getParticipante().getId(), r);
        }
        List<PuntuacionDto> delTipo = niveles.stream().filter(n -> n.getTipoPrueba() == prueba.getTipo())
                .map(ConsultaResultados::dto).toList();
        return new RegistroPruebaDto(prueba.getId(), prueba.getTipo().name(), prueba.getNumero(),
                numIntentos(niveles), delTipo, filas(integrantes, suyos));
    }

    /**
     * Ficha del equipo: todas sus pruebas, primero los bloques y después las vías, por número, más
     * (spec 009, RF10) el estado, la categoría, la posición, los puntos y el resumen por persona. La
     * posición y los puntos salen de la fila del equipo en {@code clasificacion}, calculada en la
     * misma transacción, así que la ficha y la tabla siempre cuadran.
     */
    public FichaEquipoDto ficha(Competicion c, Long equipoId, List<CategoriaClasificacionDto> clasificacion) {
        Equipo e = equipoConIntegrantes(c.getId(), equipoId);
        List<Participante> integrantes = participantes.findByEquipoIdOrderByFechaAltaAscIdAsc(e.getId());
        List<Puntuacion> niveles = puntuaciones.findByCompeticionIdOrderByTipoPruebaAscOrdenAsc(c.getId());
        // resultado de cada integrante en cada prueba: prueba -> (participante -> resultado)
        Map<Long, Map<Long, Resultado>> porPrueba = new HashMap<>();
        for (Resultado r : resultados.deEquipo(e.getId())) {
            porPrueba.computeIfAbsent(r.getPrueba().getId(), k -> new HashMap<>())
                    .put(r.getParticipante().getId(), r);
        }
        List<Prueba> todas = new ArrayList<>(pruebas.findByCompeticionId(c.getId()));
        todas.sort(Comparator.comparing(Prueba::getTipo).thenComparingInt(Prueba::getNumero));
        List<PruebaResultadosDto> filasPruebas = todas.stream()
                .map(p -> new PruebaResultadosDto(p.getId(), p.getTipo().name(), p.getNumero(),
                        filas(integrantes, porPrueba.getOrDefault(p.getId(), Map.of()))))
                .toList();

        CategoriaClasificacionDto categoria = null;
        FilaClasificacionDto fila = null;
        for (CategoriaClasificacionDto cat : clasificacion) {
            for (FilaClasificacionDto f : cat.equipos()) {
                if (f.equipoId().equals(e.getId())) {
                    categoria = cat;
                    fila = f;
                }
            }
        }
        if (fila == null) {
            // no debería pasar: el equipo y su categoría están en la misma lectura coherente
            throw new NegocioException(HttpStatus.NOT_FOUND, CodigoError.EQUIPO_NO_ENCONTRADO);
        }
        List<ResumenPersonaDto> personas = integrantes.stream()
                .map(p -> resumenPersona(p, porPrueba, todas))
                .toList();
        return new FichaEquipoDto(e.getId(), e.getNombre(), numIntentos(niveles),
                niveles.stream().map(ConsultaResultados::dto).toList(),
                integrantes.stream().map(p -> new IntegranteDto(p.getId(), p.getNombre())).toList(),
                filasPruebas, c.getEstado().name(), categoria.categoriaId(), categoria.nombre(),
                fila.posicion(), fila.empate(), fila.puntos(), personas);
    }

    /**
     * Resumen de una persona (RF10): sus puntos y cuántos bloques y vías tiene hechos sobre el
     * total. "Hecho" es tener resultado, también "Sen zona" o un nivel que vale 0. Se calcula sin
     * base de datos, a partir de los resultados del equipo ya agrupados por prueba.
     */
    static ResumenPersonaDto resumenPersona(Participante persona, Map<Long, Map<Long, Resultado>> porPrueba,
                                            List<Prueba> todas) {
        int puntos = 0;
        int bloquesHechos = 0;
        int viasHechas = 0;
        int totalBloques = 0;
        int totalVias = 0;
        for (Prueba p : todas) {
            boolean esBloque = p.getTipo() == TipoPrueba.BLOQUE;
            if (esBloque) {
                totalBloques++;
            } else {
                totalVias++;
            }
            Resultado r = porPrueba.getOrDefault(p.getId(), Map.of()).get(persona.getId());
            if (r != null) {
                puntos += r.getPuntuacion().getPuntos();
                if (esBloque) {
                    bloquesHechos++;
                } else {
                    viasHechas++;
                }
            }
        }
        return new ResumenPersonaDto(persona.getId(), persona.getNombre(), puntos, bloquesHechos, totalBloques,
                viasHechas, totalVias);
    }

    /** Un equipo de la competición solo existe para estas pantallas si alguien ha entrado (RF15). */
    private Equipo equipoConIntegrantes(Long competicionId, Long equipoId) {
        Equipo e = equipoId == null ? null
                : equipos.findByIdAndCompeticionId(equipoId, competicionId).orElse(null);
        if (e == null || participantes.countByEquipoId(e.getId()) == 0) {
            throw new NegocioException(HttpStatus.NOT_FOUND, CodigoError.EQUIPO_NO_ENCONTRADO);
        }
        return e;
    }

    private static List<IntegranteResultadoDto> filas(List<Participante> integrantes, Map<Long, Resultado> suyos) {
        return integrantes.stream().map(p -> {
            Resultado r = suyos.get(p.getId());
            return r == null
                    ? new IntegranteResultadoDto(p.getId(), p.getNombre(), null, null)
                    : new IntegranteResultadoDto(p.getId(), p.getNombre(), r.getPuntuacion().getEtiqueta(),
                            r.getPuntuacion().getPuntos());
        }).toList();
    }

    private static PuntuacionDto dto(Puntuacion p) {
        return new PuntuacionDto(p.getTipoPrueba().name(), p.getEtiqueta(), p.getPuntos(), p.getOrden());
    }

    private static int numIntentos(List<Puntuacion> niveles) {
        return (int) niveles.stream().filter(n -> n.getTipoPrueba() == TipoPrueba.BLOQUE).count();
    }

    /** "%texto%" en minúsculas con "!" como escape de "!", "%" y "_" (la consulta usa escape '!'). */
    static String patron(String texto) {
        String t = texto == null ? "" : texto.strip().toLowerCase(Locale.ROOT);
        return "%" + t.replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%";
    }
}
