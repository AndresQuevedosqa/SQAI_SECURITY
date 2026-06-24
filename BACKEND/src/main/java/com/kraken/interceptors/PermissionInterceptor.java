package com.kraken.interceptors;

import com.kraken.annotations.RequirePermission;
import com.kraken.enums.Permission;
import com.kraken.services.v1.AclService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@Component
@RequiredArgsConstructor
@Slf4j
public class PermissionInterceptor implements HandlerInterceptor {

    private final AclService aclService;

    @Override
   public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
    if (!(handler instanceof HandlerMethod handlerMethod)) {
        log.debug("Handler is not a HandlerMethod, allowing request");
        return true;
    }

    // Verificar anotación en el método
    RequirePermission methodAnnotation = handlerMethod.getMethodAnnotation(RequirePermission.class);
    
    // Si no hay en el método, verificar en la clase
    RequirePermission classAnnotation = null;
    if (methodAnnotation == null) {
        classAnnotation = handlerMethod.getBeanType().getAnnotation(RequirePermission.class);
    }

    RequirePermission annotation = methodAnnotation != null ? methodAnnotation : classAnnotation;
    
    if (annotation == null) {
        log.debug("No permission annotation found for: {} {}", request.getMethod(), request.getRequestURI());
        return true; // No hay restricción de permisos
    }

    Permission[] requiredPermissions = annotation.value();
    boolean requireAll = annotation.requireAll();
    
    log.info("🔒 Checking permissions for endpoint: {} {} - Required: {} (requireAll: {})", 
            request.getMethod(), request.getRequestURI(), 
            java.util.Arrays.toString(requiredPermissions), requireAll);

    boolean hasAccess;
    if (requireAll) {
        hasAccess = aclService.hasAllPermissions(requiredPermissions);
    } else {
        hasAccess = aclService.hasAnyPermission(requiredPermissions);
    }
    
    log.info("🔓 Access result: {} for permissions: {}", hasAccess ? "✅ GRANTED" : "❌ DENIED", 
            java.util.Arrays.toString(requiredPermissions));

    if (!hasAccess) {
        log.warn("❌ Access DENIED for endpoint: {} {} - Required permissions: {}", 
                request.getMethod(), request.getRequestURI(), java.util.Arrays.toString(requiredPermissions));
        response.setStatus(HttpServletResponse.SC_FORBIDDEN);
        response.setContentType("application/json");
        response.getWriter().write("{\"status\":\"403\",\"error\":\"Access denied\",\"message\":\"Insufficient permissions\"}");
        return false;
    }

    log.info("✅ Access ALLOWED for endpoint: {} {}", request.getMethod(), request.getRequestURI());
    return true;
}
}