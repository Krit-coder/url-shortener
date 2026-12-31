package com.krit.urlshortener.controller;

import com.krit.urlshortener.auth.ApiKeyService;
import com.krit.urlshortener.config.AppProperties;
import com.krit.urlshortener.dto.ApiKeyResponse;
import com.krit.urlshortener.dto.CreateApiKeyRequest;
import com.krit.urlshortener.ratelimit.RateLimitGuard;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/keys")
@RequiredArgsConstructor
public class ApiKeyController {

    private final ApiKeyService apiKeyService;
    private final RateLimitGuard rateLimitGuard;
    private final AppProperties properties;

    // Limited per IP: with unlimited free keys, a limit per key would mean nothing
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiKeyResponse create(@Valid @RequestBody CreateApiKeyRequest body,
                                 HttpServletRequest request, HttpServletResponse response) {
        rateLimitGuard.check("ip:" + request.getRemoteAddr(),
                properties.rateLimit().keyCreation(), response);
        return apiKeyService.create(body.name());
    }
}
