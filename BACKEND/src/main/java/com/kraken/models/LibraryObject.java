package com.kraken.models;

import lombok.*;
import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import java.util.UUID;
/**
 * Entidad que representa un objeto dentro de la librería del sistema.
 * Esta entidad permite gestionar objetos de librería de manera estructurada, asegurando que cada objeto esté vinculado a una vista y cuente con validaciones
 * obligatorias en sus campos principales.
 */

@Entity
@Table(name = "library_objects")
@Getter
@Setter
public class LibraryObject {

    @Id
    @Column(columnDefinition = "CHAR(36)", updatable = false, nullable = false)
    private String id;

    @NotBlank(message = "El campo 'name' es obligatorio.")
    @Column(name = "name", nullable = false)
    private String name;

    @NotBlank(message = "El campo 'type' es obligatorio.")
    @Column(name = "type", nullable = false)
    private String type;

    @NotBlank(message = "El campo 'value' es obligatorio.")
    @Column(name = "\"value\"", nullable = false)
    private String value;

    @ManyToOne
    @JoinColumn(name = "library_view_id", nullable = false)
    private LibraryView libraryView;

    public LibraryObject() {
    }

    public LibraryObject(String name, String type, String value, LibraryView libraryView) {
        this.name = name;
        this.type = type;
        this.value = value;
        this.libraryView = libraryView;
    }

    // GETTERS y SETTERS
    // public UUID getId() {
    //     return id;
    // }

    // public void setId(UUID id) {
    //     this.id = id;
    // }

    // public String getName() {
    //     return name;
    // }
    // public void setName(String name) {
    //     this.name = name;
    // }

    // public String getType() {
    //     return type;
    // }
    // public void setType(String type) {
    //     this.type = type;
    // }

    // public String getValue() {
    //     return value;
    // }
    // public void setValue(String value) {
    //     this.value = value;
    // }

    public LibraryView getLibraryView() {
        return libraryView;
    }
    
    public void setLibraryView(LibraryView libraryView) {
        this.libraryView = libraryView;
    }

    @PrePersist
    public void prePersist() {
        if (id == null) {
            id = UUID.randomUUID().toString();
        }
    }
}