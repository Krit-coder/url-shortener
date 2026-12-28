package com.krit.urlshortener.cache;

import com.krit.urlshortener.config.AppProperties;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

@Slf4j
@Component
public class UrlCache {

    // Marks a disabled link. Can't be confused with a real URL.
    public static final String GONE = "GONE";
    private static final String KEY_PREFIX = "url:";

    private final StringRedisTemplate redis;
    private final AppProperties.Cache config;
    private final Clock clock;
    private final Counter hits;
    private final Counter misses;
    private final Counter errors;

    public UrlCache(StringRedisTemplate redis, AppProperties properties,
                    Clock clock, MeterRegistry registry) {
        this.redis = redis;
        this.config = properties.cache();
        this.clock = clock;
        this.hits = registry.counter("url.cache", "result", "hit");
        this.misses = registry.counter("url.cache", "result", "miss");
        this.errors = registry.counter("url.cache", "result", "error");
    }

    // The long URL, GONE, or null when the caller must ask MySQL
    public String get(String code) {
        if (!config.enabled()) {
            return null;
        }
        try {
            String value = redis.opsForValue().get(KEY_PREFIX + code);
            (value == null ? misses : hits).increment();
            return value;
        } catch (DataAccessException ex) {
            errors.increment();
            log.warn("Cache read failed, using MySQL: {}", ex.getMessage());
            return null;
        }
    }

    // SET NX: never overwrites a GONE marker
    public void put(String code, String longUrl, Instant expiresAt) {
        Duration ttl = ttlFor(expiresAt);
        if (!config.enabled() || ttl.toMillis() <= 0) {
            return;
        }
        try {
            redis.opsForValue().setIfAbsent(KEY_PREFIX + code, longUrl, ttl);
        } catch (DataAccessException ex) {
            log.warn("Cache write failed: {}", ex.getMessage());
        }
    }

    // Runs only after the database commit succeeded
    @TransactionalEventListener
    public void onDisabled(ShortUrlDisabledEvent event) {
        if (!config.enabled()) {
            return;
        }
        try {
            redis.opsForValue().set(KEY_PREFIX + event.code(), GONE, config.ttl());
        } catch (DataAccessException ex) {
            log.warn("Could not mark '{}' as gone, it may stay cached for up to {}",
                    event.code(), config.ttl());
        }
    }

    // The normal TTL, or the time left if the link expires sooner
    private Duration ttlFor(Instant expiresAt) {
        if (expiresAt == null) {
            return config.ttl();
        }
        Duration timeLeft = Duration.between(clock.instant(), expiresAt);
        return timeLeft.compareTo(config.ttl()) < 0 ? timeLeft : config.ttl();
    }
}