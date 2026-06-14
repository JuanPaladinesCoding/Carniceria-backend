package com.example.webcarniceria.domain.entities;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import jakarta.validation.constraints.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * Configura las zonas de cobertura de entrega a domicilio.
 * El administrador define qué sectores se atienden, cuánto cuesta el envío
 * y a partir de qué monto de compra el envío es gratuito.
 *
 * Esta entidad es referenciada como FK obligatoria desde Pedido,
 * ya que cada pedido de domicilio debe pertenecer a una zona de envío válida.
 */
@Entity
@Table(name = "zonas_envio")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ZonaEnvio {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /**
     * Nombre descriptivo de la zona de cobertura.
     * Ej: "Sector Norte", "Centro", "Sur - Urdesa", "Vía a la Costa".
     */
    @NotBlank(message = "El nombre de la zona no puede estar vacío")
    @Size(max = 100, message = "El nombre no puede superar los 100 caracteres")
    @Column(name = "nombre_zona", nullable = false, length = 100)
    private String nombreZona;

    /**
     * Costo base de envío para esta zona expresado en la moneda local.
     * BigDecimal obligatorio: es un campo monetario.
     * Puede ser 0.00 si la zona tiene envío siempre gratuito.
     */
    @NotNull(message = "El costo base de envío no puede ser nulo")
    @DecimalMin(value = "0.00", message = "El costo de envío no puede ser negativo")
    @Digits(integer = 6, fraction = 2)
    @Column(name = "costo_base", nullable = false, precision = 8, scale = 2)
    private BigDecimal costoBase;

    /**
     * Monto mínimo de compra a partir del cual el envío es gratuito en esta zona.
     * Si el total del pedido >= compraMinimaEnvioGratis, el costoEnvio del pedido = 0.
     * Esta lógica de negocio se aplica en PedidoService, no en la entidad.
     * Null = no aplica envío gratis (siempre se cobra costoBase).
     */
    @DecimalMin(value = "0.00", message = "La compra mínima para envío gratis no puede ser negativa")
    @Digits(integer = 8, fraction = 2)
    @Column(name = "compra_minima_envio_gratis", precision = 10, scale = 2)
    private BigDecimal compraMinimaEnvioGratis;

    /**
     * Borrado lógico: false = zona desactivada, no disponible para nuevos pedidos.
     * Los pedidos históricos con esta zona siguen siendo válidos.
     */
    @Column(name = "activo", nullable = false)
    private boolean activo = true;

    /**
     * Relación inversa hacia Pedido.
     * LAZY obligatorio: obtener todos los pedidos de una zona es un reporte
     * administrativo infrecuente, no parte del flujo transaccional normal.
     *
     * @JsonIgnore rompe la referencia circular Pedido -> ZonaEnvio -> pedidos -> ...
     * y evita el LazyInitializationException al serializar un Pedido a JSON
     * fuera de la sesión de Hibernate (open-in-view=false). El cliente nunca
     * necesita la lista completa de pedidos de una zona dentro de un Pedido.
     */
    @JsonIgnore
    @OneToMany(mappedBy = "zonaEnvio", fetch = FetchType.LAZY)
    private List<Pedido> pedidos = new ArrayList<>();
}