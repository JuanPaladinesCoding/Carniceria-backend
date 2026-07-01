package com.example.webcarniceria.controllers;

import com.example.webcarniceria.config.JwtUtil;
import com.example.webcarniceria.domain.entities.Rol;
import com.example.webcarniceria.domain.entities.Usuario;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.web.bind.annotation.*;
import com.example.webcarniceria.services.UsuarioService;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.Map;

/**
 * Endpoints públicos de autenticación. No requieren JWT.
 * El login autentica con AuthenticationManager y devuelve un JWT firmado.
 *
 * Base path: /api/auth
 */
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final UsuarioService usuarioService;
    private final AuthenticationManager authenticationManager;
    private final JwtUtil jwtUtil;

    /**
     * POST /api/auth/registro
     * Registra un nuevo cliente. Devuelve 201 con el ID asignado.
     */
    @PostMapping("/registro")
    public ResponseEntity<Map<String, Object>> registrar(
            @Valid @RequestBody RegistroRequest request) {

        Usuario nuevo = usuarioService.registrarCliente(
                request.nombre(),
                request.apellido(),
                request.correo(),
                request.contrasena(),
                request.telefono(),
                request.cedula());

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(Map.of(
                        "mensaje", "Usuario registrado exitosamente.",
                        "id", nuevo.getId().toString(),
                        "correo", nuevo.getCorreoElectronico()));
    }

    /**
     * POST /api/auth/login
     * Autentica al usuario con correo y contraseña.
     * Devuelve un JWT firmado con el UUID y el rol del usuario.
     *
     * Response: { "token": "eyJ...", "tipo": "Bearer", "rol": "ROLE_CUSTOMER" }
     */
    @PostMapping("/login")
    public ResponseEntity<Map<String, String>> login(
            @Valid @RequestBody LoginRequest request) {

        // AuthenticationManager verifica credenciales contra la BD usando
        // UserDetailsServiceImpl + BCryptPasswordEncoder
        Authentication auth = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(
                        request.correo(),
                        request.contrasena()));

        // El principal es el UUID del usuario (ver UserDetailsServiceImpl)
        String usuarioId = auth.getName();
        String rol = auth.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .findFirst()
                .orElse("ROLE_CUSTOMER");

        String token = jwtUtil.generarToken(usuarioId, rol);

        return ResponseEntity.ok(Map.of(
                "token", token,
                "tipo", "Bearer",
                "rol", rol));
    }

    // ── Records de request ─────────────────────────────────────

    public record RegistroRequest(
            @NotBlank(message = "El nombre es obligatorio")
            String nombre,

            @NotBlank(message = "El apellido es obligatorio")
            String apellido,

            @NotBlank(message = "El correo es obligatorio")
            @Email(message = "El formato del correo no es válido")
            String correo,

            @NotBlank(message = "La contraseña es obligatoria")
            @Size(min = 8, message = "La contraseña debe tener al menos 8 caracteres")
            String contrasena,

            String telefono,

            @NotBlank(message = "La cédula es obligatoria")
            @Size(min = 10, max = 10, message = "La cédula debe tener 10 dígitos")
            String cedula) {}

    public record LoginRequest(
            @NotBlank String correo,
            @NotBlank String contrasena) {}
}