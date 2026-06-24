package com.kraken.utilities;

import com.kraken.models.User;
import com.kraken.services.v1.TokenService;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.security.Keys;
import org.springframework.stereotype.Component;

import java.security.Key;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Utilidad para la generación de tokens JWT (JSON Web Token).
 * Esta clase proporciona un metodo sencillo para crear tokens firmados con algoritmo HS256, que pueden ser utilizados en la autenticación y autorización de usuarios dentro de la aplicación.
 */

@Component
public class JwtUtil {

    private static final String SECRET_KEY = "rjA60ixFSb8UfCv5tZMBQ4HmrpYp07izYe5U5d9w83aRLaJLk42QLsfXagc6DwWl";

    public String generateToken(String username, String role, int tokenVersion) {
        Key key = Keys.hmacShaKeyFor(SECRET_KEY.getBytes());
        long now = System.currentTimeMillis();
        long expire = now + 3600000; // 1 hora
        String jti = UUID.randomUUID().toString();

        Map<String, Object> claims = new HashMap<>();
        claims.put("roles", List.of(role)); // Se guarda el rol de usuario
        claims.put("tokenVersion", tokenVersion); // Se guarda la versión del token
        // Emitir crossOrgAccess solo para SUPERADMIN
        if ("SUPERADMIN".equalsIgnoreCase(role)) {
            claims.put("crossOrgAccess", true);
        }

        return Jwts.builder()
                .setClaims(claims)
                .setSubject(username)
                .setIssuedAt(new Date(now))
                .setExpiration(new Date(expire))
                .signWith(key, SignatureAlgorithm.HS256)
                .compact();
    }
}
