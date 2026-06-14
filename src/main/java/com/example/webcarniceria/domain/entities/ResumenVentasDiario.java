package com.example.webcarniceria.domain.entities;

import jakarta.persistence.*;
import jakarta.validation.constraints.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Caché precalculada de métricas de ventas por día.
 *
 * Por qué existe esta tabla:
 * Si el admin consulta "ventas del último trimestre", sin esta tabla el sistema
 * haría un GROUP BY + SUM sobre potencialmente miles de pedidos y decenas de miles
 * de detalles en tiempo real — inaceptable para un dashboard responsivo.
 *
 * Estrategia de actualización:
 * PedidoService actualiza (o crea) el registro del día cada vez que un pedido
 * pasa al estado ENTREGADO. Es una operación de escritura poco frecuente que
 * hace que todas las lecturas del dashboard sean O(1).
 *
 * Las consultas de rango (semanal, mensual, trimestral) se resuelven con
 * SELECT SUM(...) WHERE fecha BETWEEN x AND y — muy rápido con el índice en fecha.
 */
@Entity
@Table(name = "resumen_ventas_diario", indexes = {
        // Las consultas de rango de fechas son el uso principal de esta tabla
        @Index(name = "idx_resumen_fecha", columnList = "fecha", unique = true)
})
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ResumenVentasDiario {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /**
     * Fecha del día que representa este resumen. Constraint UNIQUE:
     * solo puede existir un resumen por día (se actualiza, no se duplica).
     */
    @NotNull(message = "La fecha del resumen no puede ser nula")
    @Column(name = "fecha", nullable = false, unique = true)
    private LocalDate fecha;

    /**
     * Cantidad de pedidos que llegaron a estado ENTREGADO en este día.
     */
    @NotNull
    @Min(value = 0)
    @Column(name = "total_pedidos_entregados", nullable = false)
    private Integer totalPedidosEntregados = 0;

    /**
     * Cantidad de pedidos que llegaron a estado CANCELADO en este día.
     * Útil para calcular tasa de cancelación y detectar problemas operativos.
     */
    @NotNull
    @Min(value = 0)
    @Column(name = "total_pedidos_cancelados", nullable = false)
    private Integer totalPedidosCancelados = 0;

    /**
     * Suma de totalReal de todos los pedidos ENTREGADOS del día.
     * Es el ingreso bruto antes de descontar costos de productos y cashback.
     */
    @NotNull
    @DecimalMin(value = "0.00")
    @Digits(integer = 12, fraction = 2)
    @Column(name = "total_ingresos", nullable = false, precision = 14, scale = 2)
    private BigDecimal totalIngresos = BigDecimal.ZERO;

    /**
     * Suma del costo de los productos vendidos (precioCosto × cantidad).
     * Calculado desde detalles_pedido × productos al momento de la entrega.
     * Permite calcular ganancia bruta = totalIngresos - totalCosto.
     */
    @NotNull
    @DecimalMin(value = "0.00")
    @Digits(integer = 12, fraction = 2)
    @Column(name = "total_costo", nullable = false, precision = 14, scale = 2)
    private BigDecimal totalCosto = BigDecimal.ZERO;

    /**
     * totalIngresos - totalCosto. Se persiste para evitar recalcular en cada query
     * del dashboard. PedidoService lo actualiza junto con los otros campos.
     */
    @NotNull
    @DecimalMin(value = "0.00")
    @Digits(integer = 12, fraction = 2)
    @Column(name = "ganancia_bruta", nullable = false, precision = 14, scale = 2)
    private BigDecimal gananciaBruta = BigDecimal.ZERO;

    /**
     * Total de cashback emitido (acreditado a clientes) en el día.
     * Permite al admin ver el costo real del programa de fidelización.
     * ganancia_neta_aprox = gananciaBruta - cashbackEmitido - costos_operativos
     */
    @NotNull
    @DecimalMin(value = "0.00")
    @Digits(integer = 10, fraction = 2)
    @Column(name = "cashback_emitido", nullable = false, precision = 12, scale = 2)
    private BigDecimal cashbackEmitido = BigDecimal.ZERO;

    /**
     * Total de cashback redimido (usado como pago) por clientes en el día.
     * Junto con cashbackEmitido permite ver el saldo neto del programa.
     */
    @NotNull
    @DecimalMin(value = "0.00")
    @Digits(integer = 10, fraction = 2)
    @Column(name = "cashback_redimido", nullable = false, precision = 12, scale = 2)
    private BigDecimal cashbackRedimido = BigDecimal.ZERO;
}