package com.krit.urlshortener.repository;

import com.krit.urlshortener.entity.ShortUrl;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

public interface ShortUrlRepository extends JpaRepository<ShortUrl, Long> {
    @Transactional(readOnly = true)
    Optional<ShortUrl> findByCode(String code);
}