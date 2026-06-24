
package com.kraken.utilities;

import com.kraken.models.User;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@RequiredArgsConstructor
@Slf4j
public class SecurityUtils {

    private final CurrentAuthenticatedUserService currentAuthenticatedUserService;

    @Transactional(readOnly = true)
    public User getCurrentAuthenticatedUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        
        if (authentication == null || !authentication.isAuthenticated() || authentication instanceof AnonymousAuthenticationToken) {
            throw new SecurityException("No authenticated user found");
        }

        Object details = authentication.getDetails();
        if (details instanceof User user) {
            return user;
        }

        AuthenticatedUserContext authenticatedUserContext = details instanceof AuthenticatedUserContext context
            ? context
            : new AuthenticatedUserContext(authentication.getName(), null, null);

        String email = authenticatedUserContext.email();
        log.debug("Obteniendo usuario autenticado desde el contexto de seguridad: {}", email);

        User user;
        try {
            user = currentAuthenticatedUserService.loadUser(email, authenticatedUserContext.tokenVersion());
        } catch (UsernameNotFoundException ex) {
            throw ex;
        }

        if (authentication instanceof UsernamePasswordAuthenticationToken authToken) {
            authToken.setDetails(user);
        }

        log.debug("Usuario autenticado: {} con {} roles", user.getUsername(), user.getRoles().size());
        return user;
    }
    
    // Método auxiliar para obtener el email del usuario actual
    public String getCurrentUserEmail() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || authentication instanceof AnonymousAuthenticationToken || !authentication.isAuthenticated()) {
            return null;
        }
        return authentication.getName();
    }
    
    // Método auxiliar para verificar si hay un usuario autenticado
    public boolean isAuthenticated() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        return authentication != null
                && authentication.isAuthenticated()
                && !(authentication instanceof AnonymousAuthenticationToken);
    }

    public record AuthenticatedUserContext(String email, Integer tokenVersion, Boolean crossOrgAccess) {
        public boolean isCrossOrgAccess() {
            return Boolean.TRUE.equals(crossOrgAccess);
        }
    }
}