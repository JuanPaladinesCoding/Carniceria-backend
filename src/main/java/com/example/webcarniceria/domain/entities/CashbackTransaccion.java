package com.example.webcarniceria.domain.entities;

import com.example.webcarniceria.domain.enums.TipoCashback;
import jakarta.persistence.*;
import jakarta.validation.constraints.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Libro contable inmutable de cada movimiento de cashback de un usuario.
 *
 * Diseño de doble registro:
 * - Usuario.saldoCashback  → balance corriente (lectura rápida en el checkout)
 * - Esta tabla             → historial auditaable (reconstrucción exacta del balance)
 *
 * Regla de integridad: la suma de todos los registros GANADO
 * menos la suma de REDIMIDO más/menos AJUSTE_ADMIN debe ser
 * siempre igual a Usuario.saldoCashback. PedidoService garantiza esto
 * actualizando ambos en la misma transacción @Transactional.
 *
 * INMUTABILIDAD: ningún campo es updatable=true. Los registros de cashback
 * nunca se modifican — si hay un error, se corrige con un nuevo AJUSTE_ADMIN.
 */
@Entity
@Table(name = "cashback_transacciones", indexes = {
        // Historial de cashback de un usuario (vista del cliente)
        @Index(name = "idx_cashback_usuario", columnList = "usuario_id"),
        // Trazabilidad por pedido (¿qué cashback generó/usó este pedido?)
        @Index(name = "idx_cashback_pedido", columnList = "pedido_id"),
        // Reportes por fecha (cashback emitido en el mes)
        @Index(name = "idx_cashback_fecha", columnList = "fecha")
})
@Data
@NoArgsConstructor
@AllArgsConstructor
public class CashbackTransaccion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /**
     * Usuario cuyo saldo se ve afectado por esta transacción.
     */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "usuario_id", nullable = false, updatable = false)
    private Usuario usuario;

    /**
     * Pedido que originó la transacción.
     * Null para ajustes manuales del ADMIN sin pedido asociado.
     */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "pedido_id", nullable = true, updatable = false)
    private Pedido pedido;

    /**
     * Tipo de movimiento. Determina si el monto suma (GANADO) o resta (REDIMIDO)
     * del saldo del usuario. AJUSTE_ADMIN puede hacer ambas cosas según contexto.
     */
    @Enumerated(EnumType.STRING)
    @Column(name = "tipo", nullable = false, updatable = false, length = 15)
    private TipoCashback tipo;

    /**
     * Valor absoluto del movimiento. Siempre positivo.
     * El tipo determina si se suma o resta al saldo — nunca usar negativos aquí.
     * Para GANADO: totalReal × 0.01 (1%).
     * Para REDIMIDO: exactamente lo descontado en el pedido.
     */
    @NotNull(message = "El monto del cashback no puede ser nulo")
    @DecimalMin(value = "0.01", message = "El monto debe ser mayor a cero")
    @Digits(integer = 8, fraction = 2)
    @Column(name = "monto", nullable = false, updatable = false, precision = 10, scale = 2)
    private BigDecimal monto;

    /**
     * Descripción legible del movimiento para mostrar al cliente en su historial.
     * Ej: "1% por pedido PED-20250610-0042 — $45.30"
     *     "Cashback aplicado en pedido PED-20250611-0010"
     *     "Ajuste manual por error en cobro — Admin"
     * Obligatorio para AJUSTE_ADMIN, opcional para los demás tipos.
     */
    @Size(max = 300)
    @Column(name = "descripcion", updatable = false, length = 300)
    private String descripcion;

    /**
     * Timestamp inmutable del momento del movimiento.
     * updatable = false garantizado también por @PrePersist.
     */
    @Column(name = "fecha", nullable = false, updatable = false)
    private LocalDateTime fecha;

    @PrePersist
    protected void antesDeInsertar() {
        this.fecha = LocalDateTime.now();
    }
}