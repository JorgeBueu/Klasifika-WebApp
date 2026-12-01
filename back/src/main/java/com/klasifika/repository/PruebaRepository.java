package com.klasifika.repository;

import com.klasifika.entity.Prueba;
import com.klasifika.entity.TipoPrueba;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PruebaRepository extends JpaRepository<Prueba, Long> {

    long countByCompeticionIdAndTipo(Long competicionId, TipoPrueba tipo);

    /** Una prueba de otra competición se trata como inexistente. */
    Optional<Prueba> findByIdAndCompeticionId(Long id, Long competicionId);

    /** Todas las pruebas de la competición (bloques y vías), para calcular y pintar sus pantallas. */
    List<Prueba> findByCompeticionId(Long competicionId);

    /** Las pruebas de un tipo en orden de número (las vías V1, V2... de una competición). */
    List<Prueba> findByCompeticionIdAndTipoOrderByNumeroAsc(Long competicionId, TipoPrueba tipo);

    /** Competiciones en las que el monitor tiene alguna vía, por id: el orden fijo de los bloqueos (RF7). */
    @Query("select distinct p.competicion.id from Prueba p where p.monitor.id = :monitorId"
            + " order by p.competicion.id")
    List<Long> competicionesConMonitor(@Param("monitorId") Long monitorId);

    /**
     * Las vías EN_CURSO de la organización que tiene asignadas el monitor, por competición y número
     * (RF24). Si el monitor ya no existe, sus vías quedaron sin monitor y sale vacía (RF9).
     */
    @Query("select p from Prueba p join fetch p.competicion c where p.monitor.id = :monitorId"
            + " and p.tipo = com.klasifika.entity.TipoPrueba.VIA and c.organizacion.id = :orgId"
            + " and c.estado = com.klasifika.entity.EstadoCompeticion.EN_CURSO order by c.id, p.numero")
    List<Prueba> viasDeMonitorEnCurso(@Param("monitorId") Long monitorId, @Param("orgId") Long organizacionId);

    /** Deja sin monitor todas las vías del monitor, de cualquier competición (RF4). */
    @Modifying(flushAutomatically = true)
    @Query("update Prueba p set p.monitor = null where p.monitor.id = :monitorId")
    int quitarMonitor(@Param("monitorId") Long monitorId);

    @Modifying
    void deleteByCompeticionIdAndTipoAndNumeroGreaterThan(Long competicionId, TipoPrueba tipo, int numero);

    /** Eliminación de la competición (spec 003, D5): borrado en bloque, sin ON DELETE CASCADE. */
    @Modifying(flushAutomatically = true)
    @Query("delete from Prueba p where p.competicion.id = :compId")
    int borrarDeCompeticion(@Param("compId") Long compId);
}
