package com.krit.urlshortener.repository;

import com.krit.urlshortener.entity.ApiKey;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

public interface ApiKeyRepository extends JpaRepository<ApiKey, Long> {
    @Transactional(readOnly = true)
    Optional<ApiKey> findByKeyHash(String keyHash);
}
