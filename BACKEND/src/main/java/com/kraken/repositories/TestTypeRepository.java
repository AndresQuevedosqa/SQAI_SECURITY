
package com.kraken.repositories;

import com.kraken.models.TestType;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

import com.kraken.models.TestType;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TestTypeRepository extends JpaRepository<TestType, Long> {
    Optional<TestType> findByName(String name);
    Optional<TestType> findBySlug(String slug);
}

