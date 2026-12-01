package com.klasifika.repository;

import com.klasifika.entity.Categoria;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CategoriaRepository extends JpaRepository<Categoria, Long> {

    List<Categoria> findByCompeticionIdOrderByIdAsc(Long competicionId);

    Optional<Categoria> findByIdAndCompeticionId(Long id, Long competicionId);

    long countByCompeticionId(Long competicionId);

    /** Nombre duplicado en la competición; excluirId puede ser null (al crear). */
    @Query("""
            select count(c) > 0 from Categoria c
            where c.competicion.id = :compId
              and lower(trim(c.nombre)) = lower(:nombre)
              and (:excluirId is null or c.id <> :excluirId)
            """)
    boolean existsNombreEnCompeticion(@Param("compId") Long compId, @Param("nombre") String nombre,
                                      @Param("excluirId") Long excluirId);

    /** Eliminación de la competición (spec 003, D5): borrado en bloque, sin ON DELETE CASCADE. */
    @Modifying(flushAutomatically = true)
    @Query("delete from Categoria c where c.competicion.id = :compId")
    int borrarDeCompeticion(@Param("compId") Long compId);
}
