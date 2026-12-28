package com.krit.urlshortener.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

@ConfigurationProperties("app")
public record AppProperties(String baseUrl, Cache cache) {

    public record Cache(boolean enabled, Duration ttl) {}
}