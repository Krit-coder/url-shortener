package com.krit.urlshortener.controller;

import com.krit.urlshortener.service.RedirectService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;

@RestController
@RequiredArgsConstructor
public class RedirectController {

    private final RedirectService redirectService;

    // The regex keeps paths like /favicon.ico away from the database
    @GetMapping("/{code:[0-9a-zA-Z_-]+}")
    public ResponseEntity<Void> redirect(@PathVariable String code) {
        return ResponseEntity.status(HttpStatus.FOUND)              // 302
                .location(URI.create(redirectService.resolve(code)))
                .cacheControl(CacheControl.noStore())
                .build();
    }
}