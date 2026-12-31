package com.krit.urlshortener.cache;

import com.krit.urlshortener.config.AppProperties;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.time.Clock;
import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class UrlCacheTest {

    @Test
    void redisFailureIsTreatedAsAMiss() {
        StringRedisTemplate redis = mock(StringRedisTemplate.class);
        when(redis.opsForValue()).thenThrow(new RedisConnectionFailureException("down"));
        AppProperties properties = new AppProperties("http://localhost",
                new AppProperties.Cache(true, Duration.ofMinutes(10)), null);
        UrlCache cache = new UrlCache(redis, properties, Clock.systemUTC(), new SimpleMeterRegistry());

        assertThat(cache.get("demo")).isNull();
        assertThatCode(() -> cache.put("demo", "https://example.com", null)).doesNotThrowAnyException();
    }
}