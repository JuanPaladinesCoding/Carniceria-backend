package com.example.webcarniceria.controllers;

import com.example.webcarniceria.domain.dto.PedidoResponse;
import com.example.webcarniceria.domain.enums.EstadoPedido;
import com.example.webcarniceria.domain.enums.GrosorCorte;
import com.example.webcarniceria.domain.enums.MetodoPago;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;
import com.example.webcarniceria.services.PedidoService;
import com.example.webcarniceria.services.PedidoService.ItemPedidoRequest;
import com.example.webcarniceria.services.PedidoService.ItemPesajeRequest;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/**
 * Endpoints de pedidos para clientes registrados y guest checkout.
 * Los endpoints de gestión admin están en AdminController.
 *
 * Base path: /api/pedidos
 */
@RestController
@RequestMapping("/api/pedidos")
@RequiredArgsConstructor
public class PedidoController {

    private final PedidoService pedidoService;

    /**
     * POST /api/pedidos
     * Crea un nuevo pedido. Accesible para clientes autenticados y guest.
     * Para guest checkout el usuarioId queda null — se lee de los campos del request.
     */
    @PostMapping
    public ResponseEntity<PedidoResponse> crearPedido(
            @Valid @RequestBody CrearPedidoRequest request,
            @AuthenticationPrincipal UserDetails userDetails,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {

        // Si hay sesión activa se extrae el UUID del principal; si es guest, null
        UUID usuarioId = extraerUsuarioId(userDetails);

        List<ItemPedidoRequest> items = request.items().stream()
                .map(i -> new ItemPedidoRequest(
                        i.productoId(),
                        i.cantidad(),
                        i.grosorCorte()))
                .toList();

        // La clave de idempotencia llega en el header "Idempotency-Key" (la
        // genera el frontend al abrir el checkout). Si llega dos veces la misma
        // (doble clic, reintento), el servicio devuelve el pedido ya creado en
        // lugar de duplicarlo.
        PedidoResponse pedido = pedidoService.crearPedido(
                usuarioId,
                request.nombreCliente(),
                request.telefonoCliente(),
                request.direccionEntrega(),
                request.zonaEnvioId(),
                request.bloqueHorario(),
                request.metodoPago(),
                request.cashbackAUtilizar(),
                items,
                idempotencyKey);

        return ResponseEntity.status(HttpStatus.CREATED).body(pedido);
    }

    /**
     * GET /api/pedidos/seguimiento/{codigo}
     * Seguimiento público por código legible. No requiere autenticación.
     * El cliente recibe el código por WhatsApp al confirmar el pedido.
     */
    @GetMapping("/seguimiento/{codigo}")
    public ResponseEntity<PedidoResponse> seguimiento(@PathVariable String codigo) {
        return ResponseEntity.ok(pedidoService.obtenerPorCodigo(codigo));
    }

    /**
     * GET /api/pedidos/mis-pedidos?page=0&size=10
     * Historial del cliente autenticado.
     */
    @GetMapping("/mis-pedidos")
    @PreAuthorize("hasRole('CUSTOMER') or hasRole('ADMIN')")
    public ResponseEntity<Page<PedidoResponse>> misPedidos(
            @AuthenticationPrincipal UserDetails userDetails,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {

        UUID usuarioId = extraerUsuarioId(userDetails);
        Pageable pageable = PageRequest.of(page, size);
        return ResponseEntity.ok(
                pedidoService.listarHistorialCliente(usuarioId, pageable));
    }

    /**
     * GET /api/pedidos/{id}
     * Detalle completo de un pedido. El cliente solo puede ver los suyos.
     */
    @GetMapping("/{id}")
    @PreAuthorize("hasRole('CUSTOMER') or hasRole('ADMIN') or hasRole('REPARTIDOR')")
    public ResponseEntity<PedidoResponse> obtenerPedido(@PathVariable UUID id) {
        return ResponseEntity.ok(pedidoService.obtenerPedidoPorId(id));
    }

    /**
     * POST /api/pedidos/{id}/pesaje
     * El carnicero confirma el peso real de cada ítem.
     * Transiciona el pedido de PENDIENTE_PESAJE a PREPARANDO.
     */
    @PostMapping("/{id}/pesaje")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<PedidoResponse> confirmarPesaje(
            @PathVariable UUID id,
            @RequestBody List<PesajeItemRequest> pesajes) {

        List<ItemPesajeRequest> items = pesajes.stream()
                .map(p -> new ItemPesajeRequest(p.detalleId(), p.cantidadReal()))
                .toList();

        return ResponseEntity.ok(pedidoService.confirmarPesaje(id, items));
    }

    /**
     * PATCH /api/pedidos/{id}/estado
     * Avanza el estado del pedido en el flujo.
     * ADMIN puede avanzar cualquier estado.
     * REPARTIDOR solo puede cambiar a EN_CAMINO o ENTREGADO.
     */
    @PatchMapping("/{id}/estado")
    @PreAuthorize("hasRole('ADMIN') or hasRole('REPARTIDOR')")
    public ResponseEntity<PedidoResponse> avanzarEstado(
            @PathVariable UUID id,
            @RequestBody CambioEstadoRequest request) {

        return ResponseEntity.ok(
                pedidoService.avanzarEstado(id, request.nuevoEstado()));
    }

    // ── Métodos de apoyo ───────────────────────────────────────

    /**
     * Extrae el UUID del usuario autenticado desde el principal de Spring Security.
     * Retorna null si la petición es de un guest no autenticado.
     */
    private UUID extraerUsuarioId(UserDetails userDetails) {
        if (userDetails == null) return null;
        try {
            return UUID.fromString(userDetails.getUsername());
        } catch (IllegalArgumentException e) {
            // Si el username no es UUID (ej: correo), retornar null
            return null;
        }
    }

    // ── Records de request ─────────────────────────────────────

    public record CrearPedidoRequest(
            @NotBlank(message = "El nombre del cliente es obligatorio")
            String nombreCliente,

            @NotBlank(message = "El teléfono es obligatorio")
            String telefonoCliente,

            String direccionEntrega,
            Long zonaEnvioId,
            String bloqueHorario,

            @NotNull(message = "El método de pago es obligatorio")
            MetodoPago metodoPago,

            BigDecimal cashbackAUtilizar,

            @NotEmpty(message = "El pedido debe tener al menos un producto")
            List<ItemRequest> items) {}

    public record ItemRequest(
            @NotNull UUID productoId,
            @NotNull BigDecimal cantidad,
            GrosorCorte grosorCorte) {}

    public record PesajeItemRequest(
            @NotNull Long detalleId,
            @NotNull BigDecimal cantidadReal) {}

    public record CambioEstadoRequest(
            @NotNull EstadoPedido nuevoEstado) {}
}