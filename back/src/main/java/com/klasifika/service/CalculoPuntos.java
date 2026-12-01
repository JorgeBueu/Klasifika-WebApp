package com.klasifika.service;

import com.klasifika.dto.PruebaCortaDto;
import com.klasifika.dto.PuntosIntegranteDto;
import com.klasifika.dto.PuntuacionDto;
import com.klasifika.dto.ResultadoPruebaDto;
import com.klasifika.dto.ResultadosParticipanteDto;
import com.klasifika.entity.Competicion;
import com.klasifika.entity.Participante;
import com.klasifika.entity.Prueba;
import com.klasifika.entity.Puntuacion;
import com.klasifika.entity.Resultado;
import com.klasifika.entity.TipoPrueba;
import com.klasifika.repository.ParticipanteRepository;
import com.klasifika.repository.PruebaRepository;
import com.klasifika.repository.PuntuacionRepository;
import com.klasifika.repository.ResultadoRepository;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/**
 * Cálculo de los puntos de un equipo (RF12, RF22, D4). Los puntos no se guardan: se suman aquí,
 * en cada petición, desde el nivel (PUNTUACION) de cada resultado. Una prueba sin resultado cuenta
 * 0; "Sen zona" es un resultado que vale 0. La consulta agregada de toda la competición
 * (clasificación) es de otra spec.
 */
@Component
public class CalculoPuntos {

    private final PuntuacionRepository puntuaciones;
    private final PruebaRepository pruebas;
    private final ParticipanteRepository participantes;
    private final ResultadoRepository resultados;

    public CalculoPuntos(PuntuacionRepository puntuaciones, PruebaRepository pruebas,
                         ParticipanteRepository participantes, ResultadoRepository resultados) {
        this.puntuaciones = puntuaciones;
        this.pruebas = pruebas;
        this.participantes = participantes;
        this.resultados = resultados;
    }

    /** Carga lo necesario del equipo del participante y calcula. Hay que llamarlo dentro de una transacción. */
    public ResultadosParticipanteDto de(Competicion c, Participante propio) {
        Long equipoId = propio.getEquipo().getId();
        return calcular(puntuaciones.findByCompeticionIdOrderByTipoPruebaAscOrdenAsc(c.getId()),
                pruebas.findByCompeticionId(c.getId()),
                participantes.findByEquipoIdOrderByFechaAltaAscIdAsc(equipoId),
                resultados.deEquipo(equipoId), propio.getId(), c.getEstado().name());
    }

    /**
     * El cálculo en sí, sin base de datos (así se prueba con entidades a mano). {@code niveles} ya
     * viene en orden de pantalla; {@code integrantes} en orden de entrada; el propio va primero.
     */
    static ResultadosParticipanteDto calcular(List<Puntuacion> niveles, List<Prueba> todasLasPruebas,
                                              List<Participante> integrantes, List<Resultado> deEquipo,
                                              Long propioId, String estadoCompeticion) {
        List<PuntuacionDto> nivelesDto = niveles.stream()
                .map(p -> new PuntuacionDto(p.getTipoPrueba().name(), p.getEtiqueta(), p.getPuntos(),
                        p.getOrden()))
                .toList();
        int numIntentos = (int) niveles.stream().filter(p -> p.getTipoPrueba() == TipoPrueba.BLOQUE).count();

        List<Prueba> bloques = deTipo(todasLasPruebas, TipoPrueba.BLOQUE);
        List<Prueba> vias = deTipo(todasLasPruebas, TipoPrueba.VIA);

        // Orden de pantalla de los resultados: primero los bloques y después las vías, por número
        Comparator<Resultado> porPrueba = Comparator
                .comparing((Resultado r) -> r.getPrueba().getTipo())
                .thenComparingInt(r -> r.getPrueba().getNumero());
        Map<Long, List<Resultado>> porPersona = deEquipo.stream().sorted(porPrueba)
                .collect(Collectors.groupingBy(r -> r.getParticipante().getId()));

        List<Participante> ordenados = new ArrayList<>(integrantes);
        ordenados.sort(Comparator.comparing((Participante p) -> !p.getId().equals(propioId)));  // estable: el propio primero

        List<PuntosIntegranteDto> filas = new ArrayList<>();
        int totalEquipo = 0;
        for (Participante p : ordenados) {
            List<Resultado> suyos = porPersona.getOrDefault(p.getId(), List.of());
            int puntosBloques = suma(suyos, TipoPrueba.BLOQUE);
            int puntosVias = suma(suyos, TipoPrueba.VIA);
            List<ResultadoPruebaDto> dtos = suyos.stream()
                    .map(r -> new ResultadoPruebaDto(r.getPrueba().getId(), r.getPuntuacion().getEtiqueta(),
                            r.getPuntuacion().getPuntos()))
                    .toList();
            int total = puntosBloques + puntosVias;
            totalEquipo += total;
            filas.add(new PuntosIntegranteDto(p.getId(), p.getNombre(), p.getId().equals(propioId), dtos,
                    puntosBloques, puntosVias, total));
        }
        return new ResultadosParticipanteDto(numIntentos, nivelesDto, cortas(bloques), cortas(vias), filas,
                totalEquipo, estadoCompeticion);
    }

    private static List<Prueba> deTipo(List<Prueba> todas, TipoPrueba tipo) {
        return todas.stream().filter(p -> p.getTipo() == tipo)
                .sorted(Comparator.comparingInt(Prueba::getNumero)).toList();
    }

    private static List<PruebaCortaDto> cortas(List<Prueba> pruebas) {
        return pruebas.stream().map(p -> new PruebaCortaDto(p.getId(), p.getNumero())).toList();
    }

    private static int suma(List<Resultado> resultados, TipoPrueba tipo) {
        return resultados.stream().filter(r -> r.getPrueba().getTipo() == tipo)
                .mapToInt(r -> r.getPuntuacion().getPuntos()).sum();
    }
}
