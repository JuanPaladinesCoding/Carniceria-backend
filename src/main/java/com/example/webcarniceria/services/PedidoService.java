package com.example.webcarniceria.services;

import com.example.webcarniceria.domain.entities.*;
import com.example.webcarniceria.domain.enums.*;
import com.example.webcarniceria.domain.dto.PedidoResponse;
import com.example.webcarniceria.domain.dto.PedidoMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.example.webcarniceria.repositories.*;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.UUID;
import java.security.SecureRandom;

@Service
@RequiredArgsConstructor
public class PedidoService {

    private static final BigDecimal TASA_CASHBACK = new BigDecimal("0.01");
    // Generador seguro para el sufijo aleatorio del código de pedido.
    // SecureRandom (no Random) para que el sufijo no sea predecible.
    private static final SecureRandom RANDOM_SEGURO = new SecureRandom();

    // Alfabeto sin caracteres confusos (sin I, O, 0, 1) para que el código
    // sea fácil de leer y dictar por teléfono sin ambigüedad.
    private static final String ALFABETO_CODIGO = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private final PedidoRepository pedidoRepository;
    private final DetallePedidoRepository detallePedidoRepository;
    private final ProductoRepository productoRepository;
    private final UsuarioRepository usuarioRepository;
    private final ZonaEnvioRepository zonaEnvioRepository;
    private final CashbackTransaccionRepository cashbackTransaccionRepository;
    private final ResumenVentasDiarioRepository resumenVentasDiarioRepository;
    private final NotificacionRepository notificacionRepository;
    private final InventarioService inventarioService;
    private final FacturaService facturaService;
    @Transactional
    public PedidoResponse crearPedido(UUID usuarioId,
                                      String nombreCliente, String telefonoCliente,
                                      String direccionEntrega, Long zonaEnvioId,
                                      String bloqueHorario, MetodoPago metodoPago,
                                      BigDecimal cashbackAUtilizar,
                                      List<ItemPedidoRequest> items,
                                      String idempotencyKey) {

        if (idempotencyKey != null && !idempotencyKey.isBlank()) {
            var existente = pedidoRepository.findByIdempotencyKey(idempotencyKey);
            if (existente.isPresent()) {
                return PedidoMapper.toResponse(existente.get());
            }
        }

        Pedido pedido = new Pedido();
        if (idempotencyKey != null && !idempotencyKey.isBlank()) {
            pedido.setIdempotencyKey(idempotencyKey);
        }

        if (usuarioId != null) {
            Usuario usuario = usuarioRepository.findById(usuarioId)
                    .filter(Usuario::isActivo)
                    .orElseThrow(() -> new IllegalArgumentException(
                            "Usuario no encontrado: " + usuarioId));
            pedido.setUsuario(usuario);
        }

        pedido.setNombreCliente(nombreCliente);
        pedido.setTelefonoCliente(telefonoCliente);
        pedido.setDireccionEntrega(direccionEntrega);
        pedido.setBloqueHorarioEntrega(bloqueHorario);
        pedido.setMetodoPago(metodoPago);
        pedido.setCodigoPedido(generarCodigoPedido());
        pedido.setEstadoPedido(EstadoPedido.RECIBIDO);
        pedido.setEstadoPago(EstadoPago.PENDIENTE);

        BigDecimal costoEnvio = resolverCostoEnvio(zonaEnvioId, pedido);

        BigDecimal totalEstimado = BigDecimal.ZERO;
        for (ItemPedidoRequest item : items) {
            DetallePedido detalle = construirDetalle(pedido, item);
            pedido.getDetalles().add(detalle);
            totalEstimado = totalEstimado.add(detalle.getSubtotal());
        }

        totalEstimado = totalEstimado.add(costoEnvio);

        BigDecimal cashbackUtilizado = resolverCashbackUtilizado(
                usuarioId, metodoPago, cashbackAUtilizar, totalEstimado);

        pedido.setCostoEnvio(costoEnvio);
        pedido.setTotalEstimado(totalEstimado);
        pedido.setCashbackUtilizado(cashbackUtilizado);

        pedido.setCashbackGenerado(
                totalEstimado.multiply(TASA_CASHBACK).setScale(2, RoundingMode.DOWN));

        for (DetallePedido detalle : pedido.getDetalles()) {
            inventarioService.descontarStock(
                    detalle.getProducto().getId(),
                    detalle.getCantidadSolicitada());
        }

        // Guardar el pedido primero para que tenga ID y detalles persistidos
        Pedido guardado = pedidoRepository.save(pedido);

        // Factura automática SOLO para clientes registrados (pedido con usuario).
        // Los pedidos de invitados (sin usuario) se facturan manualmente después.
        // Toda venta queda facturada: registrados con sus datos, invitados
        // como Consumidor Final. El admin puede reemplazar luego la de
        // Consumidor Final por una con cédula/RUC si el cliente pide factura.
        facturaService.generarDesdePedido(guardado);

        return PedidoMapper.toResponse(guardado);
    }

