package com.example.webcarniceria.domain.enums;

/**
 * Categoría de notificación para enrutar el mensaje al canal correcto
 * en el frontend (toast de pedido, alerta de stock, badge de cashback).
 */
public enum TipoNotificacion {

    /** El estado del pedido cambió (PREPARANDO, EN_CAMINO, ENTREGADO, etc.).
     *  referenciaId = UUID del pedido. Dirigida al cliente y al admin. */
    PEDIDO_ACTUALIZADO,

    /** El stock de un producto bajó por debajo de su stockMinimo.
     *  referenciaId = UUID del producto. Dirigida solo al ADMIN. */
    STOCK_BAJO,

    /** El cliente ganó o usó saldo de cashback.
     *  referenciaId = id de la transacción de cashback. Dirigida al cliente. */
    CASHBACK_ACTUALIZADO
}