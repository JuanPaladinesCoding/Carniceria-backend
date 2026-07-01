package com.example.webcarniceria.repositories;

import com.example.webcarniceria.domain.entities.Factura;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface FacturaRepository extends JpaRepository<Factura, UUID> {

    /** Cuenta cuántas facturas existen, para generar el siguiente secuencial. */
    long count();

    /** Busca la factura asociada a un pedido (para no duplicar al confirmar). */
    Optional<Factura> findByPedidoId(UUID pedidoId);

    /** Lista paginada de facturas, más recientes primero. */
    Page<Factura> findAllByOrderByFechaEmisionDesc(Pageable pageable);
}