    @Transactional
    public PedidoResponse avanzarEstado(UUID pedidoId, EstadoPedido nuevoEstado) {
        Pedido pedido = buscarEntidadPorId(pedidoId);
        validarTransicionEstado(pedido.getEstadoPedido(), nuevoEstado);

        if (nuevoEstado == EstadoPedido.PREPARANDO) {
            calcularTotalReal(pedido);
        }
        if (nuevoEstado == EstadoPedido.ENTREGADO) {
            procesarEntrega(pedido);
        }
        if (nuevoEstado == EstadoPedido.CANCELADO) {
            procesarCancelacion(pedido);
        }

        pedido.setEstadoPedido(nuevoEstado);
        Pedido actualizado = pedidoRepository.save(pedido);
        notificarCambioEstado(actualizado);
        return PedidoMapper.toResponse(actualizado);
    }

    @Transactional
    public PedidoResponse confirmarPesaje(UUID pedidoId,
                                          List<ItemPesajeRequest> pesajes) {
        Pedido pedido = buscarEntidadPorId(pedidoId);

        if (pedido.getEstadoPedido() != EstadoPedido.PENDIENTE_PESAJE) {
            throw new IllegalStateException(
                    "El pedido debe estar en PENDIENTE_PESAJE para confirmar el pesaje.");
        }

        for (ItemPesajeRequest pesaje : pesajes) {
            pedido.getDetalles().stream()
                    .filter(d -> d.getId().equals(pesaje.detalleId()))
                    .findFirst()
                    .ifPresent(detalle -> {
                        detalle.setCantidadSolicitada(pesaje.cantidadReal());
                        detalle.setSubtotal(
                                pesaje.cantidadReal()
                                        .multiply(detalle.getPrecioUnitarioMomentoCompra())
                                        .setScale(2, RoundingMode.HALF_UP));
                    });
        }

        return avanzarEstado(pedidoId, EstadoPedido.PREPARANDO);
    }

    @Transactional(readOnly = true)
    public PedidoResponse obtenerPedidoPorId(UUID id) {
        return PedidoMapper.toResponse(buscarEntidadPorId(id));
    }

    /**
     * Busca la ENTIDAD Pedido para uso interno del servicio (modificaciones,
     * transiciones de estado). Los métodos públicos exponen DTOs; este conserva
     * la entidad gestionada por Hibernate, necesaria para persistir cambios.
     */
    /**
     * Devuelve la ENTIDAD Pedido por su id, para uso de otros servicios
     * (p. ej. FacturaService al regenerar una factura con datos).
     */
    @Transactional(readOnly = true)
    public Pedido obtenerEntidad(UUID id) {
        return buscarEntidadPorId(id);
    }
    private Pedido buscarEntidadPorId(UUID id) {
        return pedidoRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Pedido no encontrado con ID: " + id));
    }

    @Transactional(readOnly = true)
    public PedidoResponse obtenerPorCodigo(String codigo) {
        Pedido pedido = pedidoRepository.findByCodigoPedido(codigo)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Pedido no encontrado con código: " + codigo));
        return PedidoMapper.toResponse(pedido);
    }

    @Transactional(readOnly = true)
    public Page<PedidoResponse> listarPedidosAdmin(EstadoPedido estado, Pageable pageable) {
        return pedidoRepository.findByEstadoOptional(estado, pageable)
                .map(PedidoMapper::toResponse);
    }

    @Transactional(readOnly = true)
    public Page<PedidoResponse> listarHistorialCliente(UUID usuarioId, Pageable pageable) {
        return pedidoRepository.findByUsuarioIdOrderByFechaCreacionDesc(
                        usuarioId, pageable)
                .map(PedidoMapper::toResponse);
    }

