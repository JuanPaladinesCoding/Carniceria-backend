package com.example.webcarniceria.domain.enums;

/**
 * Representa el ciclo de vida completo de un pedido en el sistema.
 *
 * Flujo nominal:
 * RECIBIDO → PENDIENTE_PESAJE → PREPARANDO → LISTO_PARA_ENVIO → EN_CAMINO → ENTREGADO
 *
 * Flujos de cancelación (desde cualquier estado antes de EN_CAMINO):
 * cualquier estado → CANCELADO
 *
 * Este enum es crítico para la lógica de negocio: los estados determinan
 * qué operaciones están permitidas (ej: no se puede modificar un pedido EN_CAMINO).
 */
public enum EstadoPedido {

    /**
     * El pedido fue registrado en el sistema y espera confirmación interna.
     * Estado inicial al crear un pedido.
     */
    RECIBIDO,

    /**
     * El pedido fue confirmado y espera que el carnicero pese los productos.
     * En este estado se puede ajustar la cantidad real vs. la estimada.
     */
    PENDIENTE_PESAJE,

    /**
     * Los productos están siendo cortados y preparados.
     * El totalReal se calcula y confirma en esta transición.
     */
    PREPARANDO,

    /**
     * El pedido está empacado y listo para ser recogido o enviado.
     */
    LISTO_PARA_ENVIO,

    /**
     * El pedido fue entregado al repartidor y está en ruta hacia el cliente.
     * A partir de este estado NO se permiten modificaciones al pedido.
     */
    EN_CAMINO,

    /**
     * El pedido llegó exitosamente al cliente. Estado terminal positivo.
     */
    ENTREGADO,

    /**
     * El pedido fue anulado. Estado terminal negativo.
     * El stock reservado debe ser liberado al transicionar a este estado.
     */
    CANCELADO
}