package com.example.webcarniceria.domain.dto;

import com.example.webcarniceria.domain.entities.Usuario;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * DTO plano de un cliente para el panel de administración.
 *
 * Expone SOLO los datos que el panel necesita mostrar. Esto cumple tres
 * objetivos a la vez:
 *
 *  1. Evita LazyInitializationException: no incluye la colección 'roles'
 *     (lazy), que reventaba al serializar la entidad Usuario con la sesión
 *     de Hibernate ya cerrada.
 *
 *  2. Rompe la referencia circular Usuario -> roles -> Rol -> usuarios -> ...
 *     que Jackson no puede serializar.
 *
 *  3. SEGURIDAD: nunca expone contrasenaHash. La entidad Usuario lo incluía
 *     y se estaba filtrando al frontend; aquí simplemente no se copia.
 */
public record ClienteDTO(
        UUID id,
        String nombre,
        String apellido,
        String correo,
        String telefono,
        BigDecimal cashback,
        LocalDateTime fechaCreacion,
        boolean activo
) {

    /** Construye el DTO a partir de la entidad, copiando solo lo seguro. */
    public static ClienteDTO desde(Usuario u) {
        return new ClienteDTO(
                u.getId(),
                u.getNombre(),
                u.getApellido(),
                u.getCorreoElectronico(),
                u.getTelefono(),
                u.getSaldoCashback(),
                u.getFechaCreacion(),
                u.isActivo()
        );
    }
}