package com.klasifika.repository;

import com.klasifika.entity.Organizacion;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OrganizacionRepository extends JpaRepository<Organizacion, Long> {

    Optional<Organizacion> findByNombre(String nombre);
}
