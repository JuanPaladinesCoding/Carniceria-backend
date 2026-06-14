package com.example.webcarniceria.repositories;

import com.example.webcarniceria.domain.entities.Rol;
import com.example.webcarniceria.domain.enums.NombreRol;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/**
 * Acceso a datos de roles de seguridad.
 * Uso principal: asignar el rol ROLE_CUSTOMER al registrar un nuevo usuario,
 * y cargar roles en el UserDetailsService de Spring Security.
 */
@Repository
public interface RolRepository extends JpaRepository<Rol, Long> {

    /** Lookup por nombre de rol — usado en registro de usuario y seeders. */
    Optional<Rol> findByNombre(NombreRol nombre);
}