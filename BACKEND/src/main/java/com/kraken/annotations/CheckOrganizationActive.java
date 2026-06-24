package com.kraken.annotations;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Anotación para validar que la organización del usuario actual está activa.
 * Se aplica a métodos de controladores para verificar que la organización a la que pertenece
 * el usuario está activa. Los usuarios con rol ADMIN o SUPER-ADMIN no se ven afectados por esta validación.
 * 
 * Uso:
 * @GetMapping("/{id}")
 * @CheckOrganizationActive
 * @RequirePermission(Permission.USERS_INDEX)
 * public ResponseEntity<UserResponseDTO> getUserById(@PathVariable String id) {
 *     // ...
 * }
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface CheckOrganizationActive {
}
