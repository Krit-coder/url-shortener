package com.krit.urlshortener;

import com.krit.urlshortener.auth.ApiKeyService;
import com.krit.urlshortener.cache.UrlCache;
import com.krit.urlshortener.dto.CreateUrlRequest;
import com.krit.urlshortener.exception.ShortUrlGoneException;
import com.krit.urlshortener.service.RedirectService;
import com.krit.urlshortener.service.UrlService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@IntegrationTest
class RedirectCacheIntegrationTest {

    private static final String LONG_URL = "https://example.com";

    @Autowired UrlService urlService;
    @Autowired RedirectService redirectService;
    @Autowired UrlCache urlCache;
    @Autowired StringRedisTemplate redis;
    @Autowired ApiKeyService apiKeyService;

    private Long ownerId;

    @BeforeEach
    void createOwner() {
        ownerId = apiKeyService.create("cache-test").id();
    }

    @Test
    void firstRedirectStoresTheLinkWithATtl() {
        create("cache-first", null);

        assertThat(redirectService.resolve("cache-first")).isEqualTo(LONG_URL);

        assertThat(redis.opsForValue().get("url:cache-first")).isEqualTo(LONG_URL);
        assertThat(redis.getExpire("url:cache-first")).isBetween(1L, 600L);
    }

    @Test
    void cacheEntryNeverOutlivesTheLink() {
        create("cache-expiring", Instant.now().plusSeconds(60));

        redirectService.resolve("cache-expiring");

        assertThat(redis.getExpire("url:cache-expiring")).isBetween(1L, 60L);
    }

    @Test
    void slowReaderCannotBringBackADisabledLink() {
        create("cache-race", null);
        redirectService.resolve("cache-race");

        urlService.disable("cache-race", ownerId);
        urlCache.put("cache-race", LONG_URL, null);      // the late write from request A

        assertThatThrownBy(() -> redirectService.resolve("cache-race"))
                .isInstanceOf(ShortUrlGoneException.class);
    }

    private void create(String alias, Instant expiresAt) {
        urlService.create(new CreateUrlRequest(LONG_URL, alias, expiresAt), ownerId);
    }
}