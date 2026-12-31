package com.krit.urlshortener.controller;

import com.krit.urlshortener.analytics.ClickRecorder;
import com.krit.urlshortener.service.RedirectService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;

@RestController
@RequiredArgsConstructor
public class RedirectController {

    private final RedirectService redirectService;
    private final ClickRecorder clickRecorder;

    // The regex keeps paths like /favicon.ico away from the database
    @GetMapping("/{code:[0-9a-zA-Z_-]+}")
    public ResponseEntity<Void> redirect(
            @PathVariable String code,
            @RequestHeader(name = HttpHeaders.REFERER, required = false) String referer,
            HttpMethod method) {

        String longUrl = redirectService.resolve(code);
        if (method == HttpMethod.GET) {                             // HEAD is a check, not a visit
            clickRecorder.record(code, referer);
        }
        return ResponseEntity.status(HttpStatus.FOUND)              // 302
                .location(URI.create(longUrl))
                .cacheControl(CacheControl.noStore())
                .build();
    }
}
