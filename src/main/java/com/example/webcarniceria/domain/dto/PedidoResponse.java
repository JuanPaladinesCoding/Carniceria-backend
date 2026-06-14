package com.example.webcarniceria.domain.dto;

import com.example.webcarniceria.domain.enums.EstadoPago;
import com.example.webcarniceria.domain.enums.EstadoPedido;
import com.example.webcarniceria.domain.enums.MetodoPago;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * DTO de respuesta para un pedido completo.
 *
 * Esta es la representación pública de un pedido que viaja al frontend. Diseñado
 * con tres objetivos profesionales:
 *
 * 1. SEGURIDAD: expone solo lo necesario. NO incluye la clave de idempotencia
 *    (dato interno), ni el objeto Usuario completo (solo su id y nombre), ni
 *    referencias bidireccionales internas.
 *
 * 2. ESTABILIDAD: el contrato con el frontend no depende de la estructura
 *    interna de las entidades JPA. Se puede refactorizar la base de datos sin
 *    romper el frontend.
 *
 * 3. SIN LAZY LOADING: al construirse DENTRO de la transacción (en el mapper),
 *    todas las relaciones se leen mientras la sesión de Hibernate está abierta.
 *    El DTO resultante es un objeto plano sin proxies, que Jackson serializa
 *    sin riesgo de LazyInitializationException.
 *
 * Los campos de zona de envío se aplanan (zonaEnvioId, zonaEnvioNombre) para
 * evitar anidar otra entidad y simplificar el consumo en el frontend.
 */
public record PedidoResponse(
        UUID id,
        String codigoPedido,

        // Datos del cliente (válidos tanto para registrados como para invitados)
        UUID usuarioId,
        String nombreCliente,
        String telefonoCliente,
        String direccionEntrega,

        // Zona de envío aplanada (puede ser null para retiro en tienda)
        Long zonaEnvioId,
        String zonaEnvioNombre,
        BigDecimal costoEnvio,

        // Totales y cashback
        BigDecimal totalEstimado,
        BigDecimal totalReal,
        BigDecimal cashbackUtilizado,
        BigDecimal cashbackGenerado,

        // Pago
        MetodoPago metodoPago,
        EstadoPago estadoPago,
        String referenciaPagoPayphone,

        // Estado y tiempos
        EstadoPedido estadoPedido,
        LocalDateTime fechaCreacion,
        String bloqueHorarioEntrega,

        // Líneas del pedido
        List<DetallePedidoResponse> detalles
) {
}