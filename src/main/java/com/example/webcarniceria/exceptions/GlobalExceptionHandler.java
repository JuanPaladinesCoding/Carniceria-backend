package com.example.webcarniceria.exceptions;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

/**
 * Intercepta todas las excepciones del sistema y las convierte en
 * respuestas JSON estructuradas con código HTTP apropiado.
 *
 * Sin este handler, Spring Boot devuelve stack traces en HTML —
 * inaceptable para una API REST y un riesgo de seguridad en producción.
 *
 * Formato de respuesta de error:
 * {
 *   "timestamp": "2025-06-10T14:30:00",
 *   "status": 404,
 *   "error": "Not Found",
 *   "mensaje": "Producto no encontrado con id: '...'",
 *   "path": (vacío — Spring lo agrega automáticamente si se configura)
 * }
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    // ═══════════════════════════════════════════════════════════
    // 400 — BAD REQUEST
    // ═══════════════════════════════════════════════════════════

    /**
     * Errores de validación de @Valid en los request bodies.
     * Devuelve un mapa con cada campo inválido y su mensaje de error.
     *
     * Ejemplo de respuesta:
     * {
     *   "timestamp": "...",
     *   "status": 400,
     *   "error": "Validación fallida",
     *   "campos": {
     *     "correo": "El formato del correo no es válido",
     *     "contrasena": "La contraseña debe tener al menos 8 caracteres"
     *   }
     * }
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, Object>> manejarValidacion(
            MethodArgumentNotValidException ex) {

        Map<String, String> camposConError = new HashMap<>();
        ex.getBindingResult().getAllErrors().forEach(error -> {
            String campo = ((FieldError) error).getField();
            String mensaje = error.getDefaultMessage();
            camposConError.put(campo, mensaje);
        });

        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(construirRespuesta(
                        HttpStatus.BAD_REQUEST,
                        "Validación fallida",
                        "Revisa los campos con error",
                        camposConError));
    }

    /**
     * Argumentos inválidos de negocio (ej: SKU duplicado, precio de venta < costo).
     */
    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, Object>> manejarArgumentoInvalido(
            IllegalArgumentException ex) {

        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(construirRespuesta(
                        HttpStatus.BAD_REQUEST,
                        "Solicitud inválida",
                        ex.getMessage(),
                        null));
    }

    // ═══════════════════════════════════════════════════════════
    // 401 — UNAUTHORIZED
    // ═══════════════════════════════════════════════════════════

    /**
     * Credenciales incorrectas en el login (correo o contraseña).
     * No se especifica cuál campo es incorrecto — buena práctica de seguridad.
     */
    @ExceptionHandler(BadCredentialsException.class)
    public ResponseEntity<Map<String, Object>> manejarCredencialesInvalidas(
            BadCredentialsException ex) {

        return ResponseEntity
                .status(HttpStatus.UNAUTHORIZED)
                .body(construirRespuesta(
                        HttpStatus.UNAUTHORIZED,
                        "No autorizado",
                        "Correo o contraseña incorrectos.",
                        null));
    }

    /**
     * Usuario suspendido intenta iniciar sesión.
     */
    @ExceptionHandler(DisabledException.class)
    public ResponseEntity<Map<String, Object>> manejarUsuarioSuspendido(
            DisabledException ex) {

        return ResponseEntity
                .status(HttpStatus.UNAUTHORIZED)
                .body(construirRespuesta(
                        HttpStatus.UNAUTHORIZED,
                        "Cuenta suspendida",
                        "Tu cuenta ha sido desactivada. Contacta al administrador.",
                        null));
    }

    // ═══════════════════════════════════════════════════════════
    // 403 — FORBIDDEN
    // ═══════════════════════════════════════════════════════════

    /**
     * Usuario autenticado pero sin permisos para el recurso solicitado.
     * Ej: un CUSTOMER intentando acceder a /api/admin/**
     */
    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<Map<String, Object>> manejarAccesoDenegado(
            AccessDeniedException ex) {

        return ResponseEntity
                .status(HttpStatus.FORBIDDEN)
                .body(construirRespuesta(
                        HttpStatus.FORBIDDEN,
                        "Acceso denegado",
                        "No tienes permisos para realizar esta acción.",
                        null));
    }

    // ═══════════════════════════════════════════════════════════
    // 404 — NOT FOUND
    // ═══════════════════════════════════════════════════════════

    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<Map<String, Object>> manejarNoEncontrado(
            ResourceNotFoundException ex) {

        return ResponseEntity
                .status(HttpStatus.NOT_FOUND)
                .body(construirRespuesta(
                        HttpStatus.NOT_FOUND,
                        "Recurso no encontrado",
                        ex.getMessage(),
                        null));
    }

    // ═══════════════════════════════════════════════════════════
    // 409 — CONFLICT
    // ═══════════════════════════════════════════════════════════

    /**
     * Operaciones inválidas por el estado actual del sistema.
     * Ej: transición de estado inválida en un pedido, stock insuficiente.
     */
    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<Map<String, Object>> manejarEstadoInvalido(
            IllegalStateException ex) {

        return ResponseEntity
                .status(HttpStatus.CONFLICT)
                .body(construirRespuesta(
                        HttpStatus.CONFLICT,
                        "Operación no permitida",
                        ex.getMessage(),
                        null));
    }

    // ═══════════════════════════════════════════════════════════
    // 500 — INTERNAL SERVER ERROR
    // ═══════════════════════════════════════════════════════════

    /**
     * Cualquier excepción no manejada explícitamente.
     * En producción el mensaje interno NO se expone al cliente —
     * solo un mensaje genérico. El detalle se registra en los logs.
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, Object>> manejarErrorGeneral(Exception ex) {
        // Registrar el error completo (con stack trace) en el log del servidor
        // para diagnóstico interno. NUNCA se envía al cliente: la respuesta
        // de abajo solo lleva un mensaje genérico.
        log.error("Excepción no controlada en la API", ex);

        return ResponseEntity
                .status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(construirRespuesta(
                        HttpStatus.INTERNAL_SERVER_ERROR,
                        "Error interno del servidor",
                        "Ocurrió un error inesperado. Por favor intenta de nuevo.",
                        null));
    }

    // ═══════════════════════════════════════════════════════════
    // MÉTODO AUXILIAR
    // ═══════════════════════════════════════════════════════════

    /**
     * Construye el cuerpo de respuesta de error de forma consistente.
     * El campo "campos" solo aparece en errores de validación (@Valid).
     */
    private Map<String, Object> construirRespuesta(HttpStatus status, String error,
                                                   String mensaje, Object campos) {
        Map<String, Object> respuesta = new HashMap<>();
        respuesta.put("timestamp", LocalDateTime.now().toString());
        respuesta.put("status", status.value());
        respuesta.put("error", error);
        respuesta.put("mensaje", mensaje);
        if (campos != null) {
            respuesta.put("campos", campos);
        }
        return respuesta;
    }
}