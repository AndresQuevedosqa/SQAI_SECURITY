package com.kraken.annotations;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marca un endpoint para que su request/response body no sea incluido
 * en los logs de acceso ni en el audit trail. Usar en endpoints que
 * reciben datos sensibles (contraseñas, tokens, PII).
 *
 * Respetado por el filtro de logging y por el ControllerAdvice de FEAT-14
 * al serializar errores en producción.
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface SuppressBodyLog {
}
