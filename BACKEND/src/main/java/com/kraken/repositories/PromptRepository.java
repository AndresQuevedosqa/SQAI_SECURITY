package com.kraken.repositories;

import com.kraken.models.Prompt;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;
/**
 * Este repositorio facilita la gestión y búsqueda avanzada de prompts, permitiendo consultas específicas por nombre, creador y rango de fechas,
 * aprovechando las capacidades de Spring Data JPA y consultas personalizadas con JPQL.
 */

@Repository
public interface PromptRepository extends JpaRepository<Prompt, Long> {

        @Query("SELECT p FROM Prompt p WHERE LOWER(p.name) = LOWER(:name) AND p.libraryApplicationId IN :libraryApplicationIds")
        Optional<Prompt> findByNameAndLibraryApplicationIds(@Param("name") String name, @Param("libraryApplicationIds") java.util.List<String> libraryApplicationIds);

    @Query("SELECT p FROM Prompt p " +
            "WHERE (:name IS NULL OR LOWER(p.name) LIKE LOWER(CONCAT('%', :name, '%'))) " +
            "AND (:createdBy IS NULL OR LOWER(p.createdBy.username) LIKE LOWER(CONCAT('%', :createdBy, '%'))) " +
            "AND (:createdFrom IS NULL OR p.createdAt >= :createdFrom) " +
            "AND (:createdTo IS NULL OR p.createdAt < :createdTo)")
    java.util.List<Prompt> searchPrompts(
            @Param("name") String name,
            @Param("createdBy") String createdBy,
            @Param("createdFrom") java.time.LocalDateTime createdFrom,
            @Param("createdTo") java.time.LocalDateTime createdTo
    );

        @Query("SELECT p FROM Prompt p WHERE p.libraryApplicationId IS NULL OR p.libraryApplicationId IN :libraryApplicationIds")
        java.util.List<Prompt> findByLibraryApplicationIdInOrNull(@Param("libraryApplicationIds") java.util.List<String> libraryApplicationIds);

        @Query("SELECT p FROM Prompt p WHERE p.libraryApplicationId IN :libraryApplicationIds")
        java.util.List<Prompt> findByLibraryApplicationIdIn(@Param("libraryApplicationIds") java.util.List<String> libraryApplicationIds);
}
