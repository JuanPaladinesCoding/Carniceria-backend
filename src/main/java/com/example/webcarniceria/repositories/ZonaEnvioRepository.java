package com.example.webcarniceria.repositories;

import com.example.webcarniceria.domain.entities.ZonaEnvio;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * Acceso a datos de zonas de envío.
 * Uso principal: cargar las zonas activas en el paso de checkout
 * para que el cliente seleccione su zona de entrega.
 */
@Repository
public interface ZonaEnvioRepository extends JpaRepository<ZonaEnvio, Long> {

    /** Zonas disponibles para mostrar al cliente en el checkout. */
    List<ZonaEnvio> findByActivoTrueOrderByNombreZonaAsc();

    /** Lookup de zona activa al confirmar un pedido — valida que la zona
     *  seleccionada por el cliente siga activa al momento del checkout. */
    Optional<ZonaEnvio> findByIdAndActivoTrue(Long id);
}