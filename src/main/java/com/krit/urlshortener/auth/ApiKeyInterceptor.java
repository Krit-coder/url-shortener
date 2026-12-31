package com.krit.urlshortener.auth;

import com.krit.urlshortener.config.AppProperties;
import com.krit.urlshortener.ratelimit.RateLimitGuard;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

// Runs before the controller: who is calling, and have they called too often?
@Component
@RequiredArgsConstructor
public class ApiKeyInterceptor implements HandlerInterceptor {

    public static final String API_KEY_HEADER = "X-API-Key";
    public static final String OWNER_ID = "ownerId";

    private final ApiKeyService apiKeyService;
    private final RateLimitGuard rateLimitGuard;
    private final AppProperties properties;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        Long ownerId = apiKeyService.authenticate(request.getHeader(API_KEY_HEADER));    // 401
        rateLimitGuard.check("key:" + ownerId, properties.rateLimit().api(), response);  // 429
        request.setAttribute(OWNER_ID, ownerId);
        return true;
    }
}
