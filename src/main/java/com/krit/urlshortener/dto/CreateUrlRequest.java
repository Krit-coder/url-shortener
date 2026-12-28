package com.krit.urlshortener.dto;

import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.Instant;

public record CreateUrlRequest(

        @NotBlank(message = "longUrl is required")
        @Size(max = 2048, message = "longUrl must be at most 2048 characters")
        String longUrl,

        @Pattern(regexp = "^(?![0-9a-zA-Z]{7}$)[0-9a-zA-Z_-]{3,30}$",
                message = "alias must be 3-30 letters, digits, '-' or '_'; a 7-character alias must contain '-' or '_'")
        String alias,

        @Future(message = "expiresAt must be in the future")
        Instant expiresAt
) {}