package com.example.webcarniceria.domain.enums;

/**
 * Estado del proceso de cobro asociado a un pedido.
 * Es independiente de EstadoPedido: un pedido puede estar PREPARANDO
 * mientras el pago ya está APROBADO, o ENTREGADO con pago REEMBOLSADO.
 */
public enum EstadoPago {

    /** El pedido fue creado pero aún no se ha iniciado el cobro.
     *  Estado inicial para pedidos con pago contra entrega o pendientes de confirmación. */
    PENDIENTE,

    /** La transacción fue procesada exitosamente por Payphone.
     *  referenciaPago contiene el ID de transacción de Payphone para trazabilidad. */
    APROBADO,

    /** Payphone rechazó la transacción (fondos insuficientes, tarjeta inválida, etc.).
     *  El pedido queda en estado RECIBIDO hasta que el cliente reintente el pago. */
    FALLIDO,

    /** Se procesó una devolución total del cobro hacia el cliente.
     *  Se genera automáticamente cuando un pedido APROBADO es CANCELADO. */
    REEMBOLSADO
}