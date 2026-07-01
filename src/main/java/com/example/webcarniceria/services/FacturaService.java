package com.example.webcarniceria.services;

import com.example.webcarniceria.domain.entities.*;
import com.example.webcarniceria.domain.enums.TipoIdentificacion;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.example.webcarniceria.repositories.FacturaRepository;
import com.example.webcarniceria.repositories.SecuenciaFacturaRepository;
import com.example.webcarniceria.domain.entities.SecuenciaFactura;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.UUID;

/**
 * Genera facturas (comprobantes internos) a partir de pedidos.
 *
 * La factura es un documento contable inmutable: copia los datos del pedido
 * en el momento de emisión. Calcula el desglose de IVA agrupando por tarifa
 * (0% y 15%) y asigna numeración secuencial formato SRI.
 *
 * Mientras no se integre el SRI, las facturas son comprobantes internos
 * (estadoSri = NO_ENVIADA).
 */
@Service
@RequiredArgsConstructor
public class FacturaService {

    private final FacturaRepository facturaRepository;

    // ── Datos del emisor (la carnicería) ──
    // TODO: idealmente ir a configuración; por ahora constantes del negocio.
    private static final String EMISOR_RUC = "0707280319001";
    private static final String EMISOR_RAZON_SOCIAL = "Carnicería Sánchez";
    private static final String EMISOR_DIRECCION = "Ciudadela Eloy Alfaro, Guayaquil";
    private final com.example.webcarniceria.repositories.PedidoRepository pedidoRepository;
    // Establecimiento y punto de emisión SRI (fijos para un solo local)
    private static final String ESTABLECIMIENTO = "001";
    private static final String PUNTO_EMISION = "001";

    private final SecuenciaFacturaRepository secuenciaFacturaRepository;

    /**
     * Genera y persiste una factura a partir de un pedido.
     * Si el pedido ya tiene factura, la devuelve (evita duplicados).
     */
    @Transactional
    public Factura generarDesdePedido(Pedido pedido) {
        // Evitar duplicar: si ya existe factura para este pedido, devolverla
        var existente = facturaRepository.findByPedidoId(pedido.getId());
        if (existente.isPresent()) {
            return existente.get();
        }

        Factura factura = new Factura();

        // Emisor
        factura.setEmisorRuc(EMISOR_RUC);
        factura.setEmisorRazonSocial(EMISOR_RAZON_SOCIAL);
        factura.setEmisorDireccion(EMISOR_DIRECCION);

        // Receptor (datos del cliente del pedido)
        asignarDatosReceptor(factura, pedido);

        // Número secuencial SRI
        factura.setNumeroFactura(generarNumeroSecuencial());

        // Vínculo con el pedido
        factura.setPedidoId(pedido.getId());
        factura.setCodigoPedido(pedido.getCodigoPedido());
        factura.setFormaPago(pedido.getMetodoPago() != null
                ? pedido.getMetodoPago().name() : null);

        // Calcular líneas y totales (compartido con la regeneración manual)
        calcularDetallesYTotales(factura, pedido);

        return facturaRepository.save(factura);
    }

    /**
     * Regenera la factura de un pedido con los datos de identificación provistos
     * por el admin (cuando un cliente no registrado pide factura con cédula/RUC).
     *
     * Si el pedido ya tenía una factura de Consumidor Final, la elimina y crea
     * una nueva con los datos provistos. El número de factura se reasigna (la
     * factura anterior de Consumidor Final no se considera emitida formalmente).
     */
    @Transactional
    public Factura regenerarConDatos(UUID pedidoId, TipoIdentificacion tipo,
                                     String numeroIdentificacion, String razonSocial,
                                     String direccion, String correo) {
        // Cargar el pedido DENTRO de esta transacción para que sus detalles
        // (colección LAZY) se puedan leer con la sesión abierta.
        Pedido pedido = pedidoRepository.findById(pedidoId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Pedido no encontrado con ID: " + pedidoId));

        // Eliminar la factura previa (Consumidor Final) si existe
        facturaRepository.findByPedidoId(pedido.getId())
                .ifPresent(facturaRepository::delete);
        facturaRepository.flush();

        Factura factura = new Factura();
        factura.setEmisorRuc(EMISOR_RUC);
        factura.setEmisorRazonSocial(EMISOR_RAZON_SOCIAL);
        factura.setEmisorDireccion(EMISOR_DIRECCION);

        // Datos del receptor provistos por el admin
        factura.setTipoIdentificacion(tipo);
        factura.setNumeroIdentificacion(numeroIdentificacion);
        factura.setRazonSocialComprador(razonSocial);
        factura.setDireccionComprador(direccion);
        factura.setCorreoComprador(correo);

        factura.setNumeroFactura(generarNumeroSecuencial());
        factura.setPedidoId(pedido.getId());
        factura.setCodigoPedido(pedido.getCodigoPedido());
        factura.setFormaPago(pedido.getMetodoPago() != null
                ? pedido.getMetodoPago().name() : null);

        calcularDetallesYTotales(factura, pedido);

        return facturaRepository.save(factura);
    }

    /**
     * Calcula las líneas de detalle y los totales (subtotales por tarifa, IVA)
     * de una factura a partir de los productos del pedido y su envío.
     * Compartido por la generación automática y la regeneración manual.
     */
    private void calcularDetallesYTotales(Factura factura, Pedido pedido) {
        BigDecimal subtotal0 = BigDecimal.ZERO;
        BigDecimal subtotal15 = BigDecimal.ZERO;
        BigDecimal totalIva = BigDecimal.ZERO;

        for (DetallePedido det : pedido.getDetalles()) {
            Producto producto = det.getProducto();
            int tarifa = (producto != null && producto.getTarifaIva() != null)
                    ? producto.getTarifaIva() : 0;

            BigDecimal subtotalLinea = det.getSubtotal();
            BigDecimal ivaLinea = subtotalLinea
                    .multiply(BigDecimal.valueOf(tarifa))
                    .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);

            DetalleFactura linea = new DetalleFactura();
            linea.setFactura(factura);
            linea.setDescripcion(producto != null ? producto.getNombre() : "Producto");
            linea.setCantidad(det.getCantidadSolicitada());
            linea.setPrecioUnitario(det.getPrecioUnitarioMomentoCompra());
            linea.setTarifaIva(tarifa);
            linea.setSubtotal(subtotalLinea);
            linea.setValorIva(ivaLinea);
            linea.setTotal(subtotalLinea.add(ivaLinea));
            factura.getDetalles().add(linea);

            if (tarifa == 0) {
                subtotal0 = subtotal0.add(subtotalLinea);
            } else {
                subtotal15 = subtotal15.add(subtotalLinea);
            }
            totalIva = totalIva.add(ivaLinea);
        }

        // Envío como línea aparte (IVA 0%)
        BigDecimal costoEnvio = pedido.getCostoEnvio() != null
                ? pedido.getCostoEnvio() : BigDecimal.ZERO;
        if (costoEnvio.compareTo(BigDecimal.ZERO) > 0) {
            DetalleFactura lineaEnvio = new DetalleFactura();
            lineaEnvio.setFactura(factura);
            lineaEnvio.setDescripcion("Servicio de envío a domicilio");
            lineaEnvio.setCantidad(BigDecimal.ONE);
            lineaEnvio.setPrecioUnitario(costoEnvio);
            lineaEnvio.setTarifaIva(0);
            lineaEnvio.setSubtotal(costoEnvio);
            lineaEnvio.setValorIva(BigDecimal.ZERO);
            lineaEnvio.setTotal(costoEnvio);
            factura.getDetalles().add(lineaEnvio);
            subtotal0 = subtotal0.add(costoEnvio);
        }

        factura.setSubtotal0(subtotal0);
        factura.setSubtotal15(subtotal15);
        factura.setTotalIva(totalIva);
        factura.setTotal(subtotal0.add(subtotal15).add(totalIva));
    }

