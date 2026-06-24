package com.kraken.annotations;

import com.kraken.enums.Permission;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * <p>
 * Permite especificar uno o varios valores de {@link Permission} que deben
 * cumplirse antes de ejecutar el elemento anotado. El parámetro {@code requireAll}
 * indica si se exige cumplir todos los permisos (true) o basta con cualquiera de ellos (false).
 * </p>
 */

@Target({ElementType.METHOD, ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
public @interface RequirePermission {
    Permission[] value();
    boolean requireAll() default false; // false = ANY, true = ALL
}