package com.krit.urlshortener.ratelimit;

import java.time.Duration;

public record RateLimitResult(boolean allowed, long remaining, Duration retryAfter) {}
