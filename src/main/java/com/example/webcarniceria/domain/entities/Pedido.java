package com.example.webcarniceria.domain.entities;

import com.example.webcarniceria.domain.enums.EstadoPago;
import com.example.webcarniceria.domain.enums.EstadoPedido;
import com.example.webcarniceria.domain.enums.MetodoPago;
import jakarta.persistence.*;
import jakarta.validation.constraints.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Representa una orden de compra completa desde que el cliente la crea
 * hasta que es entregada o cancelada.
 *
 * Característica clave del negocio cárnico: el sistema maneja DOS totales:
 * - totalEstimado: calculado con el peso solicitado por el cliente al crear el pedido.
 * - totalReal: calculado DESPUÉS del pesaje físico por el carnicero. Este es el
 *   monto definitivo que se cobra. La diferencia entre ambos es esperada y normal.
 *
 * El campo usuarioId es nullable para soportar pedidos de clientes invitados
 * (guest checkout) que no requieren registro previo, según el SRS.
 */
@Entity
@Table(name = "pedidos", indexes = {
        // Búsqueda por código de pedido: uso frecuente en atención al cliente
        @Index(name = "idx_pedido_codigo", columnList = "codigo_pedido", unique = true),
        // Filtro por estado: consulta más frecuente en el panel de admin
        @Index(name = "idx_pedido_estado", columnList = "estado_pedido"),
        // Historial de pedidos de un usuario registrado
        @Index(name = "idx_pedido_usuario", columnList = "usuario_id")
})
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Pedido {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", updatable = false, nullable = false, columnDefinition = "UUID")
    private UUID id;

    /**
     * FK al usuario registrado que realizó el pedido.
     * Nullable para soportar guest checkout (clientes sin cuenta).
     * Si es null, los datos de contacto se leen de nombreCliente/telefonoCliente.
     */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "usuario_id", nullable = true)
    private Usuario usuario;

    /**
     * Código legible para referencias en atención al cliente y WhatsApp.
     * Formato sugerido por el servicio: "PED-YYYYMMDD-XXXX" (ej: PED-20250610-0042).
     * No se expone el UUID al cliente para simplificar la comunicación.
     */
    @NotBlank(message = "El código de pedido no puede estar vacío")
    @Size(max = 30, message = "El código de pedido no puede superar los 30 caracteres")
    @Column(name = "codigo_pedido", nullable = false, unique = true, length = 30)
    private String codigoPedido;

    /**
     * Datos de contacto del cliente. Obligatorios siempre, incluso para usuarios
     * registrados, ya que el usuario puede pedir para otra persona o dirección.
     */
    @NotBlank(message = "El nombre del cliente no puede estar vacío")
    @Size(max = 200, message = "El nombre del cliente no puede superar los 200 caracteres")
    @Column(name = "nombre_cliente", nullable = false, length = 200)
    private String nombreCliente;

    @NotBlank(message = "El teléfono del cliente no puede estar vacío")
    @Size(max = 20)
    @Column(name = "telefono_cliente", nullable = false, length = 20)
    private String telefonoCliente;

    @Size(max = 500, message = "La dirección no puede superar los 500 caracteres")
    @Column(name = "direccion_entrega", length = 500)
    private String direccionEntrega;

    /**
     * Zona de envío asignada al pedido. Determina el costoEnvio aplicado.
     * Nullable para pedidos de retiro en tienda (sin envío a domicilio).
     */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "zona_envio_id", nullable = true)
    private ZonaEnvio zonaEnvio;

    /**
     * Costo de envío aplicado en el momento del pedido.
     * Se copia desde ZonaEnvio.costoBase al crear el pedido para que
     * cambios futuros en las tarifas de zona no afecten pedidos históricos.
     * Inmutabilidad financiera: mismo principio que precioUnitarioMomentoCompra.
     */
    @NotNull(message = "El costo de envío no puede ser nulo")
    @DecimalMin(value = "0.00", message = "El costo de envío no puede ser negativo")
    @Digits(integer = 8, fraction = 2)
    @Column(name = "costo_envio", nullable = false, precision = 10, scale = 2)
    private BigDecimal costoEnvio = BigDecimal.ZERO;

    /**
     * Total calculado con los pesos ESTIMADOS por el cliente al crear el pedido.
     * Valor informativo: se muestra al cliente como "precio aproximado" hasta
     * que el carnicero pese los productos reales y confirme el totalReal.
     */
    @NotNull(message = "El total estimado no puede ser nulo")
    @DecimalMin(value = "0.00", message = "El total estimado no puede ser negativo")
    @Digits(integer = 10, fraction = 2)
    @Column(name = "total_estimado", nullable = false, precision = 12, scale = 2)
    private BigDecimal totalEstimado;

    /**
     * Total definitivo calculado con los pesos REALES tras el pesaje físico.
     * Null hasta que el carnicero complete el estado PENDIENTE_PESAJE.
     * Este es el monto que se cobra al cliente. Puede diferir del estimado
     * porque las carnes no siempre pesan exactamente lo solicitado.
     */
    @DecimalMin(value = "0.00", message = "El total real no puede ser negativo")
    @Digits(integer = 10, fraction = 2)
    @Column(name = "total_real", precision = 12, scale = 2)
    private BigDecimal totalReal;

    /**
     * Saldo de cashback descontado del total en este pedido.
     * 0.00 si el método de pago es TARJETA puro.
     * Inmutable una vez confirmado el pedido — mismo principio que precioUnitarioMomentoCompra.
     */
    @NotNull
    @DecimalMin(value = "0.00", message = "El cashback utilizado no puede ser negativo")
    @Digits(integer = 8, fraction = 2)
    @Column(name = "cashback_utilizado", nullable = false, precision = 10, scale = 2)
    private BigDecimal cashbackUtilizado = BigDecimal.ZERO;

    /**
     * Cashback que ganará el cliente cuando este pedido sea ENTREGADO.
     * Se calcula al confirmar: totalReal × 1% (TASA_CASHBACK en PedidoService).
     * Null hasta que totalReal sea confirmado tras el pesaje.
     */
    @DecimalMin(value = "0.00", message = "El cashback generado no puede ser negativo")
    @Digits(integer = 8, fraction = 2)
    @Column(name = "cashback_generado", precision = 10, scale = 2)
    private BigDecimal cashbackGenerado;

    /**
     * Método con el que el cliente pagó o va a pagar este pedido.
     * Nullable hasta que el cliente complete el checkout.
     */
    @Enumerated(EnumType.STRING)
    @Column(name = "metodo_pago", length = 20)
    private MetodoPago metodoPago;

    /**
     * ID de transacción devuelto por Payphone al aprobar el cobro.
     * Se usa para procesar reembolsos y para trazabilidad financiera.
     * Null para pedidos pagados 100% con cashback (sin cargo a Payphone).
     */
    @Size(max = 100)
    @Column(name = "referencia_pago_payphone", length = 100)
    private String referenciaPagoPayphone;

    /**
     * Estado actual del proceso de cobro, independiente del estado del pedido.
     * Un pedido puede estar EN_CAMINO con pago APROBADO, o CANCELADO con pago REEMBOLSADO.
     */
    @Enumerated(EnumType.STRING)
    @Column(name = "estado_pago", length = 15)
    private EstadoPago estadoPago = EstadoPago.PENDIENTE;

    /**
     * Estado actual del pedido en su ciclo de vida.
     * Las transiciones válidas entre estados son responsabilidad de PedidoService.
     * Se almacena como STRING para legibilidad en auditorías y reportes SQL directos.
     */
    @Enumerated(EnumType.STRING)
    @Column(name = "estado_pedido", nullable = false, length = 20)
    private EstadoPedido estadoPedido = EstadoPedido.RECIBIDO;

    /**
     * Timestamp de creación inmutable del pedido.
     * updatable = false garantiza que JPA nunca lo sobreescriba en un UPDATE.
     */
    @Column(name = "fecha_creacion", nullable = false, updatable = false)
    private LocalDateTime fechaCreacion;

    /**
     * Bloque horario de entrega preferido por el cliente.
     * Ej: "Mañana 09:00-12:00", "Tarde 14:00-18:00".
     * Campo libre para mayor flexibilidad operativa.
     */
    @Size(max = 100)
    @Column(name = "bloque_horario_entrega", length = 100)
    private String bloqueHorarioEntrega;

    /**
     * Clave de idempotencia única por intento de compra. La genera el
     * frontend al abrir el checkout y la envía en el header Idempotency-Key.
     * Si llega un segundo pedido con la misma clave (doble clic, reintento de
     * red), el servicio reconoce que ya existe y devuelve el pedido original
     * en vez de crear un duplicado. El índice único uq_pedidos_idempotency_key
     * en la BD es la red de seguridad final contra duplicados concurrentes.
     * Nullable porque los pedidos históricos no la tienen.
     */
    @Size(max = 80)
    @Column(name = "idempotency_key", length = 80, unique = true)
    private String idempotencyKey;

    /**
     * Relación con los ítems del pedido.
     * CASCADE ALL: los detalles no existen sin su pedido padre.
     * orphanRemoval: si un detalle se elimina de la lista, se borra de la BD.
     * LAZY: los detalles se cargan explícitamente solo cuando se necesiten.
     */
    @OneToMany(mappedBy = "pedido", cascade = CascadeType.ALL,
            orphanRemoval = true, fetch = FetchType.LAZY)
    private List<DetallePedido> detalles = new ArrayList<>();

    @PrePersist
    protected void antesDeInsertar() {
        this.fechaCreacion = LocalDateTime.now();
    }
}