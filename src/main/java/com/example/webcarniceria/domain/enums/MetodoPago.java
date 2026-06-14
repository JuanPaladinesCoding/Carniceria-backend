package com.example.webcarniceria.domain.enums;

/**
 * Método de pago utilizado para liquidar un pedido.
 * MIXTO permite combinar saldo de cashback + tarjeta en un mismo pedido.
 */
public enum MetodoPago {

    /** Pago 100% con tarjeta de crédito o débito a través de Payphone. */
    TARJETA,

    /** Pago en efectivo contra entrega. El cliente confirma el pedido y
     *  coordina la entrega por WhatsApp. */
    EFECTIVO,

    /** Pago por transferencia bancaria. El cliente transfiere a la cuenta
     *  de la carnicería y envía el comprobante por WhatsApp. */
    TRANSFERENCIA,

    /** Pago 100% con saldo de cashback acumulado. Solo disponible si el
     *  saldo es suficiente para cubrir el totalReal del pedido. */
    CASHBACK,

    /** Parte del total se cubre con cashback y el resto con tarjeta.
     *  cashbackUtilizado indica cuánto se descontó del saldo. */
    MIXTO
}