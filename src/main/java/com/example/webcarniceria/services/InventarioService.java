package com.example.webcarniceria.services;

import com.example.webcarniceria.domain.entities.Merma;
import com.example.webcarniceria.domain.entities.Notificacion;
import com.example.webcarniceria.domain.entities.Producto;
import com.example.webcarniceria.domain.entities.Usuario;
import com.example.webcarniceria.domain.enums.TipoNotificacion;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.example.webcarniceria.repositories.MermaRepository;
import com.example.webcarniceria.repositories.NotificacionRepository;
import com.example.webcarniceria.repositories.ProductoRepository;
import com.example.webcarniceria.repositories.UsuarioRepository;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Gestiona el inventario físico: ajustes de stock, registro de mermas
 * y generación de alertas cuando el stock cae por debajo del mínimo.
 *
 * Es el único servicio autorizado para modificar stockActual en Producto.
 * PedidoService delega en este servicio para descontar y restaurar stock.
 */
@Service
@RequiredArgsConstructor
public class InventarioService {

    private final ProductoRepository productoRepository;
    private final MermaRepository mermaRepository;
    private final NotificacionRepository notificacionRepository;
    private final UsuarioRepository usuarioRepository;

    // ═══════════════════════════════════════════════════════════
    // GESTIÓN DE STOCK
    // ═══════════════════════════════════════════════════════════

