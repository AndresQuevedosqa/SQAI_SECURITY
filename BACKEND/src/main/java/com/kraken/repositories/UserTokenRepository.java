package com.kraken.repositories;

import com.kraken.models.UserToken;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface UserTokenRepository extends JpaRepository<UserToken, String> {
    Optional<UserToken> findByJtiAndIsValidTrue(String jti);
    void deleteByUserId(String userId);
}