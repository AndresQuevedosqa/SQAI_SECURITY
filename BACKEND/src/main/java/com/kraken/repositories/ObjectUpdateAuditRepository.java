package com.kraken.repositories;
import com.kraken.models.ObjectUpdateAudit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
@Repository
public interface ObjectUpdateAuditRepository extends JpaRepository<ObjectUpdateAudit, String> {
}

