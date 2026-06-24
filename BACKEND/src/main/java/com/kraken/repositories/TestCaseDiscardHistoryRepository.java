package com.kraken.repositories;

import com.kraken.models.TestCaseDiscardHistory;

import java.time.LocalDateTime;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface TestCaseDiscardHistoryRepository extends JpaRepository <TestCaseDiscardHistory, Long> {
    List <TestCaseDiscardHistory> findByOrganizationId(String organizationId);

    @Query("SELECT t FROM TestCaseDiscardHistory t WHERE t.discardedAt <= :limite")
    List<TestCaseDiscardHistory> findVisible (@Param("limite")LocalDateTime limite);

    @Query("SELECT t FROM TestCaseDiscardHistory t WHERE t.expirationDate <= :limit")
    List<TestCaseDiscardHistory> findByExpirationDateBefore(@Param("limit")LocalDateTime limit);

    List<TestCaseDiscardHistory> findByStatusAndDiscardedAtBefore(String status, LocalDateTime limit);

}
