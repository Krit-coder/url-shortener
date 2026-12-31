package com.krit.urlshortener.controller;

import com.krit.urlshortener.auth.ApiKeyInterceptor;
import com.krit.urlshortener.dto.ClickStatsResponse;
import com.krit.urlshortener.dto.CreateUrlRequest;
import com.krit.urlshortener.dto.ShortUrlResponse;
import com.krit.urlshortener.service.UrlService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;

// Every method here needs an API key: ApiKeyInterceptor sets the owner ID
@RestController
@RequestMapping("/api/urls")
@RequiredArgsConstructor
public class UrlController {

    private final UrlService urlService;

    @PostMapping
    public ResponseEntity<ShortUrlResponse> create(
            @Valid @RequestBody CreateUrlRequest request,
            @RequestAttribute(ApiKeyInterceptor.OWNER_ID) Long ownerId) {

        ShortUrlResponse response = urlService.create(request, ownerId);
        return ResponseEntity.created(URI.create(response.shortUrl())).body(response);   // 201 + Location
    }

    @GetMapping("/{code}/stats")
    public ClickStatsResponse stats(@PathVariable String code,
                                    @RequestAttribute(ApiKeyInterceptor.OWNER_ID) Long ownerId) {
        return urlService.stats(code, ownerId);
    }

    @DeleteMapping("/{code}")
    public ResponseEntity<Void> disable(@PathVariable String code,
                                        @RequestAttribute(ApiKeyInterceptor.OWNER_ID) Long ownerId) {
        urlService.disable(code, ownerId);
        return ResponseEntity.noContent().build();                 // 204
    }
}
