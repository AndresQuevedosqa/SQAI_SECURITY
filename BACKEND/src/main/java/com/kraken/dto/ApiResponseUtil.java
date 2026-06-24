package com.kraken.dto;

import org.springframework.http.HttpStatus;

public class ApiResponseUtil {
    /**
     * Devuelve un mensaje global en español según el status y el módulo.
     * @param status Código de estado HTTP
     * @param modulo Nombre del módulo o entidad (ej: "prompt")
     * @return Mensaje en español adecuado para el usuario
     */
    public static String getMensajeGlobal(int status, String modulo) {
        switch (status) {
            case 200:
            case 201:
                return "Operación exitosa en " + modulo + ".";
            case 204:
                return "El recurso de " + modulo + " fue eliminado correctamente.";
            case 400:
                return "Solicitud inválida para " + modulo + ". Verifica los datos enviados.";
            case 401:
                return "No autorizado para realizar esta acción en " + modulo + ".";
            case 403:
                return "No tienes permisos suficientes para " + modulo + ".";
            case 404:
                return "No se encontró el recurso solicitado de " + modulo + ".";
            case 409:
                return "Conflicto de datos en " + modulo + ".";
            case 422:
                return "Datos inválidos para " + modulo + ". Corrige los errores e inténtalo de nuevo.";
            case 500:
                return "Error interno del servidor al procesar " + modulo + ".";
            default:
                return "Ocurrió un error al procesar la solicitud en " + modulo + ".";
        }
    }
}
