package com.example.webcarniceria.controllers;

import com.example.webcarniceria.domain.entities.*;
import com.example.webcarniceria.domain.dto.ClienteDTO;
import com.example.webcarniceria.domain.dto.PedidoResponse;
import com.example.webcarniceria.domain.enums.EstadoPedido;
import com.example.webcarniceria.domain.enums.TipoUnidad;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import com.example.webcarniceria.repositories.ResumenVentasDiarioRepository;
import com.example.webcarniceria.services.CatalogoService;
import com.example.webcarniceria.services.InventarioService;
import com.example.webcarniceria.services.PedidoService;
import com.example.webcarniceria.services.UsuarioService;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Endpoints exclusivos del panel de administración.
 * Todos requieren ROLE_ADMIN — protegido globalmente en SecurityConfig.
 *
 * Base path: /api/admin
 */
@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminController {

    private final CatalogoService cataloService;
    private final InventarioService inventarioService;
    private final PedidoService pedidoService;
    private final UsuarioService usuarioService;
    private final ResumenVentasDiarioRepository resumenVentasDiarioRepository;

    // ═══════════════════════════════════════════════════════════
    // DASHBOARD
    // ═══════════════════════════════════════════════════════════

    /**
     * GET /api/admin/dashboard/pedidos-activos
     * Pedidos del día en curso que aún no han sido entregados ni cancelados.
     */
    @GetMapping("/dashboard/pedidos-activos")
    public ResponseEntity<List<PedidoResponse>> pedidosActivosHoy() {
        return ResponseEntity.ok(pedidoService.obtenerPedidosActivosHoy());
    }

    /**
     * GET /api/admin/dashboard/alertas-stock
     * Productos con stock por debajo del mínimo configurado.
     */
    @GetMapping("/dashboard/alertas-stock")
    public ResponseEntity<List<Producto>> alertasStock() {
        return ResponseEntity.ok(inventarioService.obtenerAlertas());
    }

    /**
     * GET /api/admin/dashboard/ventas?inicio=2025-06-01&fin=2025-06-30
     * Resumen de ventas para el período indicado.
     * Soporta rangos diarios, semanales, mensuales, trimestrales y semestrales.
     */
    @GetMapping("/dashboard/ventas")
    public ResponseEntity<List<ResumenVentasDiario>> resumenVentas(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate inicio,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fin) {

        return ResponseEntity.ok(
                resumenVentasDiarioRepository.findByFechaBetweenOrderByFechaAsc(
                        inicio, fin));
    }

    /**
     * GET /api/admin/dashboard/ventas/totales?inicio=2025-06-01&fin=2025-06-30
     * Totales agregados del período: ingresos, costos, ganancia y cashback.
     */
    /**
     * GET /api/admin/dashboard/ventas/totales?inicio=2025-06-01&fin=2025-06-30
     * Totales agregados del período: ingresos, costos, ganancia y cashback.
     * Devuelve un objeto con nombres para que el frontend lea por campo.
     */
    @GetMapping("/dashboard/ventas/totales")
    public ResponseEntity<TotalesPeriodoResponse> totalesPeriodo(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate inicio,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fin) {

        Object[] r = resumenVentasDiarioRepository.calcularTotalesPeriodo(inicio, fin);

        // La query devuelve un Object[] posicional. Algunas versiones de Hibernate
        // lo envuelven en otro array (Object[]{Object[]{...}}); desempaquetar si es el caso.
        Object[] fila = (r != null && r.length == 1 && r[0] instanceof Object[])
                ? (Object[]) r[0] : r;

        return ResponseEntity.ok(TotalesPeriodoResponse.desde(fila));
    }

    // ═══════════════════════════════════════════════════════════
    // GESTIÓN DE PRODUCTOS
    // ═══════════════════════════════════════════════════════════

    /**
     * GET /api/admin/productos?q=lomo&page=0&size=20
     * Búsqueda admin: incluye inactivos, busca por nombre y SKU.
     */
    @GetMapping("/productos")
    public ResponseEntity<Page<Producto>> buscarProductos(
            @RequestParam(defaultValue = "") String q,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {

        Pageable pageable = PaginacionUtil.construir(page, size, PaginacionUtil.MAX_SIZE_ADMIN);
        return ResponseEntity.ok(cataloService.buscarParaAdmin(q, pageable));
    }
    /**
     * GET /api/admin/productos/{id}
     * Detalle completo de un producto para el panel admin (incluye inactivos).
     * Usado al cargar el formulario de edición.
     */
    @GetMapping("/productos/{id}")
    public ResponseEntity<Producto> obtenerProducto(@PathVariable UUID id) {
        return ResponseEntity.ok(cataloService.obtenerProductoAdmin(id));
    }
    /**
     * POST /api/admin/productos
     * Crea un nuevo producto en el catálogo.
     */
    @PostMapping("/productos")
    public ResponseEntity<Producto> crearProducto(
            @Valid @RequestBody CrearProductoRequest request) {

        Producto creado = cataloService.crearProducto(
                request.categoriaId(),
                request.nombre(),
                request.descripcion(),
                request.sku(),
                request.imagenUrl(),
                request.tipoUnidad(),
                request.precioCosto(),
                request.precioVenta(),
                request.stockInicial(),
                request.stockMinimo(),
                request.permiteCorte(),
                request.tarifaIva());

        return ResponseEntity.status(HttpStatus.CREATED).body(creado);
    }

    /**
     * PUT /api/admin/productos/{id}
     * Actualiza datos comerciales de un producto.
     */
    @PutMapping("/productos/{id}")
    public ResponseEntity<Producto> actualizarProducto(
            @PathVariable UUID id,
            @Valid @RequestBody ActualizarProductoRequest request) {

        return ResponseEntity.ok(cataloService.actualizarProducto(
                id,
                request.nombre(),
                request.descripcion(),
                request.imagenUrl(),
                request.precioCosto(),
                request.precioVenta(),
                request.stockMinimo(),
                request.permiteCorte(),
                request.tarifaIva()));
    }

    /**
     * DELETE /api/admin/productos/{id}
     * Borrado lógico: desactiva el producto (activo = false).
     * Nunca elimina físicamente para preservar historial de pedidos.
     */
    @DeleteMapping("/productos/{id}")
    public ResponseEntity<Void> desactivarProducto(@PathVariable UUID id) {
        cataloService.desactivarProducto(id);
        return ResponseEntity.noContent().build();
    }

    // ═══════════════════════════════════════════════════════════
    // GESTIÓN DE CATEGORÍAS
    // ═══════════════════════════════════════════════════════════

    /**
     * GET /api/admin/categorias
     * Todas las categorías activas incluyendo las sin productos.
     */
    @GetMapping("/categorias")
    public ResponseEntity<List<Categoria>> listarCategorias() {
        return ResponseEntity.ok(cataloService.listarTodasCategorias());
    }
    /**
     * PUT /api/admin/categorias/{id}
     * Actualiza nombre y descripción de una categoría.
     */
    @PutMapping("/categorias/{id}")
    public ResponseEntity<Categoria> actualizarCategoria(
            @PathVariable Long id,
            @Valid @RequestBody CrearCategoriaRequest request) {

        return ResponseEntity.ok(cataloService.actualizarCategoria(
                id, request.nombre(), request.descripcion()));
    }
    /**
     * POST /api/admin/categorias
     * Crea una nueva categoría. El slug se genera automáticamente.
     */
    @PostMapping("/categorias")
    public ResponseEntity<Categoria> crearCategoria(
            @Valid @RequestBody CrearCategoriaRequest request) {

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(cataloService.crearCategoria(
                        request.nombre(), request.descripcion()));
    }

    /**
     * DELETE /api/admin/categorias/{id}
     * Borrado lógico de la categoría.
     */
    @DeleteMapping("/categorias/{id}")
    public ResponseEntity<Void> desactivarCategoria(@PathVariable Long id) {
        cataloService.desactivarCategoria(id);
        return ResponseEntity.noContent().build();
    }

    // ═══════════════════════════════════════════════════════════
    // GESTIÓN DE INVENTARIO Y MERMAS
    // ═══════════════════════════════════════════════════════════

    /**
     * PATCH /api/admin/inventario/{productoId}/ajuste
     * Ajuste manual de stock tras un recuento físico.
     * Si el nuevo stock es menor, registra la diferencia como merma automática.
     */
    @PatchMapping("/inventario/{productoId}/ajuste")
    public ResponseEntity<Producto> ajustarStock(
            @PathVariable UUID productoId,
            @Valid @RequestBody AjusteStockRequest request,
            @RequestAttribute("usuarioId") UUID adminId) {

        return ResponseEntity.ok(inventarioService.ajustarStockManual(
                productoId,
                request.nuevoStock(),
                request.motivo(),
                adminId));
    }

    /**
     * POST /api/admin/inventario/{productoId}/merma
     * Registra una merma explícita y descuenta del stock.
     */
    @PostMapping("/inventario/{productoId}/merma")
    public ResponseEntity<Merma> registrarMerma(
            @PathVariable UUID productoId,
            @Valid @RequestBody MermaRequest request,
            @RequestAttribute("usuarioId") UUID adminId) {

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(inventarioService.registrarMerma(
                        productoId,
                        request.cantidad(),
                        request.motivo(),
                        adminId));
    }

    /**
     * GET /api/admin/inventario/{productoId}/mermas?page=0&size=10
     * Historial de mermas de un producto específico.
     */
    @GetMapping("/inventario/{productoId}/mermas")
    public ResponseEntity<Page<Merma>> historialMermas(
            @PathVariable UUID productoId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {

        Pageable pageable = PaginacionUtil.construir(page, size, PaginacionUtil.MAX_SIZE_ADMIN);
        return ResponseEntity.ok(
                inventarioService.obtenerHistorialMermas(productoId, pageable));
    }

    /**
     * GET /api/admin/inventario/perdida-economica?inicio=...&fin=...
     * Total valorizado de mermas en el período para el reporte financiero.
     */
    @GetMapping("/inventario/perdida-economica")
    public ResponseEntity<BigDecimal> perdidaEconomica(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
            LocalDateTime inicio,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
            LocalDateTime fin) {

        return ResponseEntity.ok(
                inventarioService.calcularPerdidaEconomica(inicio, fin));
    }

    // ═══════════════════════════════════════════════════════════
    // GESTIÓN DE PEDIDOS (PANEL ADMIN)
    // ═══════════════════════════════════════════════════════════

    /**
     * GET /api/admin/pedidos?estado=RECIBIDO&page=0&size=20
     * Lista todos los pedidos filtrados por estado. Estado null = todos.
     */
    @GetMapping("/pedidos")
    public ResponseEntity<Page<PedidoResponse>> listarPedidos(
            @RequestParam(required = false) EstadoPedido estado,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {

        Pageable pageable = PaginacionUtil.construir(page, size, PaginacionUtil.MAX_SIZE_ADMIN);
        return ResponseEntity.ok(pedidoService.listarPedidosAdmin(estado, pageable));
    }

    // ═══════════════════════════════════════════════════════════
    // GESTIÓN DE USUARIOS
    // ═══════════════════════════════════════════════════════════

    /**
     * GET /api/admin/usuarios?busqueda=juan&page=0&size=20
     * Lista clientes registrados con búsqueda opcional por nombre o correo.
     */
    @GetMapping("/usuarios")
    public ResponseEntity<Page<ClienteDTO>> listarClientes(
            @RequestParam(defaultValue = "") String busqueda,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {

        Pageable pageable = PaginacionUtil.construir(page, size, PaginacionUtil.MAX_SIZE_ADMIN);
        return ResponseEntity.ok(usuarioService.listarClientes(busqueda, pageable));
    }

    /**
     * DELETE /api/admin/usuarios/{id}
     * Suspende un usuario (borrado lógico).
     */
    @DeleteMapping("/usuarios/{id}")
    public ResponseEntity<Void> suspenderUsuario(@PathVariable UUID id) {
        usuarioService.desactivarUsuario(id);
        return ResponseEntity.noContent().build();
    }

    // ═══════════════════════════════════════════════════════════
    // RECORDS DE REQUEST
    // ═══════════════════════════════════════════════════════════

    public record CrearProductoRequest(
            @NotNull Long categoriaId,
            @NotBlank String nombre,
            String descripcion,
            @NotBlank String sku,
            String imagenUrl,
            @NotNull TipoUnidad tipoUnidad,
            @NotNull BigDecimal precioCosto,
            @NotNull BigDecimal precioVenta,
            @NotNull BigDecimal stockInicial,
            @NotNull BigDecimal stockMinimo,
            Boolean permiteCorte,
            Integer tarifaIva) {}

    public record ActualizarProductoRequest(
            @NotBlank String nombre,
            String descripcion,
            String imagenUrl,
            @NotNull BigDecimal precioCosto,
            @NotNull BigDecimal precioVenta,
            @NotNull BigDecimal stockMinimo,
            Boolean permiteCorte,
            Integer tarifaIva) {}

    public record CrearCategoriaRequest(
            @NotBlank String nombre,
            String descripcion) {}

    public record AjusteStockRequest(
            @NotNull BigDecimal nuevoStock,
            @NotBlank String motivo) {}

    public record MermaRequest(
            @NotNull BigDecimal cantidad,
            @NotBlank String motivo) {}
    /**
     * Totales agregados del período de ventas, con nombres de campo para el frontend.
     * Construido desde el Object[] posicional que devuelve calcularTotalesPeriodo:
     * [0]=ingresos, [1]=costo, [2]=ganancia, [3]=cashbackEmitido,
     * [4]=cashbackRedimido, [5]=totalPedidos.
     */
    public record TotalesPeriodoResponse(
            BigDecimal totalIngresos,
            BigDecimal totalCosto,
            BigDecimal gananciaBruta,
            BigDecimal cashbackEmitido,
            BigDecimal cashbackRedimido,
            long totalPedidos) {

        public static TotalesPeriodoResponse desde(Object[] r) {
            if (r == null) {
                return new TotalesPeriodoResponse(
                        BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO,
                        BigDecimal.ZERO, BigDecimal.ZERO, 0L);
            }
            return new TotalesPeriodoResponse(
                    aDecimal(r, 0),
                    aDecimal(r, 1),
                    aDecimal(r, 2),
                    aDecimal(r, 3),
                    aDecimal(r, 4),
                    aLong(r, 5));
        }

        private static BigDecimal aDecimal(Object[] r, int i) {
            if (i >= r.length || r[i] == null) return BigDecimal.ZERO;
            return new BigDecimal(r[i].toString());
        }

        private static long aLong(Object[] r, int i) {
            if (i >= r.length || r[i] == null) return 0L;
            return Long.parseLong(r[i].toString().split("\\.")[0]);
        }
    }
}