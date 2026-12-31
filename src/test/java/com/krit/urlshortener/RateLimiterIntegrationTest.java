package com.krit.urlshortener;

import com.krit.urlshortener.config.AppProperties.Bucket;
import com.krit.urlshortener.ratelimit.RateLimitResult;
import com.krit.urlshortener.ratelimit.TokenBucketRateLimiter;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;

@IntegrationTest
class RateLimiterIntegrationTest {

    // Refills so slowly that no token comes back during a test
    private static final Bucket TEN_TOKENS = new Bucket(10, 1, Duration.ofHours(1));

    @Autowired TokenBucketRateLimiter rateLimiter;

    @Test
    void allowsTheBurstThenRejects() {
        String id = newId();
        for (int left = 9; left >= 0; left--) {
            RateLimitResult result = rateLimiter.tryConsume(id, TEN_TOKENS);
            assertThat(result.allowed()).isTrue();
            assertThat(result.remaining()).isEqualTo(left);
        }

        RateLimitResult rejected = rateLimiter.tryConsume(id, TEN_TOKENS);

        assertThat(rejected.allowed()).isFalse();
        assertThat(rejected.retryAfter()).isBetween(Duration.ofMinutes(59), Duration.ofHours(1));
    }

    // The reason for Lua: with separate read and write commands, more than 10 would get through
    @Test
    void neverAllowsMoreThanTheCapacityUnderConcurrency() throws Exception {
        String id = newId();
        List<Callable<Boolean>> calls = new ArrayList<>();
        for (int i = 0; i < 200; i++) {
            calls.add(() -> rateLimiter.tryConsume(id, TEN_TOKENS).allowed());
        }

        int allowed = 0;
        try (ExecutorService pool = Executors.newFixedThreadPool(50)) {
            for (Future<Boolean> result : pool.invokeAll(calls)) {
                if (result.get()) {
                    allowed++;
                }
            }
        }

        assertThat(allowed).isEqualTo(10);
    }

    @Test
    void refillsOverTime() throws Exception {
        String id = newId();
        Bucket oneToken = new Bucket(1, 1, Duration.ofMillis(200));

        assertThat(rateLimiter.tryConsume(id, oneToken).allowed()).isTrue();
        assertThat(rateLimiter.tryConsume(id, oneToken).allowed()).isFalse();
        Thread.sleep(300);
        assertThat(rateLimiter.tryConsume(id, oneToken).allowed()).isTrue();
    }

    @Test
    void callersHaveSeparateBuckets() {
        String noisy = newId();
        for (int i = 0; i < 11; i++) {
            rateLimiter.tryConsume(noisy, TEN_TOKENS);
        }

        assertThat(rateLimiter.tryConsume(noisy, TEN_TOKENS).allowed()).isFalse();
        assertThat(rateLimiter.tryConsume(newId(), TEN_TOKENS).allowed()).isTrue();
    }

    private static String newId() {
        return "test:" + UUID.randomUUID();
    }
}
