package com.example.webcarniceria.exceptions;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

/**
 * Excepción lanzada cuando un recurso solicitado no existe en la BD.
 * @ResponseStatus mapea automáticamente esta excepción a HTTP 404.
 *
 * Uso en servicios:
 * throw new ResourceNotFoundException("Producto", "id", productoId);
 * → "Producto no encontrado con id: '550e8400-e29b-41d4-a716-446655440000'"
 */
@ResponseStatus(HttpStatus.NOT_FOUND)
public class ResourceNotFoundException extends RuntimeException {

    /**
     * @param recurso   nombre de la entidad (ej: "Producto", "Pedido", "Usuario")
     * @param campo     nombre del campo buscado (ej: "id", "sku", "correo")
     * @param valor     valor que no se encontró
     */
    public ResourceNotFoundException(String recurso, String campo, Object valor) {
        super(String.format("%s no encontrado con %s: '%s'", recurso, campo, valor));
    }

    /**
     * Constructor simplificado para mensajes personalizados.
     */
    public ResourceNotFoundException(String mensaje) {
        super(mensaje);
    }
}