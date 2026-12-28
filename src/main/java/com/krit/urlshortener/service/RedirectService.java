package com.krit.urlshortener.service;

import com.krit.urlshortener.entity.ShortUrl;
import com.krit.urlshortener.exception.ShortUrlGoneException;
import com.krit.urlshortener.exception.ShortUrlNotFoundException;
import com.krit.urlshortener.repository.ShortUrlRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;

@Service
@RequiredArgsConstructor
public class RedirectService {

    private final ShortUrlRepository repository;
    private final Clock clock;

    @Transactional(readOnly = true)
    public String resolve(String code) {
        ShortUrl url = repository.findByCode(code)
                .orElseThrow(() -> new ShortUrlNotFoundException(code));

        if (!url.isActive(Instant.now(clock))) {
            throw new ShortUrlGoneException(code);
        }
        return url.getLongUrl();
    }
}