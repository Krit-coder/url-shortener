package com.krit.urlshortener.dto;

// apiKey is shown once, here. Only its hash is stored.
public record ApiKeyResponse(Long id, String name, String apiKey) {}
