package com.example.webcarniceria.controllers;

import com.example.webcarniceria.domain.entities.CashbackTransaccion;
import com.example.webcarniceria.domain.enums.TipoCashback;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import com.example.webcarniceria.repositories.CashbackTransaccionRepository;
import com.example.webcarniceria.repositories.UsuarioRepository;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Endpoints del wallet de cashback del cliente autenticado.
 *
 * El cashback se acumula cuando un pedido se marca ENTREGADO (1% del total real)
 * y se redime al pagar. Estos endpoints son de SOLO LECTURA: muestran el saldo
 * y el historial. La acumulación/redención ocurre en el flujo de pedidos.
 *
 * Para una cuenta recién creada, el saldo es 0 y el historial está vacío
 * (que es lo correcto — antes el frontend mostraba datos simulados).
 *
 * Base path: /api/cashback
 */
@RestController
@RequestMapping("/api/cashback")
@RequiredArgsConstructor
public class CashbackController {

    private final CashbackTransaccionRepository cashbackRepository;
    private final UsuarioRepository usuarioRepository;

    /**
     * GET /api/cashback/saldo
     * Devuelve el saldo de cashback disponible del usuario autenticado.
     */
    @GetMapping("/saldo")
    @PreAuthorize("hasRole('CUSTOMER') or hasRole('ADMIN')")
    public ResponseEntity<SaldoDTO> miSaldo(
            Authentication authentication) {

        UUID usuarioId = extraerUsuarioId(authentication);
        if (usuarioId == null) {
            return ResponseEntity.ok(new SaldoDTO(BigDecimal.ZERO));
        }
        BigDecimal saldo = usuarioRepository.findSaldoCashbackById(usuarioId)
                .orElse(BigDecimal.ZERO);
        return ResponseEntity.ok(new SaldoDTO(saldo));
    }

    /**
     * GET /api/cashback/historial?page=0&size=20
     * Historial de movimientos de cashback del usuario autenticado,
     * más reciente primero.
     */
    @GetMapping("/historial")
    @PreAuthorize("hasRole('CUSTOMER') or hasRole('ADMIN')")
    public ResponseEntity<List<MovimientoDTO>> miHistorial(
            Authentication authentication,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {

        UUID usuarioId = extraerUsuarioId(authentication);
        if (usuarioId == null) {
            return ResponseEntity.ok(List.of());
        }
        Pageable pageable = PageRequest.of(Math.max(0, page), Math.min(Math.max(1, size), 100));
        Page<CashbackTransaccion> pagina =
                cashbackRepository.findByUsuarioIdOrderByFechaDesc(usuarioId, pageable);
        return ResponseEntity.ok(pagina.map(MovimientoDTO::from).getContent());
    }

    /**
     * Extrae el UUID del usuario desde el principal del token JWT.
     *
     * El JwtAuthFilter pone el usuarioId (UUID en texto) como principal del
     * Authentication, NO un UserDetails. Antes este método recibía un
     * UserDetails que con este filtro siempre llegaba null: por eso miSaldo
     * devolvía 0 y miHistorial lista vacía aunque el usuario tuviera saldo.
     */
    private UUID extraerUsuarioId(Authentication authentication) {
        if (authentication == null || authentication.getName() == null) return null;
        try {
            return UUID.fromString(authentication.getName());
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    // ── DTOs ───────────────────────────────────────────────────

    public record SaldoDTO(BigDecimal saldo) {}

    /**
     * Movimiento de cashback en el formato que consume el frontend.
     * El tipo se traduce a CREDITO/DEBITO: GANADO y un AJUSTE_ADMIN positivo
     * son CREDITO; REDIMIDO y un AJUSTE_ADMIN negativo son DEBITO.
     */
    public record MovimientoDTO(
            LocalDateTime fecha,
            String descripcion,
            BigDecimal monto,
            String tipo) {

        public static MovimientoDTO from(CashbackTransaccion t) {
            boolean esCredito;
            if (t.getTipo() == TipoCashback.GANADO) {
                esCredito = true;
            } else if (t.getTipo() == TipoCashback.REDIMIDO) {
                esCredito = false;
            } else { // AJUSTE_ADMIN: el signo del monto decide
                esCredito = t.getMonto().compareTo(BigDecimal.ZERO) >= 0;
            }
            return new MovimientoDTO(
                    t.getFecha(),
                    t.getDescripcion(),
                    t.getMonto().abs(),
                    esCredito ? "CREDITO" : "DEBITO");
        }
    }
}