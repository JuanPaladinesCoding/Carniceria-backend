package com.example.webcarniceria.config;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

/**
 * Utilidad para generar, firmar y validar tokens JWT.
 *
 * El token contiene:
 * - subject: UUID del usuario (no el correo, para no exponer datos personales)
 * - role: rol del usuario para que el filtro evalúe permisos sin ir a la BD
 * - iat: fecha de emisión
 * - exp: fecha de expiración (configurable en application.properties)
 *
 * La clave secreta debe tener al menos 256 bits (32 caracteres) para HS256.
 * Se configura en application.properties: jwt.secret y jwt.expiration-ms
 */
@Component
public class JwtUtil {

    private final SecretKey claveSecreta;
    private final long expiracionMs;

    public JwtUtil(
            @Value("${jwt.secret}") String secret,
            @Value("${jwt.expiration-ms:86400000}") long expiracionMs) {
        // Keys.hmacShaKeyFor exige mínimo 32 bytes — falla en startup si la clave es corta
        this.claveSecreta = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.expiracionMs = expiracionMs;
    }

    /**
     * Genera un token JWT firmado para el usuario autenticado.
     *
     * @param usuarioId UUID del usuario como subject del token
     * @param rol       nombre del rol (ej: "ROLE_ADMIN") embebido en el claim
     */
    public String generarToken(String usuarioId, String rol) {
        return Jwts.builder()
                .subject(usuarioId)
                .claim("rol", rol)
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + expiracionMs))
                .signWith(claveSecreta)
                .compact();
    }

    /**
     * Extrae el subject (UUID del usuario) del token.
     *
     * @throws JwtException si el token es inválido o expiró
     */
    public String extraerUsuarioId(String token) {
        return parsearClaims(token).getSubject();
    }

    /**
     * Extrae el rol embebido en el token.
     */
    public String extraerRol(String token) {
        return parsearClaims(token).get("rol", String.class);
    }

    /**
     * Valida que el token sea auténtico, no esté expirado y esté bien formado.
     */
    public boolean esValido(String token) {
        try {
            parsearClaims(token);
            return true;
        } catch (JwtException | IllegalArgumentException e) {
            return false;
        }
    }

    /**
     * Parsea y verifica la firma del token. Lanza JwtException si es inválido.
     * Es el único punto donde se toca la clave secreta para verificación.
     */
    private Claims parsearClaims(String token) {
        return Jwts.parser()
                .verifyWith(claveSecreta)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }
}