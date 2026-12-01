package com.klasifika.repository;

import com.klasifika.entity.Participante;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ParticipanteRepository extends JpaRepository<Participante, Long> {

    /** Todos los participantes de la competición, en orden de entrada (D14). */
    List<Participante> findByEquipoCompeticionIdOrderByFechaAltaAscIdAsc(Long competicionId);

    List<Participante> findByEquipoIdOrderByFechaAltaAscIdAsc(Long equipoId);

    long countByEquipoId(Long equipoId);

    Optional<Participante> findByIdAndEquipoId(Long id, Long equipoId);

    /** Un participante de esa competición (de cualquier equipo); de otra competición es "no encontrado". */
    Optional<Participante> findByIdAndEquipoCompeticionId(Long id, Long competicionId);

    /**
     * Buscador de resultados (RF25, RF32): los participantes de los equipos de la competición cuyo
     * nombre, o el de alguno de sus integrantes, contiene el patrón (ya en minúsculas y con los
     * comodines escapados con "!"). Parte de PARTICIPANTE, así que un equipo sin nadie dentro nunca
     * sale (RF15). Salen todos los integrantes del equipo que coincide, no solo el que coincide.
     */
    @Query("""
            select p from Participante p join fetch p.equipo e join fetch e.categoria
            where e.competicion.id = :compId
              and (lower(e.nombre) like :patron escape '!'
                   or exists (select 1 from Participante q
                              where q.equipo.id = e.id and lower(q.nombre) like :patron escape '!'))
            order by e.nombre, e.id, p.fechaAlta, p.id
            """)
    List<Participante> buscarEnCompeticion(@Param("compId") Long compId, @Param("patron") String patron);

    /** Para el filtro de seguridad: busca la sesión por el resumen SHA-256 de su token. */
    @Query("""
            select new com.klasifika.repository.SesionEncontrada(p.id, e.id, c.id, c.estado, c.fechaFin)
            from Participante p join p.equipo e join e.competicion c
            where p.hashTokenSesion = :hash
            """)
    Optional<SesionEncontrada> buscarSesion(@Param("hash") String hash);

    /** Nombre duplicado en el equipo; excluirId puede ser null (al crear). */
    @Query("""
            select count(p) > 0 from Participante p
            where p.equipo.id = :equipoId
              and lower(trim(p.nombre)) = lower(:nombre)
              and (:excluirId is null or p.id <> :excluirId)
            """)
    boolean existsNombreEnEquipo(@Param("equipoId") Long equipoId, @Param("nombre") String nombre,
                                 @Param("excluirId") Long excluirId);

    /** Baja de un equipo: sus participantes se borran antes, sin ON DELETE CASCADE (D13). */
    @Modifying
    @Query("delete from Participante p where p.equipo.id = :equipoId")
    int borrarDelEquipo(@Param("equipoId") Long equipoId);

    /** Eliminación de la competición (D5): primero los participantes de todos sus equipos. */
    @Modifying(flushAutomatically = true)
    @Query("delete from Participante p where p.equipo.id in "
            + "(select e.id from Equipo e where e.competicion.id = :compId)")
    int borrarDeCompeticion(@Param("compId") Long compId);

    /** Participantes por competición de la organización, para las cifras de la lista (D6). */
    @Query("select new com.klasifika.repository.Recuento(e.competicion.id, count(p)) "
            + "from Participante p join p.equipo e "
            + "where e.competicion.organizacion.id = :orgId group by e.competicion.id")
    List<Recuento> contarPorCompeticion(@Param("orgId") Long orgId);
}
