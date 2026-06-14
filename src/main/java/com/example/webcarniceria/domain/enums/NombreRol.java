package com.example.webcarniceria.domain.enums;

/**
 * Roles de seguridad del sistema, alineados con la convención de Spring Security
 * que exige el prefijo "ROLE_" para la evaluación automática de permisos
 * mediante hasRole() / @PreAuthorize.
 *
 * Cada rol representa un nivel de acceso distinto a los endpoints de la API.
 */
public enum NombreRol {

    /**
     * Administrador del negocio.
     * Acceso total: gestión de productos, inventario, pedidos, usuarios,
     * zonas de envío, mermas y configuración general.
     */
    ROLE_ADMIN,

    /**
     * Cliente registrado.
     * Puede navegar el catálogo, crear pedidos, consultar su historial
     * y gestionar su perfil personal.
     */
    ROLE_CUSTOMER,

    /**
     * Repartidor asignado a pedidos.
     * Acceso restringido a: ver pedidos asignados, actualizar estado
     * a EN_CAMINO y ENTREGADO. No puede modificar precios ni inventario.
     */
    ROLE_REPARTIDOR
}