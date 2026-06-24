package com.kraken.config;

import com.kraken.interceptors.PermissionInterceptor;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Configuración web de Spring MVC.
 * <p>
 * Registra el {@link PermissionInterceptor} para todas las rutas bajo <code>/api/v1/**</code>,
 * excluyendo los endpoints de autenticación, salud y públicos.
 * </p>
 */

@Configuration
@RequiredArgsConstructor
public class WebConfig implements WebMvcConfigurer {

    private final PermissionInterceptor permissionInterceptor;

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(permissionInterceptor)
                .addPathPatterns("/api/v1/**")
                .excludePathPatterns(
                    "/api/v1/auth/**",
                    "/api/v1/health/**",
                    "/api/v1/public/**",
                    "/api/v1/acl/health",
                    "/api/v1/acl/info",
                    "/api/v1/acl/permissions",
                    "/api/v1/test-automations/logs/stream**",
                    "/api/v1/test-automations/report/**"
                );
    }
}