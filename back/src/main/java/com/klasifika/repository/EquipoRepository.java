package com.klasifika.repository;

import com.klasifika.entity.Equipo;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface EquipoRepository extends JpaRepository<Equipo, Long> {

    /** Equipos de la competición con su categoría ya cargada, en orden de alta (D14). */
    @Query("""
            select e from Equipo e join fetch e.categoria
            where e.competicion.id = :compId order by e.id
            """)
    List<Equipo> listarConCategoria(@Param("compId") Long compId);

    Optional<Equipo> findByIdAndCompeticionId(Long id, Long competicionId);

    /** RF14: ¿hay alguna inscripción (equipo, aunque esté vacío) en la competición? */
    boolean existsByCompeticionId(Long competicionId);

    boolean existsByCodigo(String codigo);

    /** Solo ids, para poder bloquear la competición antes de cargar nada (D6). */
    @Query("select new com.klasifika.repository.IdsEquipo(e.id, e.competicion.id) "
            + "from Equipo e where e.codigo = :codigo")
    Optional<IdsEquipo> buscarIds(@Param("codigo") String codigo);

    @Query("""
            select e from Equipo e join fetch e.categoria join fetch e.competicion c
            join fetch c.organizacion where e.codigo = :codigo
            """)
    Optional<Equipo> buscarPorCodigo(@Param("codigo") String codigo);

    /** RF24: una categoría con equipos no se puede borrar. */
    boolean existsByCategoriaId(Long categoriaId);

    /** Nombre duplicado en la competición; excluirId puede ser null (al crear). */
    @Query("""
            select count(e) > 0 from Equipo e
            where e.competicion.id = :compId
              and lower(trim(e.nombre)) = lower(:nombre)
              and (:excluirId is null or e.id <> :excluirId)
            """)
    boolean existsNombreEnCompeticion(@Param("compId") Long compId, @Param("nombre") String nombre,
                                      @Param("excluirId") Long excluirId);

    /** Eliminación de la competición (D5): se borra después de sus participantes. */
    @Modifying(flushAutomatically = true)
    @Query("delete from Equipo e where e.competicion.id = :compId")
    int borrarDeCompeticion(@Param("compId") Long compId);

    /** Equipos por competición de la organización, para las cifras de la lista (D6). Sin N+1. */
    @Query("select new com.klasifika.repository.Recuento(e.competicion.id, count(e)) "
            + "from Equipo e where e.competicion.organizacion.id = :orgId group by e.competicion.id")
    List<Recuento> contarPorCompeticion(@Param("orgId") Long orgId);
}
