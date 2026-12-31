package com.krit.urlshortener.service;

import com.krit.urlshortener.analytics.ClickStatsRepository;
import com.krit.urlshortener.cache.ShortUrlDisabledEvent;
import com.krit.urlshortener.config.AppProperties;
import com.krit.urlshortener.dto.ClickStatsResponse;
import com.krit.urlshortener.dto.CreateUrlRequest;
import com.krit.urlshortener.dto.ShortUrlResponse;
import com.krit.urlshortener.entity.ShortUrl;
import com.krit.urlshortener.exception.AliasAlreadyTakenException;
import com.krit.urlshortener.exception.InvalidUrlRequestException;
import com.krit.urlshortener.exception.NotLinkOwnerException;
import com.krit.urlshortener.exception.ShortUrlNotFoundException;
import com.krit.urlshortener.repository.ShortUrlRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.net.URI;
import java.net.URISyntaxException;
import java.time.Clock;
import java.time.Instant;
import java.util.Locale;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class UrlService {

    // Paths the app itself uses, now or later
    private static final Set<String> RESERVED_ALIASES =
            Set.of("api", "actuator", "error", "swagger-ui");

    private final ShortUrlRepository repository;
    private final ClickStatsRepository clickStatsRepository;
    private final ShortCodeGenerator codeGenerator;
    private final AppProperties appProperties;
    private final Clock clock;
    private final ApplicationEventPublisher events;

    @Transactional
    public ShortUrlResponse create(CreateUrlRequest request, Long ownerId) {
        requireWebUrl(request.longUrl());
        requireNotReserved(request.alias());

        ShortUrl url = insert(request, ownerId);
        if (url.getCode() == null) {
            url.assignCode(codeGenerator.generate(url.getId()));   // UPDATE runs at commit
        }
        return ShortUrlResponse.from(url, appProperties.baseUrl());
    }

    @Transactional
    public void disable(String code, Long ownerId) {
        ShortUrl url = findOwned(code, ownerId);
        url.disable(Instant.now(clock));                           // UPDATE runs at commit
        events.publishEvent(new ShortUrlDisabledEvent(code));      // handled after commit
    }

    @Transactional(readOnly = true)
    public ClickStatsResponse stats(String code, Long ownerId) {
        return clickStatsRepository.findStats(findOwned(code, ownerId));
    }

    private ShortUrl findOwned(String code, Long ownerId) {
        ShortUrl url = repository.findByCode(code)
                .orElseThrow(() -> new ShortUrlNotFoundException(code));
        if (!url.isOwnedBy(ownerId)) {
            throw new NotLinkOwnerException(code);
        }
        return url;
    }

    private ShortUrl insert(CreateUrlRequest request, Long ownerId) {
        ShortUrl url = ShortUrl.create(
                request.longUrl(), request.alias(), request.expiresAt(), ownerId);
        try {
            return repository.saveAndFlush(url);                   // INSERT runs now
        } catch (DataIntegrityViolationException ex) {
            if (request.alias() == null) {
                throw ex;                                          // not an alias problem
            }
            throw new AliasAlreadyTakenException(request.alias());
        }
    }

    private void requireWebUrl(String longUrl) {
        try {
            URI uri = new URI(longUrl);
            boolean web = "http".equalsIgnoreCase(uri.getScheme())
                    || "https".equalsIgnoreCase(uri.getScheme());
            if (web && uri.getHost() != null) {
                return;
            }
        } catch (URISyntaxException ignored) {
            // falls through to the same error
        }
        throw new InvalidUrlRequestException("longUrl must be a valid http or https URL");
    }

    private void requireNotReserved(String alias) {
        if (alias != null && RESERVED_ALIASES.contains(alias.toLowerCase(Locale.ROOT))) {
            throw new InvalidUrlRequestException("Alias '" + alias + "' is reserved");
        }
    }
}