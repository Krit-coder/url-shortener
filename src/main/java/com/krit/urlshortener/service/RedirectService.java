package com.krit.urlshortener.service;

import com.krit.urlshortener.cache.UrlCache;
import com.krit.urlshortener.entity.ShortUrl;
import com.krit.urlshortener.exception.ShortUrlGoneException;
import com.krit.urlshortener.exception.ShortUrlNotFoundException;
import com.krit.urlshortener.repository.ShortUrlRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;

@Service
@RequiredArgsConstructor
public class RedirectService {

    private final ShortUrlRepository repository;
    private final UrlCache cache;
    private final Clock clock;

    // No @Transactional: it would take a DB connection even on a cache hit
    public String resolve(String code) {
        String cached = cache.get(code);
        if (UrlCache.GONE.equals(cached)) {
            throw new ShortUrlGoneException(code);
        }
        if (cached != null) {
            return cached;
        }

        ShortUrl url = repository.findByCode(code)
                .orElseThrow(() -> new ShortUrlNotFoundException(code));
        if (!url.isActive(Instant.now(clock))) {
            throw new ShortUrlGoneException(code);
        }
        cache.put(code, url.getLongUrl(), url.getExpiresAt());
        return url.getLongUrl();
    }
}