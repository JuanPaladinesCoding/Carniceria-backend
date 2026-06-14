package com.example.webcarniceria.domain.entities;

import com.example.webcarniceria.domain.enums.TipoNotificacion;
import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * Persiste cada alerta generada por el sistema para garantizar que
 * el usuario la reciba aunque esté desconectado en el momento.
 *
 * Flujo de entrega:
 * 1. NotificacionService crea y persiste el registro (leido = false).
 * 2. Si el usuario tiene una conexión SSE activa, el mensaje se envía en tiempo real.
 * 3. Al reconectarse, el cliente consulta sus notificaciones no leídas vía REST.
 * 4. Al abrir la notificación, el frontend llama al endpoint que setea leido = true.
 *
 * Esto garantiza zero-loss de notificaciones independientemente del estado de conexión.
 */
@Entity
@Table(name = "notificaciones", indexes = {
        // Consulta más frecuente: notificaciones no leídas de un usuario
        @Index(name = "idx_notif_usuario_leido", columnList = "usuario_id, leido"),
        // Limpieza periódica de notificaciones antiguas leídas
        @Index(name = "idx_notif_fecha", columnList = "fecha")
})
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Notificacion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /**
     * Usuario destinatario.
     * LAZY: al procesar una notificación no siempre se necesita el objeto Usuario completo.
     */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "usuario_id", nullable = false)
    private Usuario usuario;

    /**
     * Categoría de la notificación. El frontend usa este campo para:
     * - decidir el ícono y color del toast
     * - enrutar al usuario a la pantalla correcta al hacer clic
     */
    @Enumerated(EnumType.STRING)
    @Column(name = "tipo", nullable = false, length = 25)
    private TipoNotificacion tipo;

    /**
     * Texto visible para el usuario.
     * Ej: "Tu pedido PED-20250610-0042 ya está en camino 🚚"
     *     "Stock bajo: Lomo de res tiene solo 1.200 kg disponibles"
     *     "Ganaste $0.45 de cashback por tu última compra"
     */
    @NotBlank(message = "El mensaje de la notificación no puede estar vacío")
    @Size(max = 500)
    @Column(name = "mensaje", nullable = false, length = 500)
    private String mensaje;

    /**
     * ID del objeto relacionado (UUID de pedido o producto, id de cashback).
     * Permite al frontend construir el enlace de navegación sin una segunda consulta.
     * Null para notificaciones genéricas del sistema sin entidad asociada.
     */
    @Size(max = 36)
    @Column(name = "referencia_id", length = 36)
    private String referenciaId;

    /**
     * false = notificación pendiente de leer (aparece en el badge del frontend).
     * true  = el usuario ya la vio. No se elimina; se conserva para historial.
     */
    @Column(name = "leido", nullable = false)
    private boolean leido = false;

    @Column(name = "fecha", nullable = false, updatable = false)
    private LocalDateTime fecha;

    @PrePersist
    protected void antesDeInsertar() {
        this.fecha = LocalDateTime.now();
    }
}