    /**
     * Lista todas las facturas paginadas (más recientes primero) para el panel admin.
     * Devuelve DTOs construidos dentro de la transacción (sin LazyInitialization).
     */
    @Transactional(readOnly = true)
    public org.springframework.data.domain.Page<com.example.webcarniceria.domain.dto.FacturaResponse>
    listarFacturas(org.springframework.data.domain.Pageable pageable) {
        return facturaRepository.findAllByOrderByFechaEmisionDesc(pageable)
                .map(com.example.webcarniceria.domain.dto.FacturaResponse::desde);
    }

    /**
     * Obtiene una factura por su id, en versión DTO.
     *
     * @throws IllegalArgumentException si no existe
     */
    @Transactional(readOnly = true)
    public com.example.webcarniceria.domain.dto.FacturaResponse obtenerFactura(UUID id) {
        Factura factura = facturaRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Factura no encontrada con ID: " + id));
        return com.example.webcarniceria.domain.dto.FacturaResponse.desde(factura);
    }

    /**
     * Asigna los datos del receptor (cliente) a la factura.
     * Si el pedido tiene usuario registrado con identificación, la usa.
     * Si no, factura como CONSUMIDOR FINAL.
     */
    private void asignarDatosReceptor(Factura factura, Pedido pedido) {
        Usuario usuario = pedido.getUsuario();

        if (usuario != null && usuario.getNumeroIdentificacion() != null
                && !usuario.getNumeroIdentificacion().isBlank()) {
            // Cliente registrado con identificación
            factura.setTipoIdentificacion(
                    usuario.getTipoIdentificacion() != null
                            ? usuario.getTipoIdentificacion()
                            : TipoIdentificacion.CEDULA);
            factura.setNumeroIdentificacion(usuario.getNumeroIdentificacion());
            factura.setRazonSocialComprador(
                    usuario.getNombre() + " " + usuario.getApellido());
            factura.setCorreoComprador(usuario.getCorreoElectronico());
        } else {
            // Sin identificación → Consumidor Final
            factura.setTipoIdentificacion(TipoIdentificacion.CONSUMIDOR_FINAL);
            factura.setNumeroIdentificacion("9999999999999");
            factura.setRazonSocialComprador(
                    pedido.getNombreCliente() != null
                            ? pedido.getNombreCliente() : "CONSUMIDOR FINAL");
        }

        // Dirección de entrega del pedido como dirección del comprador
        factura.setDireccionComprador(pedido.getDireccionEntrega());
    }

    /**
     * Genera el número secuencial formato SRI: 001-001-000000001
     *
     * Usa la secuencia persistente con bloqueo pesimista: lee la fila
     * bloqueándola, incrementa, y libera al cerrar la transacción. Dos facturas
     * simultáneas se serializan, garantizando números únicos y consecutivos.
     */
    private String generarNumeroSecuencial() {
        // Bloquea la fila de la secuencia (las llamadas concurrentes esperan)
        SecuenciaFactura secuencia = secuenciaFacturaRepository.obtenerConBloqueo();
        long siguiente = secuencia.getUltimoNumero() + 1;
        // Incrementa el contador persistente
        secuenciaFacturaRepository.incrementar();
        return String.format("%s-%s-%09d",
                ESTABLECIMIENTO, PUNTO_EMISION, siguiente);
    }
}