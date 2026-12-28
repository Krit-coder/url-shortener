package com.krit.urlshortener.controller;

import com.krit.urlshortener.dto.CreateUrlRequest;
import com.krit.urlshortener.dto.ShortUrlResponse;
import com.krit.urlshortener.service.UrlService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;

@RestController
@RequestMapping("/api/urls")
@RequiredArgsConstructor
public class UrlController {

    private final UrlService urlService;

    @PostMapping
    public ResponseEntity<ShortUrlResponse> create(@Valid @RequestBody CreateUrlRequest request) {
        ShortUrlResponse response = urlService.create(request);
        return ResponseEntity.created(URI.create(response.shortUrl())).body(response);   // 201 + Location
    }

    @DeleteMapping("/{code}")
    public ResponseEntity<Void> disable(@PathVariable String code) {
        urlService.disable(code);
        return ResponseEntity.noContent().build();                 // 204
    }
}