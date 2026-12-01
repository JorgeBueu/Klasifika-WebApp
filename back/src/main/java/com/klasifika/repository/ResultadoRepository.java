package com.klasifika.repository;

import com.klasifika.entity.Resultado;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ResultadoRepository extends JpaRepository<Resultado, Long> {

    /** ¿Figura el usuario como autor de algún resultado, en cualquier competición? (RF4) */
    boolean existsByRegistradoPorId(Long usuarioId);

    /** El único resultado de un participante en una prueba (restricción única de la base de datos). */
    Optional<Resultado> findByParticipanteIdAndPruebaId(Long participanteId, Long pruebaId);

    /** Todos los resultados de los integrantes de un equipo, con su nivel y su prueba ya cargados (D4). */
    @Query("select r from Resultado r join fetch r.puntuacion join fetch r.prueba "
            + "where r.participante.equipo.id = :equipoId")
    List<Resultado> deEquipo(@Param("equipoId") Long equipoId);

    /** Los resultados de una prueba de los integrantes de un equipo (pantalla de registro de una prueba). */
    @Query("select r from Resultado r join fetch r.puntuacion "
            + "where r.prueba.id = :pruebaId and r.participante.equipo.id = :equipoId")
    List<Resultado> dePruebaYEquipo(@Param("pruebaId") Long pruebaId, @Param("equipoId") Long equipoId);

    /**
     * Puntos de cada equipo de la competición, sumados en la base de datos desde PUNTUACION (nada se
     * guarda, RF12 de la 005). Los equipos sin ningún resultado no aparecen: valen 0 (spec 009, RF1).
     */
    @Query("select new com.klasifika.repository.PuntosEquipo(p.equipo.id, sum(pu.puntos)) "
            + "from Resultado r join r.participante p join r.puntuacion pu "
            + "where p.equipo.competicion.id = :compId group by p.equipo.id")
    List<PuntosEquipo> sumarPorEquipo(@Param("compId") Long compId);

    /** Recuento del diálogo de "Eliminar" de una persona (RF35). */
    long countByParticipanteId(Long participanteId);

    /** Recuento del diálogo de "Eliminar" de un equipo (RF35). */
    @Query("select count(r) from Resultado r where r.participante.equipo.id = :equipoId")
    long contarDeEquipo(@Param("equipoId") Long equipoId);

    /** Baja de un participante (RF35): sus resultados se borran antes que él, en la misma transacción. */
    @Modifying(flushAutomatically = true)
    @Query("delete from Resultado r where r.participante.id = :participanteId")
    int borrarDeParticipante(@Param("participanteId") Long participanteId);

    /** Baja de un equipo (RF35): los resultados de todos sus integrantes, antes de borrar a los integrantes. */
    @Modifying(flushAutomatically = true)
    @Query("delete from Resultado r where r.participante.id in "
            + "(select p.id from Participante p where p.equipo.id = :equipoId)")
    int borrarDeEquipo(@Param("equipoId") Long equipoId);

    /** Eliminación de la competición (RF34): antes que las pruebas, los niveles y los participantes. */
    @Modifying(flushAutomatically = true)
    @Query("delete from Resultado r where r.prueba.id in "
            + "(select p.id from Prueba p where p.competicion.id = :compId)")
    int borrarDeCompeticion(@Param("compId") Long compId);
}
