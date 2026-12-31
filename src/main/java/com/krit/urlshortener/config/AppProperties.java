package com.krit.urlshortener.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

@ConfigurationProperties("app")
public record AppProperties(String baseUrl, Cache cache, RateLimit rateLimit) {

    public record Cache(boolean enabled, Duration ttl) {}

    public record RateLimit(Bucket api, Bucket keyCreation) {}

    // capacity = the largest burst; refillTokens per refillPeriod = the long-term rate
    public record Bucket(int capacity, int refillTokens, Duration refillPeriod) {}
}
