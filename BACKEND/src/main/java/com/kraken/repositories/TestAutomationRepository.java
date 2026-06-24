package com.kraken.repositories;

import com.kraken.models.TestAutomation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface TestAutomationRepository extends JpaRepository<TestAutomation, String> {

    /* =================== CONSULTAS BÁSICAS =================== */

    List<TestAutomation> findAllByDeletedAtIsNull();

    Optional<TestAutomation> findByIdAndDeletedAtIsNull(String id);


    /* =================== FILTRO POR USUARIO / VISTA =================== */

    List<TestAutomation> findByUserId(@Param("userId") String userId);

    List<TestAutomation> findByLibraryViewId(@Param("viewId") String viewId);


    /* =================== FILTRO POR APLICACIÓN (TENANT) =================== */

    /**
     * Test Case por id + aplicación (tenant) y no eliminado.
     * — Utilizado por el servicio de descarga individual.
     */
    Optional<TestAutomation> findByIdAndLibraryApplication_IdAndDeletedAtIsNull(
            @Param("id") String id,
            @Param("libraryApplicationId") String libraryApplicationId);

    /* =================== OTROS =================== */
    List<TestAutomation> findByLibraryApplication_IdAndDeletedAtIsNull(@Param("libraryApplicationId") String libraryApplicationId);

    /**
     * Variante batch (Reporting Dashboard — Fix A): una sola query con IN sobre
     * todas las aplicaciones del contexto, en lugar de N queries (una por proyecto).
     * El filtrado por fecha/tipo se sigue haciendo en memoria sobre este conjunto
     * ya acotado por tenant (el número de scripts es pequeño).
     */
    List<TestAutomation> findByLibraryApplication_IdInAndDeletedAtIsNull(List<String> libraryApplicationIds);

    /**
     * Reporting Dashboard — Fix A.2: variante SIN filtro de deletedAt, usada solo
     * para resolver los IDs de automations del tenant con los que se filtran las
     * ejecuciones por {@code test_automation_id IN (...)} (preserva exactamente la
     * semántica previa, que incluía ejecuciones de automations soft-deleted).
     */
    List<TestAutomation> findByLibraryApplication_IdIn(List<String> libraryApplicationIds);

    @Query("SELECT t FROM TestAutomation t WHERE t.name = :name AND t.libraryApplication.organizationId = :orgId AND t.deletedAt IS NULL")
    List<TestAutomation> findByNameAndOrganizationIdAndDeletedAtIsNull(@Param("name") String name, @Param("orgId") String orgId);

    @Query("SELECT COUNT(t) FROM TestAutomation t WHERE t.libraryApplication.id = :applicationId")
    long countByApplicationId(@Param("applicationId") String applicationId);

    @Query("SELECT COALESCE(SUM(t.passed), 0) FROM TestAutomation t WHERE t.libraryApplication.id = :applicationId")
    long sumPassedTestAutomationsByApplication(@Param("applicationId") String applicationId);

    @Query("SELECT COALESCE(SUM(t.failed), 0) FROM TestAutomation t WHERE t.libraryApplication.id = :applicationId")
    long sumFailedTestAutomationsByApplication(@Param("applicationId") String applicationId);

}
