package com.krit.urlshortener.analytics;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDate;

@Slf4j
@Component
public class ClickRecorder {

    static final String PENDING_KEY = "clicks:pending";

    private final StringRedisTemplate redis;
    private final Clock clock;
    private final Counter lost;

    public ClickRecorder(StringRedisTemplate redis, Clock clock, MeterRegistry registry) {
        this.redis = redis;
        this.clock = clock;
        this.lost = registry.counter("clicks.lost");
    }

    // One HINCRBY in Redis; MySQL is updated later by ClickFlushJob
    public void record(String code, String referer) {
        ClickKey key = new ClickKey(code, LocalDate.now(clock), ClickKey.referrerHost(referer));
        try {
            redis.opsForHash().increment(PENDING_KEY, key.toField(), 1);
        } catch (DataAccessException ex) {
            lost.increment();                                      // a visitor must never see an error for this
            log.warn("Click on '{}' was not counted: {}", code, ex.getMessage());
        }
    }
}
