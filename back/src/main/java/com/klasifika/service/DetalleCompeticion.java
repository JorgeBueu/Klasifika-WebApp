package com.klasifika.service;

import com.klasifika.dto.BorradoDatosDto;
import com.klasifika.dto.CategoriaDto;
import com.klasifika.dto.CompeticionDetalleDto;
import com.klasifika.dto.LigazonPublicaDto;
import com.klasifika.dto.PuntuacionDto;
import com.klasifika.entity.Competicion;
import com.klasifika.entity.EstadoCompeticion;
import com.klasifika.entity.TipoPrueba;
import com.klasifika.repository.CategoriaRepository;
import com.klasifika.repository.EquipoRepository;
import com.klasifika.repository.PruebaRepository;
import com.klasifika.repository.PuntuacionRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * Monta los datos de una competición tal como se devuelven al cliente (con categorías, número de
 * pruebas, puntos y versión). Lo usan CompeticionService y ConfiguracionService.
 */
@Component
public class DetalleCompeticion {

    private final CategoriaRepository categorias;
    private final PruebaRepository pruebas;
    private final PuntuacionRepository puntuaciones;
    private final EquipoRepository equipos;
    private final Clock reloj;

    public DetalleCompeticion(CategoriaRepository categorias, PruebaRepository pruebas,
                              PuntuacionRepository puntuaciones, EquipoRepository equipos, Clock reloj) {
        this.categorias = categorias;
        this.pruebas = pruebas;
        this.puntuaciones = puntuaciones;
        this.equipos = equipos;
        this.reloj = reloj;
    }

    public CompeticionDetalleDto de(Competicion c) {
        List<CategoriaDto> cats = categorias.findByCompeticionIdOrderByIdAsc(c.getId()).stream()
                .map(x -> new CategoriaDto(x.getId(), x.getNombre()))
                .toList();
        List<PuntuacionDto> pts = puntuaciones
                .findByCompeticionIdOrderByTipoPruebaAscOrdenAsc(c.getId()).stream()
                .map(p -> new PuntuacionDto(p.getTipoPrueba().name(), p.getEtiqueta(), p.getPuntos(),
                        p.getOrden()))
                .toList();
        // El número de niveles es el número de filas de cada tipo (D1); "Sen zona" no es una zona.
        int numIntentos = (int) pts.stream().filter(p -> p.tipoPrueba().equals(TipoPrueba.BLOQUE.name())).count();
        int filasVia = (int) pts.stream().filter(p -> p.tipoPrueba().equals(TipoPrueba.VIA.name())).count();
        return new CompeticionDetalleDto(c.getId(), c.getNombre(), c.getFechaEvento(),
                c.getEstado().name(), c.getPersonasPorEquipo(), c.isClasificacionOculta(),
                c.getFechaInicio(), c.getFechaFin(),
                (int) pruebas.countByCompeticionIdAndTipo(c.getId(), TipoPrueba.BLOQUE),
                (int) pruebas.countByCompeticionIdAndTipo(c.getId(), TipoPrueba.VIA),
                numIntentos, Math.max(0, filasVia - 1),
                cats, pts, c.getVersion(), equipos.existsByCompeticionId(c.getId()), ligazonPublica(c),
                borradoDatos(c));
    }

    /**
     * Spec 012, RF11, RF13, RF19 (B7). ultimoDia solo en FINALIZADA con fecha_fin; diaBorrado es el
     * día de Madrid del borrado, si ya se hizo.
     */
    private BorradoDatosDto borradoDatos(Competicion c) {
        Instant ahora = reloj.instant();
        LocalDate ultimoDia = c.getEstado() == EstadoCompeticion.FINALIZADA
                ? PlazoBorrado.ultimoDia(c.getFechaFin()) : null;
        LocalDate diaBorrado = c.getFechaBorradoDatos() == null
                ? null : PlazoBorrado.diaEnMadrid(c.getFechaBorradoDatos());
        return new BorradoDatosDto(ultimoDia, diaBorrado,
                PlazoBorrado.atrasado(c.getEstado(), c.getFechaFin(), c.getFechaBorradoDatos(), ahora),
                PlazoBorrado.sinFinalizar(c.getEstado(), c.getFechaEvento(), ahora));
    }

    /**
     * Spec 011, RF2, D59, P10. Solo en FINALIZADA hay plazo (spec 010, D34): caducaEn es el primer
     * instante que ya no vale y ultimoDia, el día de Madrid anterior (el "DD/MM/AAAA" de D59). Con
     * fecha_fin vacía (dato anómalo, D57 de la 010) la dirección ya está caducada y no hay fecha.
     */
    private LigazonPublicaDto ligazonPublica(Competicion c) {
        Instant caducaEn = null;
        LocalDate ultimoDia = null;
        if (c.getEstado() == EstadoCompeticion.FINALIZADA && c.getFechaFin() != null) {
            caducaEn = PlazoLectura.cierre(c.getFechaFin());
            ultimoDia = PlazoBorrado.ultimoDia(c.getFechaFin());
        }
        boolean caducada = c.getEstado() == EstadoCompeticion.FINALIZADA
                && !PlazoLectura.vigente(c.getEstado(), c.getFechaFin(), reloj.instant());
        return new LigazonPublicaDto(c.getCodigoPublico(), caducaEn, ultimoDia, caducada);
    }
}
