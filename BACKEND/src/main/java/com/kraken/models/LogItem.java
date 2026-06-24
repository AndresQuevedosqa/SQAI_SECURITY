/**
 * Clase que representa un ítem de log dentro del sistema.
 * Esta clase funciona como un modelo simple (POJO) para transportar información
 * de logs dentro del sistema, facilitando la trazabilidad y el análisis de eventos.
 */
package com.kraken.models;

public class LogItem {
    private int id;
    private String nombre;
    private String titulo;
    private String fechaCreacion;
    private String respuesta;

    public int getId() {
        return id;
    }
    public void setId(int id) {
        this.id = id;
    }

    public String getNombre() {
        return nombre;
    }
    public void setNombre(String nombre) {
        this.nombre = nombre;
    }

    public String getTitulo() {
        return titulo;
    }
    public void setTitulo(String titulo) {
        this.titulo = titulo;
    }

    public String getFechaCreacion() {
        return fechaCreacion;
    }
    public void setFechaCreacion(String fechaCreacion) {
        this.fechaCreacion = fechaCreacion;
    }

    public String getRespuesta() {
        return respuesta;
    }
    public void setRespuesta(String respuesta) {
        this.respuesta = respuesta;
    }
}