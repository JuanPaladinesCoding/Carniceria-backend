package com.example.webcarniceria.controllers;

import com.example.webcarniceria.domain.dto.FacturaResponse;
import com.example.webcarniceria.domain.entities.Factura;
import com.example.webcarniceria.domain.entities.Pedido;
import com.example.webcarniceria.domain.enums.TipoIdentificacion;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import com.example.webcarniceria.services.FacturaService;
import com.example.webcarniceria.services.PedidoService;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.UUID;

/**
 * Endpoints de facturas para el panel de administración.
 * Todos requieren ROLE_ADMIN.
 *
 * Base path: /api/admin/facturas
 */
@RestController
@RequestMapping("/api/admin/facturas")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class FacturaController {

    private final FacturaService facturaService;
    private final PedidoService pedidoService;

    /**
     * GET /api/admin/facturas?page=0&size=20
     * Lista paginada de facturas, más recientes primero.
     */
    @GetMapping
    public ResponseEntity<Page<FacturaResponse>> listar(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {

        Pageable pageable = PageRequest.of(page, size);
        return ResponseEntity.ok(facturaService.listarFacturas(pageable));
    }

    /**
     * GET /api/admin/facturas/{id}
     * Detalle completo de una factura.
     */
    @GetMapping("/{id}")
    public ResponseEntity<FacturaResponse> obtener(@PathVariable UUID id) {
        return ResponseEntity.ok(facturaService.obtenerFactura(id));
    }

    /**
     * POST /api/admin/facturas/regenerar/{pedidoId}
     * Regenera la factura de un pedido con los datos de identificación provistos
     * (cuando un cliente no registrado pide factura con cédula/RUC). Reemplaza
     * la factura de Consumidor Final por una con los datos del comprador.
     */
    @PostMapping("/regenerar/{pedidoId}")
    public ResponseEntity<FacturaResponse> regenerar(
            @PathVariable UUID pedidoId,
            @Valid @RequestBody RegenerarFacturaRequest request) {

        Factura factura = facturaService.regenerarConDatos(
                pedidoId,
                request.tipoIdentificacion(),
                request.numeroIdentificacion(),
                request.razonSocial(),
                request.direccion(),
                request.correo());

        return ResponseEntity.ok(facturaService.obtenerFactura(factura.getId()));
    }

    // ── Record de request ─────────────────────────────────────

    public record RegenerarFacturaRequest(
            @NotNull(message = "El tipo de identificación es obligatorio")
            TipoIdentificacion tipoIdentificacion,

            @NotBlank(message = "El número de identificación es obligatorio")
            String numeroIdentificacion,

            @NotBlank(message = "La razón social / nombre es obligatorio")
            String razonSocial,

            String direccion,
            String correo) {}
}