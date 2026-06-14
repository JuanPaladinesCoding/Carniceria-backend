package com.example.webcarniceria.repositories;

import com.example.webcarniceria.domain.entities.Notificacion;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.UUID;

/**
 * Acceso a datos de notificaciones del sistema.
 * Las queries de no leídas son las más frecuentes: se consultan
 * al conectarse por SSE y al cargar el badge del header.
 */
@Repository
public interface NotificacionRepository extends JpaRepository<Notificacion, Long> {

    /** Notificaciones no leídas de un usuario — alimenta el badge del header. */
    Page<Notificacion> findByUsuarioIdAndLeidoFalseOrderByFechaDesc(
            UUID usuarioId, Pageable pageable);

    /** Conteo de no leídas para el número del badge sin cargar los objetos. */
    long countByUsuarioIdAndLeidoFalse(UUID usuarioId);

    /** Historial completo (leídas y no leídas) para la pantalla de notificaciones. */
    Page<Notificacion> findByUsuarioIdOrderByFechaDesc(UUID usuarioId, Pageable pageable);

    /** Marcar todas las notificaciones de un usuario como leídas de una vez.
     *  UPDATE masivo más eficiente que cargar y actualizar una por una. */
    @Modifying
    @Query("UPDATE Notificacion n SET n.leido = true WHERE n.usuario.id = :usuarioId AND n.leido = false")
    void marcarTodasComoLeidas(@Param("usuarioId") UUID usuarioId);
}