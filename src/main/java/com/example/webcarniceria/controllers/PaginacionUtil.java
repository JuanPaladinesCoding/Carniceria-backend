package com.example.webcarniceria.controllers;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

/**
 * Utilidad para construir objetos de paginación de forma segura.
 *
 * Su única responsabilidad es evitar un abuso de memoria: sin un límite
 * máximo en el tamaño de página, un cliente podría pedir ?size=10000000 y
 * forzar al backend a cargar millones de filas en memoria de una sola vez,
 * degradando o tumbando el servidor (un vector de denegación de servicio).
 *
 * Por eso aquí se "recorta" (clamp) el tamaño solicitado a un rango válido:
 * nunca menor que 1 ni mayor que el máximo permitido para ese contexto.
 */
public final class PaginacionUtil {

    /** Tamaño máximo para endpoints públicos (catálogo). Más restrictivo. */
    public static final int MAX_SIZE_PUBLICO = 50;

    /** Tamaño máximo para endpoints de administración. */
    public static final int MAX_SIZE_ADMIN = 100;

    private PaginacionUtil() {
        // Clase de utilidad: no se instancia.
    }

    /**
     * Construye un Pageable validando los parámetros recibidos del cliente.
     *
     * @param page    número de página solicitado (se fuerza a 0 si es negativo)
     * @param size    tamaño solicitado por el cliente
     * @param maxSize tope máximo permitido para este contexto
     * @return un Pageable con valores saneados
     */
    public static Pageable construir(int page, int size, int maxSize) {
        int pageSeguro = Math.max(page, 0);
        int sizeSeguro = Math.min(Math.max(size, 1), maxSize);
        return PageRequest.of(pageSeguro, sizeSeguro);
    }
}