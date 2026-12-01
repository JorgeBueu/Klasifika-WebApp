package com.klasifika.repository;

import com.klasifika.entity.Puntuacion;
import com.klasifika.entity.TipoPrueba;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PuntuacionRepository extends JpaRepository<Puntuacion, Long> {

    List<Puntuacion> findByCompeticionIdOrderByTipoPruebaAscOrdenAsc(Long competicionId);

    List<Puntuacion> findByCompeticionIdAndTipoPrueba(Long competicionId, TipoPrueba tipoPrueba);

    /** El nivel de una competición por su clave (RF11, D7): vacío si esa competición no lo tiene. */
    Optional<Puntuacion> findByCompeticionIdAndEtiqueta(Long competicionId, String etiqueta);

    /** Eliminación de la competición (spec 003, D5): borrado en bloque, sin ON DELETE CASCADE. */
    @Modifying(flushAutomatically = true)
    @Query("delete from Puntuacion p where p.competicion.id = :compId")
    int borrarDeCompeticion(@Param("compId") Long compId);
}
