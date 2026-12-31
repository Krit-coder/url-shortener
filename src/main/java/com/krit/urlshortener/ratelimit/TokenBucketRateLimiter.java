package com.krit.urlshortener.ratelimit;

import com.krit.urlshortener.config.AppProperties.Bucket;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.List;

@Slf4j
@Component
@SuppressWarnings("rawtypes")
public class TokenBucketRateLimiter {

    private static final String KEY_PREFIX = "ratelimit:";

    private final StringRedisTemplate redis;
    private final RedisScript<List> script;
    private final Counter allowed;
    private final Counter rejected;
    private final Counter errors;

    public TokenBucketRateLimiter(StringRedisTemplate redis, RedisScript<List> tokenBucketScript,
                                  MeterRegistry registry) {
        this.redis = redis;
        this.script = tokenBucketScript;
        this.allowed = registry.counter("rate.limit", "result", "allowed");
        this.rejected = registry.counter("rate.limit", "result", "rejected");
        this.errors = registry.counter("rate.limit", "result", "error");
    }

    public RateLimitResult tryConsume(String id, Bucket bucket) {
        try {
            List<?> reply = redis.execute(script, List.of(KEY_PREFIX + id),
                    String.valueOf(bucket.capacity()),
                    String.valueOf(bucket.refillTokens()),
                    String.valueOf(bucket.refillPeriod().toMillis()));

            boolean ok = number(reply, 0) == 1;
            (ok ? allowed : rejected).increment();
            return new RateLimitResult(ok, number(reply, 1), Duration.ofMillis(number(reply, 2)));
        } catch (DataAccessException ex) {
            // Fail open: without Redis, serving everyone is better than serving no one
            errors.increment();
            log.warn("Rate limiter unavailable, allowing the request: {}", ex.getMessage());
            return new RateLimitResult(true, bucket.capacity(), Duration.ZERO);
        }
    }

    private static long number(List<?> reply, int index) {
        return ((Number) reply.get(index)).longValue();
    }
}
