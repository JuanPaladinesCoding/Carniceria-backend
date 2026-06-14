package com.example.webcarniceria.controllers;

import com.example.webcarniceria.domain.entities.Usuario;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import com.example.webcarniceria.services.UsuarioService;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Endpoints del perfil del usuario autenticado (no admin).
 * Permite al cliente consultar y actualizar sus propios datos, y cambiar
 * su contraseña.
 *
 * Base path: /api/usuarios
 *
 * NOTA SOBRE AUTENTICACIÓN (importante):
 * El JwtAuthFilter coloca el usuarioId (UUID en texto) como PRINCIPAL del
 * Authentication —es un String, NO un objeto UserDetails—. Por eso aquí
 * leemos el usuario con authentication.getName(), que devuelve ese String.
 *
 * Usar @AuthenticationPrincipal UserDetails NO funciona con este filtro:
 * el principal no es un UserDetails, así que llegaría null y el endpoint
 * respondería 401 a un usuario perfectamente autenticado. (Ese era el bug
 * que deslogueaba al cliente al entrar al checkout.)
 *
 * La ruta /api/usuarios/** ya queda protegida por SecurityConfig con
 * .anyRequest().authenticated(), de modo que solo llega aquí quien tenga
 * un token válido; no hace falta @PreAuthorize por rol.
 */
@RestController
@RequestMapping("/api/usuarios")
@RequiredArgsConstructor
public class UsuarioController {

    private final UsuarioService usuarioService;

    /**
     * Extrae el UUID del usuario autenticado desde el principal de Spring
     * Security. Devuelve null si la autenticación no es válida (el llamador
     * debe responder 401 en ese caso).
     */
    private UUID extraerUsuarioId(Authentication authentication) {
        if (authentication == null || authentication.getName() == null) {
            return null;
        }
        try {
            return UUID.fromString(authentication.getName());
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    /**
     * GET /api/usuarios/perfil
     * Devuelve los datos del usuario autenticado. Nunca incluye el hash
     * de la contraseña (se devuelve un DTO, no la entidad).
     */
    @GetMapping("/perfil")
    public ResponseEntity<PerfilDTO> miPerfil(Authentication authentication) {

        UUID usuarioId = extraerUsuarioId(authentication);
        if (usuarioId == null) {
            return ResponseEntity.status(401).build();
        }

        Usuario u = usuarioService.obtenerPorId(usuarioId);
        return ResponseEntity.ok(PerfilDTO.from(u));
    }

    /**
     * PUT /api/usuarios/perfil
     * Actualiza nombre, apellido y teléfono del usuario autenticado.
     * El correo no se puede cambiar (es el identificador de login) y la
     * contraseña tiene su propio endpoint.
     */
    @PutMapping("/perfil")
    public ResponseEntity<PerfilDTO> actualizarPerfil(
            Authentication authentication,
            @Valid @RequestBody ActualizarPerfilRequest request) {

        UUID usuarioId = extraerUsuarioId(authentication);
        if (usuarioId == null) {
            return ResponseEntity.status(401).build();
        }

        Usuario actualizado = usuarioService.actualizarPerfil(
                usuarioId,
                request.nombre(),
                request.apellido(),
                request.telefono());

        return ResponseEntity.ok(PerfilDTO.from(actualizado));
    }

    /**
     * PUT /api/usuarios/contrasena
     * Cambia la contraseña del usuario autenticado. El servicio valida que
     * la contraseña actual sea correcta antes de aplicar la nueva; si no lo
     * es, lanza IllegalArgumentException (se traduce a 400/409 por el
     * manejador global de excepciones).
     */
    @PutMapping("/contrasena")
    public ResponseEntity<Void> cambiarContrasena(
            Authentication authentication,
            @Valid @RequestBody CambiarContrasenaRequest request) {

        UUID usuarioId = extraerUsuarioId(authentication);
        if (usuarioId == null) {
            return ResponseEntity.status(401).build();
        }

        usuarioService.cambiarContrasena(
                usuarioId,
                request.contrasenaActual(),
                request.contrasenaNueva());

        return ResponseEntity.noContent().build();
    }

    // ── DTOs de request ────────────────────────────────────────

    /**
     * Cuerpo para actualizar el perfil. El teléfono es opcional; nombre y
     * apellido son obligatorios.
     */
    public record ActualizarPerfilRequest(
            @NotBlank(message = "El nombre es obligatorio") String nombre,
            @NotBlank(message = "El apellido es obligatorio") String apellido,
            String telefono) {
    }

    /**
     * Cuerpo para cambiar la contraseña. La nueva debe tener al menos 8
     * caracteres (misma regla que el registro).
     */
    public record CambiarContrasenaRequest(
            @NotBlank(message = "Debes ingresar tu contraseña actual")
            String contrasenaActual,
            @NotBlank(message = "La nueva contraseña es obligatoria")
            @Size(min = 8, message = "La nueva contraseña debe tener al menos 8 caracteres")
            String contrasenaNueva) {
    }

    // ── DTO de respuesta ───────────────────────────────────────

    /**
     * Vista del perfil propio. Combina nombre + apellido en "nombreCompleto"
     * para conveniencia del frontend, y nunca expone datos sensibles.
     */
    public record PerfilDTO(
            UUID id,
            String nombre,
            String apellido,
            String nombreCompleto,
            String correo,
            String telefono,
            BigDecimal cashback) {

        public static PerfilDTO from(Usuario u) {
            String nombre = u.getNombre() != null ? u.getNombre() : "";
            String apellido = u.getApellido() != null ? u.getApellido() : "";
            return new PerfilDTO(
                    u.getId(),
                    nombre,
                    apellido,
                    (nombre + " " + apellido).trim(),
                    u.getCorreoElectronico(),
                    u.getTelefono(),
                    u.getSaldoCashback());
        }
    }
}