    /**
     * Descuenta stock al confirmar un pedido y verifica si quedó bajo el mínimo.
     * Llamado por PedidoService dentro de la misma @Transactional del pedido.
     *
     * @throws IllegalStateException si el stock es insuficiente para el pedido
     */
    @Transactional
    public void descontarStock(UUID productoId, BigDecimal cantidad) {
        Producto producto = productoRepository.findById(productoId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Producto no encontrado: " + productoId));

        // Descuento ATÓMICO: la verificación de stock suficiente y el descuento
        // ocurren en una sola sentencia SQL (UPDATE ... WHERE stock >= cantidad).
        // Si dos pedidos compiten por el último kilo, solo uno afecta 1 fila;
        // el otro afecta 0 y se rechaza. Imposible dejar stock negativo aunque
        // lleguen peticiones simultáneas.
        int filasAfectadas = productoRepository.descontarStockSiHay(productoId, cantidad);

        if (filasAfectadas == 0) {
            // 0 filas = la condición stock >= cantidad no se cumplió.
            throw new IllegalStateException(
                    "Stock insuficiente para '" + producto.getNombre() +
                            "'. Disponible: " + producto.getStockActual() +
                            " | Solicitado: " + cantidad);
        }

        // Verificar si después del descuento el stock quedó bajo el mínimo.
        // (producto.getStockActual() es el valor previo cargado; le restamos
        // la cantidad para estimar el stock resultante y disparar la alerta.)
        BigDecimal stockTrasDescuento = producto.getStockActual().subtract(cantidad);
        if (stockTrasDescuento.compareTo(producto.getStockMinimo()) <= 0) {
            generarAlertaStockBajo(producto, stockTrasDescuento);
        }
    }

    /**
     * Restaura stock al cancelar un pedido.
     * Llamado por PedidoService cuando un pedido pasa a estado CANCELADO.
     */
    @Transactional
    public void restaurarStock(UUID productoId, BigDecimal cantidad) {
        productoRepository.restaurarStock(productoId, cantidad);
    }

    /**
     * Ajuste manual de stock por el admin (recuento físico, ingreso de mercadería).
     * Si el nuevo stock es menor al actual, la diferencia se registra como merma automática.
     */
    @Transactional
    public Producto ajustarStockManual(UUID productoId, BigDecimal nuevoStock,
                                       String motivo, UUID adminId) {
        Producto producto = productoRepository.findById(productoId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Producto no encontrado: " + productoId));

        BigDecimal diferencia = producto.getStockActual().subtract(nuevoStock);

        // Si el nuevo stock es menor, la diferencia es una merma implícita
        if (diferencia.compareTo(BigDecimal.ZERO) > 0) {
            Usuario admin = usuarioRepository.findById(adminId).orElse(null);
            registrarMermaInterna(producto, diferencia,
                    "Ajuste de inventario: " + motivo, admin);
        }

        producto.setStockActual(nuevoStock);
        Producto actualizado = productoRepository.save(producto);

        if (nuevoStock.compareTo(producto.getStockMinimo()) <= 0) {
            generarAlertaStockBajo(producto, nuevoStock);
        }

        return actualizado;
    }

    // ═══════════════════════════════════════════════════════════
    // MERMAS
    // ═══════════════════════════════════════════════════════════

    /**
     * Registra una pérdida de inventario y descuenta del stock en una sola transacción.
     * El admin usa este método cuando detecta productos vencidos, rotos, etc.
     *
     * @throws IllegalStateException si la merma supera el stock disponible
     */
    @Transactional
    public Merma registrarMerma(UUID productoId, BigDecimal cantidad,
                                String motivo, UUID adminId) {
        Producto producto = productoRepository.findById(productoId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Producto no encontrado: " + productoId));

        if (producto.getStockActual().compareTo(cantidad) < 0) {
            throw new IllegalStateException(
                    "La merma (" + cantidad + ") supera el stock disponible (" +
                            producto.getStockActual() + ")");
        }

        Usuario admin = usuarioRepository.findById(adminId).orElse(null);
        Merma merma = registrarMermaInterna(producto, cantidad, motivo, admin);

        // Descontar del stock físico (atómico; ya validamos suficiencia arriba)
        productoRepository.descontarStockSiHay(productoId, cantidad);

        BigDecimal stockTras = producto.getStockActual().subtract(cantidad);
        if (stockTras.compareTo(producto.getStockMinimo()) <= 0) {
            generarAlertaStockBajo(producto, stockTras);
        }

        return merma;
    }

    /**
     * Historial de mermas de un producto específico.
     */
    @Transactional(readOnly = true)
    public Page<Merma> obtenerHistorialMermas(UUID productoId, Pageable pageable) {
        return mermaRepository.findByProductoIdOrderByFechaDesc(productoId, pageable);
    }

    /**
     * Pérdida económica total en un período para el reporte del admin.
     */
    @Transactional(readOnly = true)
    public BigDecimal calcularPerdidaEconomica(LocalDateTime inicio, LocalDateTime fin) {
        return mermaRepository.calcularPerdidaEconomica(inicio, fin);
    }

    // ═══════════════════════════════════════════════════════════
    // ALERTAS
    // ═══════════════════════════════════════════════════════════

    /**
     * Retorna todos los productos con stock bajo para el panel admin.
     */
    @Transactional(readOnly = true)
    public List<Producto> obtenerAlertas() {
        return productoRepository.findProductosConStockBajo();
    }

    // ═══════════════════════════════════════════════════════════
    // MÉTODOS PRIVADOS DE APOYO
    // ═══════════════════════════════════════════════════════════

    /**
     * Persiste el registro de merma sin tocar el stock — el llamador
     * es responsable de descontar el stock por separado para mantener
     * la flexibilidad entre ajuste manual y merma explícita.
     */
    private Merma registrarMermaInterna(Producto producto, BigDecimal cantidad,
                                        String motivo, Usuario registradoPor) {
        Merma merma = new Merma();
        merma.setProducto(producto);
        merma.setCantidadPerdida(cantidad);
        merma.setMotivo(motivo);
        merma.setRegistradoPor(registradoPor);
        return mermaRepository.save(merma);
    }

    /**
     * Genera una notificación de stock bajo dirigida a todos los admins.
     * Se crea UNA sola notificación para no saturar el panel con alertas duplicadas.
     * La decisión de a qué usuario admin notificar se simplifica buscando
     * el primer admin activo del sistema.
     */
    private void generarAlertaStockBajo(Producto producto, BigDecimal stockActual) {
        // Buscar admins activos para notificar — en producción se podría
        // configurar un correo de alertas en lugar de notificación por usuario
        usuarioRepository.findAll().stream()
                .filter(u -> u.isActivo() && u.getRoles().stream()
                        .anyMatch(r -> r.getNombre().name().equals("ROLE_ADMIN")))
                .forEach(admin -> {
                    Notificacion alerta = new Notificacion();
                    alerta.setUsuario(admin);
                    alerta.setTipo(TipoNotificacion.STOCK_BAJO);
                    alerta.setMensaje("Stock bajo: '" + producto.getNombre() +
                            "' tiene solo " + stockActual + " " +
                            producto.getTipoUnidad().name().toLowerCase() + " disponibles.");
                    alerta.setReferenciaId(producto.getId().toString());
                    notificacionRepository.save(alerta);
                });
    }
}