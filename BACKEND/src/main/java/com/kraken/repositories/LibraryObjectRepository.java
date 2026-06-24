package com.kraken.repositories;

import com.kraken.models.LibraryObject;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
/**
 * Este repositorio facilita la gestión de objetos de librería, permitiendo consultas específicas por aplicación, vista o combinación de ambas, y aprovechando las capacidades
 * de Spring Data JPA para generar automáticamente las consultas basadas en convenciones de nombres.
 */

@Repository
public interface LibraryObjectRepository extends JpaRepository<LibraryObject, String> {

    // Filtra por nombre de la aplicación => libraryObject.view.application.nombre
    List<LibraryObject> findByLibraryView_LibraryApplication_Name(String aplicacion);
    List<LibraryObject> findByLibraryView_LibraryApplication_Id(String applicationId);

    // Filtra por nombre de la vista => libraryObject.view.nombre
    List<LibraryObject> findByLibraryView_Id(String vista);

    // Filtra por aplicación + vista => libraryObject.view.application.nombre AND libraryObject.view.nombre
    List<LibraryObject> findByLibraryView_LibraryApplication_NameAndLibraryView_Id(String aplicacion, String vista);
}