package com.kraken.config;

import com.kraken.repositories.UserRepository;
import com.kraken.utilities.SecurityUtils.AuthenticatedUserContext;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.util.AntPathMatcher;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.Key;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final UserRepository userRepository;
    private final boolean skipTokenVersionValidation;

    public JwtAuthenticationFilter(UserRepository userRepository, boolean skipTokenVersionValidation) {
        this.userRepository = userRepository;
        this.skipTokenVersionValidation = skipTokenVersionValidation;
    }

    private static final String SECRET_KEY = "rjA60ixFSb8UfCv5tZMBQ4HmrpYp07izYe5U5d9w83aRLaJLk42QLsfXagc6DwWl";

    private static final AntPathMatcher PM = new AntPathMatcher();
    private static final String AUTH_LOGIN_PATTERN = "/api/**/auth/login";
    private static final List<String> PUBLIC = List.of(
            "/api/auth/login",
            "/actuator/health",
            "/actuator/health/**",
            "/error/**"
    );

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) throws ServletException {
        String path = request.getRequestURI();
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) return true;
        if (PM.match(AUTH_LOGIN_PATTERN, path)) return true;
        return PUBLIC.stream().anyMatch(p -> PM.match(p, path));
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain)
            throws ServletException, IOException {

        String authHeader = request.getHeader("Authorization");

        // Sin token -> dejar pasar (anónimo). NO devolver 401 aquí.
        if (!StringUtils.hasText(authHeader) || !authHeader.startsWith("Bearer ")) {
            filterChain.doFilter(request, response);
            return;
        }

        String token = authHeader.substring(7);
        try {
            Key key = Keys.hmacShaKeyFor(SECRET_KEY.getBytes(StandardCharsets.UTF_8));
            Claims claims = Jwts.parserBuilder()
                    .setSigningKey(key)
                    .build()
                    .parseClaimsJws(token)
                    .getBody();

            String username = claims.getSubject();
            Integer tokenVersionFromToken = claims.get("tokenVersion", Integer.class);
            if (tokenVersionFromToken == null) {
                logger.error("Token sin tokenVersion");
                response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                return;
            }
            Integer currentTokenVersion = tokenVersionFromToken;
            if (!skipTokenVersionValidation) {
                currentTokenVersion = userRepository.findTokenVersionByEmail(username)
                        .map(UserRepository.TokenVersionProjection::getTokenVersion)
                        .orElse(null);
                if (currentTokenVersion == null || !currentTokenVersion.equals(tokenVersionFromToken)) {
                    logger.error("TokenVersion inválido o usuario no encontrado");
                    response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                    return;
                }
            }
            Collection<GrantedAuthority> authorities = new ArrayList<>();
            Object rolesClaim = claims.get("roles");
            if (rolesClaim instanceof List<?> roles) {
                for (Object roleObj : roles) {
                    if (roleObj == null) {
                        continue;
                    }
                    String role = String.valueOf(roleObj).trim();
                    if (role.isEmpty()) {
                        continue;
                    }
                    if (role.startsWith("ROLE_")) {
                        authorities.add(new SimpleGrantedAuthority(role));
                    } else {
                        authorities.add(new SimpleGrantedAuthority("ROLE_" + role));
                        authorities.add(new SimpleGrantedAuthority(role));
                    }
                }
            }

            // Extraer crossOrgAccess (puede ser null si no existe el claim)
            Boolean crossOrgAccess = null;
            Object crossOrgAccessClaim = claims.get("crossOrgAccess");
            if (crossOrgAccessClaim instanceof Boolean) {
                crossOrgAccess = (Boolean) crossOrgAccessClaim;
            } else if (crossOrgAccessClaim != null) {
                // Si por alguna razón viene como String o Number
                crossOrgAccess = Boolean.valueOf(crossOrgAccessClaim.toString());
            }

            var authToken = new UsernamePasswordAuthenticationToken(
                    username, null, authorities
            );
            authToken.setDetails(new AuthenticatedUserContext(username, currentTokenVersion, crossOrgAccess));
            SecurityContextHolder.getContext().setAuthentication(authToken);

        } catch (Exception e) {
            logger.error("Error al validar el token JWT: " + e.getMessage());
            // token inválido -> 401
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            return;
        }

        filterChain.doFilter(request, response);
    }
}
