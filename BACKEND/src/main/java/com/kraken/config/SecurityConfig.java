package com.kraken.config;

import com.kraken.repositories.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.Arrays;
import java.util.List;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    /**
     * CORS allowed origins, configurable via env var APP_CORS_ALLOWED_ORIGINS
     * (comma-separated). Falls back to a hardcoded list with legacy AKS/staging
     * hosts plus the centralus SWA used by the F1.9 migration so this code
     * keeps working out of the box even when the env var is not set.
     */
    @Value("${app.cors.allowed-origins:"
            + "http://52.254.100.250,"
            + "http://localhost:8080,"
            + "http://20.7.78.213:8080,"
            + "http://20.7.78.213:443,"
            + "http://172.176.241.231,"
            + "http://localhost:5173,"
            + "http://localhost:8081,"
            + "http://kraken.stage.sqasa.co,"
            + "https://kraken.stage.sqasa.co,"
            + "http://172.200.137.210,"
            + "http://13.92.13.153,"
            + "https://13.92.13.153,"
            + "https://victorious-ocean-060a2ff10.7.azurestaticapps.net"
            + "}")
    private String corsAllowedOrigins;

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http, UserRepository userRepository, Environment environment) throws Exception {
        boolean isTestProfile = Arrays.asList(environment.getActiveProfiles()).contains("test");
        JwtAuthenticationFilter jwtFilter = new JwtAuthenticationFilter(userRepository, isTestProfile);
        RateLimitingFilter rateLimitingFilter = new RateLimitingFilter();
    
        http
            .cors(cors -> cors.configurationSource(corsConfigurationSource()))
            .csrf(csrf -> csrf.disable())
            .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(auth -> auth
                .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                .requestMatchers(HttpMethod.GET, "/actuator/health", "/actuator/health/**").permitAll()
                .requestMatchers("/api/v1/test-automations/logs/stream**").permitAll()
                .requestMatchers(HttpMethod.GET, "/public/uploads/**").permitAll()
                .requestMatchers(HttpMethod.POST, "/api/v1/auth/**", "/api/auth/**", "/auth/**").permitAll()
                .requestMatchers("/error", "/error/**").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/v1/test-automations/report/**").permitAll()
                // FEAT-10: Proteger rutas de knowledge-base y risk-analysis
                .requestMatchers("/api/v1/knowledge-base/**").authenticated()
                .requestMatchers("/api/v1/risk-analysis/**").authenticated()
                .requestMatchers(HttpMethod.GET, "/api/v1/test-automations/**").authenticated()
                .requestMatchers(HttpMethod.POST, "/api/v1/test-automations/**").authenticated()
                .requestMatchers(HttpMethod.DELETE, "/api/v1/test-automations/**").authenticated()
                .requestMatchers(HttpMethod.GET, "/api/v1/test-cases/**").authenticated()
                .requestMatchers(HttpMethod.POST, "/api/v1/test-cases/**").authenticated()
                .requestMatchers(HttpMethod.PUT, "/api/v1/test-cases/**").authenticated()
                .requestMatchers(HttpMethod.DELETE, "/api/v1/test-cases/**").authenticated()
                .requestMatchers("/api/v1/test-case-requests/**").authenticated()
                .requestMatchers(HttpMethod.GET, "/api/v1/services/**").authenticated()
                .requestMatchers(HttpMethod.POST, "/api/v1/services/**").authenticated()
                .requestMatchers(HttpMethod.PUT, "/api/v1/services/**").authenticated()
                .requestMatchers(HttpMethod.DELETE, "/api/v1/services/**").authenticated()
                .requestMatchers(HttpMethod.GET, "/api/v1/test-standard-transversals/**").authenticated()
                .requestMatchers(HttpMethod.POST, "/api/v1/test-standard-transversals/**").authenticated()
                .requestMatchers(HttpMethod.PUT, "/api/v1/test-standard-transversals/**").authenticated()
                .requestMatchers(HttpMethod.DELETE, "/api/v1/test-standard-transversals/**").authenticated()
                .requestMatchers(HttpMethod.GET, "/api/v1/ai-providers/**").authenticated()
                .requestMatchers(HttpMethod.POST, "/api/v1/ai-providers/**").authenticated()
                .requestMatchers(HttpMethod.PUT, "/api/v1/ai-providers/**").authenticated()
                .requestMatchers(HttpMethod.DELETE, "/api/v1/ai-providers/**").authenticated()
                .requestMatchers(HttpMethod.GET, "/api/v1/ai-integrations/**").authenticated()
                .requestMatchers(HttpMethod.POST, "/api/v1/ai-integrations/**").authenticated()
                .requestMatchers(HttpMethod.PUT, "/api/v1/ai-integrations/**").authenticated()
                .requestMatchers(HttpMethod.DELETE, "/api/v1/ai-integrations/**").authenticated()
                .requestMatchers(HttpMethod.GET, "/api/v1/prompts/**").authenticated()
                .requestMatchers(HttpMethod.POST, "/api/v1/prompts/**").authenticated()
                .requestMatchers(HttpMethod.PUT, "/api/v1/prompts/**").authenticated()
                .requestMatchers(HttpMethod.DELETE, "/api/v1/prompts/**").authenticated()
                .requestMatchers(HttpMethod.GET, "/api/v1/test-types/**").authenticated()
                .requestMatchers(HttpMethod.POST, "/api/v1/test-types/**").authenticated()
                .requestMatchers(HttpMethod.PUT, "/api/v1/test-types/**").authenticated()
                .requestMatchers(HttpMethod.DELETE, "/api/v1/test-types/**").authenticated()
                .requestMatchers(HttpMethod.GET, "/api/v1/business-sectors/**").authenticated()
                .requestMatchers(HttpMethod.POST, "/api/v1/business-sectors/**").authenticated()
                .requestMatchers(HttpMethod.PUT, "/api/v1/business-sectors/**").authenticated()
                .requestMatchers(HttpMethod.DELETE, "/api/v1/business-sectors/**").authenticated()
                .requestMatchers(HttpMethod.GET, "/api/v1/external-tokens/**").authenticated()
                .requestMatchers(HttpMethod.POST, "/api/v1/external-tokens/**").authenticated()
                .requestMatchers(HttpMethod.PUT, "/api/v1/external-tokens/**").authenticated()
                .requestMatchers(HttpMethod.DELETE, "/api/v1/external-tokens/**").authenticated()
                .requestMatchers(HttpMethod.GET, "/api/v1/test-case-requests/reports/**").authenticated()
                .requestMatchers(HttpMethod.GET, "/api/v1/notifications/**").authenticated()
                .requestMatchers(HttpMethod.POST, "/api/v1/notifications/**").authenticated()
                .requestMatchers(HttpMethod.PATCH, "/api/v1/notifications/**").authenticated()
                .requestMatchers(HttpMethod.DELETE, "/api/v1/notifications/**").authenticated()
                .anyRequest().authenticated()
            )
            .addFilterBefore(jwtFilter, org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter.class)
            .addFilterBefore(rateLimitingFilter, JwtAuthenticationFilter.class);
    
        return http.build();
    }    

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration config = new CorsConfiguration();
        // Origins se leen de la propiedad app.cors.allowed-origins (env var
        // APP_CORS_ALLOWED_ORIGINS), permitiendo añadir nuevos hosts (QA, PROD,
        // SWAs con hostname distinto) sin tocar el código ni rebuildar la imagen.
        List<String> origins = Arrays.stream(corsAllowedOrigins.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toList();
        config.setAllowedOrigins(origins);
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("Content-Type", "Authorization", "Accept"));
        config.setAllowCredentials(true);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }
}
