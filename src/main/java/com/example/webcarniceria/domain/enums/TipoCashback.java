package com.example.webcarniceria.domain.enums;

/**
 * Clasifica cada movimiento en el historial de cashback del cliente.
 * Permite reconstruir el saldo actual sumando GANADO y restando REDIMIDO,
 * con trazabilidad completa de cada operación.
 */
public enum TipoCashback {

    /** El cliente ganó cashback por completar una compra.
     *  Monto = totalReal del pedido × 1%.
     *  Se registra cuando el pedido pasa a estado ENTREGADO. */
    GANADO,

    /** El cliente usó su saldo de cashback para pagar total o parcialmente.
     *  Monto = lo descontado del total del pedido. */
    REDIMIDO,

    /** Corrección manual aplicada por el ADMIN.
     *  Puede ser positivo (acreditar) o negativo (debitar).
     *  El campo descripcion es obligatorio para este tipo. */
    AJUSTE_ADMIN
}