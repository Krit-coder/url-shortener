package com.krit.urlshortener.ratelimit;

import com.krit.urlshortener.config.AppProperties.Bucket;
import com.krit.urlshortener.exception.RateLimitExceededException;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

// Takes a token, tells the caller how many are left, and stops the request at zero
@Component
@RequiredArgsConstructor
public class RateLimitGuard {

    private final TokenBucketRateLimiter rateLimiter;

    public void check(String id, Bucket bucket, HttpServletResponse response) {
        RateLimitResult result = rateLimiter.tryConsume(id, bucket);
        response.setHeader("X-RateLimit-Limit", String.valueOf(bucket.capacity()));
        response.setHeader("X-RateLimit-Remaining", String.valueOf(result.remaining()));
        if (!result.allowed()) {
            throw new RateLimitExceededException(result.retryAfter());
        }
    }
}