    @Transactional(readOnly = true)
    public List<PedidoResponse> obtenerPedidosActivosHoy() {
        return pedidoRepository.findPedidosActivosDelDia(
                        LocalDate.now().atStartOfDay())
                .stream()
                .map(PedidoMapper::toResponse)
                .toList();
    }

    private DetallePedido construirDetalle(Pedido pedido, ItemPedidoRequest item) {
        Producto producto = productoRepository.findById(item.productoId())
                .filter(Producto::isActivo)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Producto no disponible: " + item.productoId()));

        DetallePedido detalle = new DetallePedido();
        detalle.setPedido(pedido);
        detalle.setProducto(producto);
        detalle.setCantidadSolicitada(item.cantidad());
        detalle.setGrosorCorte(item.grosorCorte());
        detalle.setPrecioUnitarioMomentoCompra(producto.getPrecioVenta());
        detalle.setSubtotal(
                item.cantidad()
                        .multiply(producto.getPrecioVenta())
                        .setScale(2, RoundingMode.HALF_UP));
        return detalle;
    }

    private void calcularTotalReal(Pedido pedido) {
        BigDecimal totalReal = pedido.getDetalles().stream()
                .map(DetallePedido::getSubtotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .add(pedido.getCostoEnvio());

        pedido.setTotalReal(totalReal);

        pedido.setCashbackGenerado(
                totalReal.multiply(TASA_CASHBACK).setScale(2, RoundingMode.DOWN));
    }

    private void procesarEntrega(Pedido pedido) {
        if (pedido.getUsuario() != null && pedido.getCashbackGenerado() != null
                && pedido.getCashbackGenerado().compareTo(BigDecimal.ZERO) > 0) {

            usuarioRepository.actualizarSaldoCashback(
                    pedido.getUsuario().getId(),
                    pedido.getCashbackGenerado());

            CashbackTransaccion transaccion = new CashbackTransaccion();
            transaccion.setUsuario(pedido.getUsuario());
            transaccion.setPedido(pedido);
            transaccion.setTipo(TipoCashback.GANADO);
            transaccion.setMonto(pedido.getCashbackGenerado());
            transaccion.setDescripcion("1% por pedido " + pedido.getCodigoPedido() +
                    " — $" + pedido.getTotalReal());
            cashbackTransaccionRepository.save(transaccion);
        }

        actualizarResumenDiario(pedido);
    }

    private void procesarCancelacion(Pedido pedido) {
        if (pedido.getEstadoPedido() == EstadoPedido.EN_CAMINO ||
                pedido.getEstadoPedido() == EstadoPedido.ENTREGADO) {
            throw new IllegalStateException(
                    "No se puede cancelar un pedido en estado: " +
                            pedido.getEstadoPedido());
        }

        pedido.getDetalles().forEach(detalle ->
                inventarioService.restaurarStock(
                        detalle.getProducto().getId(),
                        detalle.getCantidadSolicitada()));

        if (pedido.getUsuario() != null &&
                pedido.getCashbackUtilizado().compareTo(BigDecimal.ZERO) > 0) {

            usuarioRepository.actualizarSaldoCashback(
                    pedido.getUsuario().getId(),
                    pedido.getCashbackUtilizado());

            CashbackTransaccion devolucion = new CashbackTransaccion();
            devolucion.setUsuario(pedido.getUsuario());
            devolucion.setPedido(pedido);
            devolucion.setTipo(TipoCashback.AJUSTE_ADMIN);
            devolucion.setMonto(pedido.getCashbackUtilizado());
            devolucion.setDescripcion("Devolución de cashback por cancelación de " +
                    pedido.getCodigoPedido());
            cashbackTransaccionRepository.save(devolucion);
        }
    }

    private void actualizarResumenDiario(Pedido pedido) {
        LocalDate hoy = LocalDate.now();

        // El costo viene de SUM(cantidad × precioCosto). Como cantidad tiene
        // scale 3 y precioCosto scale 2, el producto tiene scale 5: hay que
        // redondear a 2 decimales o se viola @Digits(fraction=2) del resumen.
        BigDecimal costoPedido = detallePedidoRepository.calcularCostoPedido(pedido.getId());
        if (costoPedido == null) {
            costoPedido = BigDecimal.ZERO;
        }
        costoPedido = costoPedido.setScale(2, RoundingMode.HALF_UP);

        BigDecimal ingresos = pedido.getTotalReal() != null
                ? pedido.getTotalReal() : pedido.getTotalEstimado();
        ingresos = ingresos.setScale(2, RoundingMode.HALF_UP);

        ResumenVentasDiario resumen = resumenVentasDiarioRepository
                .findByFecha(hoy)
                .orElseGet(() -> {
                    ResumenVentasDiario nuevo = new ResumenVentasDiario();
                    nuevo.setFecha(hoy);
                    return nuevo;
                });

        resumen.setTotalPedidosEntregados(resumen.getTotalPedidosEntregados() + 1);
        resumen.setTotalIngresos(
                resumen.getTotalIngresos().add(ingresos).setScale(2, RoundingMode.HALF_UP));
        resumen.setTotalCosto(
                resumen.getTotalCosto().add(costoPedido).setScale(2, RoundingMode.HALF_UP));
        resumen.setGananciaBruta(
                resumen.getTotalIngresos().subtract(resumen.getTotalCosto())
                        .setScale(2, RoundingMode.HALF_UP));

        if (pedido.getCashbackGenerado() != null) {
            resumen.setCashbackEmitido(
                    resumen.getCashbackEmitido().add(pedido.getCashbackGenerado())
                            .setScale(2, RoundingMode.HALF_UP));
        }
        if (pedido.getCashbackUtilizado().compareTo(BigDecimal.ZERO) > 0) {
            resumen.setCashbackRedimido(
                    resumen.getCashbackRedimido().add(pedido.getCashbackUtilizado())
                            .setScale(2, RoundingMode.HALF_UP));
        }

        resumenVentasDiarioRepository.save(resumen);
    }

    private BigDecimal resolverCostoEnvio(Long zonaEnvioId, Pedido pedido) {
        if (zonaEnvioId == null) {
            pedido.setCostoEnvio(BigDecimal.ZERO);
            return BigDecimal.ZERO;
        }

        ZonaEnvio zona = zonaEnvioRepository.findByIdAndActivoTrue(zonaEnvioId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Zona de envío no disponible: " + zonaEnvioId));
        pedido.setZonaEnvio(zona);

        BigDecimal subtotalProductos = pedido.getDetalles().stream()
                .map(DetallePedido::getSubtotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        boolean aplicaEnvioGratis = zona.getCompraMinimaEnvioGratis() != null &&
                subtotalProductos.compareTo(zona.getCompraMinimaEnvioGratis()) >= 0;

        return aplicaEnvioGratis ? BigDecimal.ZERO : zona.getCostoBase();
    }

    private BigDecimal resolverCashbackUtilizado(UUID usuarioId, MetodoPago metodoPago,
                                                 BigDecimal cashbackAUtilizar,
                                                 BigDecimal totalEstimado) {
        if (metodoPago == MetodoPago.TARJETA ||
                metodoPago == MetodoPago.EFECTIVO ||
                metodoPago == MetodoPago.TRANSFERENCIA ||
                usuarioId == null ||
                cashbackAUtilizar == null ||
                cashbackAUtilizar.compareTo(BigDecimal.ZERO) == 0) {
            return BigDecimal.ZERO;
        }

        BigDecimal saldoDisponible = usuarioRepository
                .findSaldoCashbackById(usuarioId)
                .orElse(BigDecimal.ZERO);

        if (cashbackAUtilizar.compareTo(saldoDisponible) > 0) {
            throw new IllegalArgumentException(
                    "Saldo de cashback insuficiente. Disponible: $" + saldoDisponible);
        }

        if (metodoPago == MetodoPago.CASHBACK &&
                cashbackAUtilizar.compareTo(totalEstimado) < 0) {
            throw new IllegalArgumentException(
                    "El saldo de cashback ($" + cashbackAUtilizar +
                            ") no cubre el total del pedido ($" + totalEstimado + ").");
        }

        int filasAfectadas = usuarioRepository.debitarCashbackSiHay(
                usuarioId, cashbackAUtilizar);
        if (filasAfectadas == 0) {
            throw new IllegalArgumentException(
                    "Saldo de cashback insuficiente. Disponible: $" + saldoDisponible);
        }

        Usuario usuario = usuarioRepository.findById(usuarioId).orElseThrow();
        CashbackTransaccion uso = new CashbackTransaccion();
        uso.setUsuario(usuario);
        uso.setTipo(TipoCashback.REDIMIDO);
        uso.setMonto(cashbackAUtilizar);
        uso.setDescripcion("Cashback aplicado en pedido en curso");
        cashbackTransaccionRepository.save(uso);

        return cashbackAUtilizar;
    }

    private void validarTransicionEstado(EstadoPedido actual, EstadoPedido nuevo) {
        boolean transicionValida = switch (actual) {
            case RECIBIDO         -> nuevo == EstadoPedido.PENDIENTE_PESAJE
                    || nuevo == EstadoPedido.CANCELADO;
            case PENDIENTE_PESAJE -> nuevo == EstadoPedido.PREPARANDO
                    || nuevo == EstadoPedido.CANCELADO;
            case PREPARANDO       -> nuevo == EstadoPedido.LISTO_PARA_ENVIO
                    || nuevo == EstadoPedido.CANCELADO;
            case LISTO_PARA_ENVIO -> nuevo == EstadoPedido.EN_CAMINO
                    || nuevo == EstadoPedido.CANCELADO;
            case EN_CAMINO        -> nuevo == EstadoPedido.ENTREGADO;
            case ENTREGADO, CANCELADO -> false;
        };

        if (!transicionValida) {
            throw new IllegalStateException(
                    "Transición de estado inválida: " + actual + " → " + nuevo);
        }
    }

    /**
     * Genera el código legible del pedido con formato PED-YYYYMMDD-XXXX-RRRR.
     *
     * - YYYYMMDD: fecha del pedido.
     * - XXXX: correlativo diario (para que el negocio sepa cuántos pedidos van hoy).
     * - RRRR: sufijo aleatorio seguro de 4 caracteres.
     *
     * El sufijo aleatorio es la defensa contra la enumeración: como el endpoint
     * de seguimiento es público, sin el sufijo cualquiera podría adivinar códigos
     * ajenos (-0001, -0002...) y ver datos personales de otros clientes. Con el
     * sufijo, conocer un código no permite deducir los demás.
     */
    private String generarCodigoPedido() {
        String fecha = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyyMMdd"));
        long correlativo = pedidoRepository.countPedidosDesde(
                LocalDate.now().atStartOfDay()) + 1;
        return String.format("PED-%s-%04d-%s", fecha, correlativo, generarSufijoAleatorio(4));
    }

    /** Genera un sufijo aleatorio de la longitud indicada usando el alfabeto seguro. */
    private String generarSufijoAleatorio(int longitud) {
        StringBuilder sb = new StringBuilder(longitud);
        for (int i = 0; i < longitud; i++) {
            sb.append(ALFABETO_CODIGO.charAt(
                    RANDOM_SEGURO.nextInt(ALFABETO_CODIGO.length())));
        }
        return sb.toString();
    }

    private void notificarCambioEstado(Pedido pedido) {
        if (pedido.getUsuario() == null) return;

        String mensaje = switch (pedido.getEstadoPedido()) {
            case PENDIENTE_PESAJE -> "Tu pedido " + pedido.getCodigoPedido() +
                    " fue recibido y está siendo preparado.";
            case PREPARANDO       -> "Tu pedido " + pedido.getCodigoPedido() +
                    " está siendo cortado y empacado.";
            case LISTO_PARA_ENVIO -> "Tu pedido " + pedido.getCodigoPedido() +
                    " está listo y esperando al repartidor.";
            case EN_CAMINO        -> "Tu pedido " + pedido.getCodigoPedido() +
                    " ya está en camino. 🚚";
            case ENTREGADO        -> "Tu pedido " + pedido.getCodigoPedido() +
                    " fue entregado. ¡Gracias! Ganaste $" +
                    pedido.getCashbackGenerado() + " de cashback.";
            case CANCELADO        -> "Tu pedido " + pedido.getCodigoPedido() +
                    " fue cancelado.";
            default -> null;
        };

        if (mensaje != null) {
            Notificacion notif = new Notificacion();
            notif.setUsuario(pedido.getUsuario());
            notif.setTipo(TipoNotificacion.PEDIDO_ACTUALIZADO);
            notif.setMensaje(mensaje);
            notif.setReferenciaId(pedido.getId().toString());
            notificacionRepository.save(notif);
        }
    }

    public record ItemPedidoRequest(
            UUID productoId,
            BigDecimal cantidad,
            GrosorCorte grosorCorte) {}

    public record ItemPesajeRequest(
            Long detalleId,
            BigDecimal cantidadReal) {}
}