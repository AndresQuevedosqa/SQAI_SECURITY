package com.kraken.repositories;

import com.kraken.models.ExternalToken;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ExternalTokenRepository extends JpaRepository<ExternalToken, Long> {
}

