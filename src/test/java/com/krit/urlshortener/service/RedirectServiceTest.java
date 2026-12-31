package com.krit.urlshortener.service;

import com.krit.urlshortener.cache.UrlCache;
import com.krit.urlshortener.entity.ShortUrl;
import com.krit.urlshortener.exception.ShortUrlGoneException;
import com.krit.urlshortener.exception.ShortUrlNotFoundException;
import com.krit.urlshortener.repository.ShortUrlRepository;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class RedirectServiceTest {

    private static final Instant NOW = Instant.parse("2027-01-01T10:00:00Z");
    private static final String LONG_URL = "https://example.com";

    private final ShortUrlRepository repository = mock(ShortUrlRepository.class);
    private final UrlCache cache = mock(UrlCache.class);
    private final RedirectService service =
            new RedirectService(repository, cache, Clock.fixed(NOW, ZoneOffset.UTC));

    @Test
    void returnsLongUrlForActiveLink() {
        givenLink(ShortUrl.create(LONG_URL, "demo", NOW.plusSeconds(1), 1L));

        assertThat(service.resolve("demo")).isEqualTo(LONG_URL);
    }

    @Test
    void linkIsGoneAtTheExactExpiryMoment() {
        givenLink(ShortUrl.create(LONG_URL, "demo", NOW, 1L));

        assertThatThrownBy(() -> service.resolve("demo")).isInstanceOf(ShortUrlGoneException.class);
    }

    @Test
    void disabledLinkIsGone() {
        ShortUrl url = ShortUrl.create(LONG_URL, "demo", null, 1L);
        url.disable(NOW.minusSeconds(60));
        givenLink(url);

        assertThatThrownBy(() -> service.resolve("demo")).isInstanceOf(ShortUrlGoneException.class);
    }

    @Test
    void unknownCodeIsNotFound() {
        when(repository.findByCode("nope")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.resolve("nope")).isInstanceOf(ShortUrlNotFoundException.class);
    }

    private void givenLink(ShortUrl url) {
        when(repository.findByCode("demo")).thenReturn(Optional.of(url));
    }

    @Test
    void cacheHitNeverTouchesTheDatabase() {
        when(cache.get("demo")).thenReturn(LONG_URL);

        assertThat(service.resolve("demo")).isEqualTo(LONG_URL);
        verifyNoInteractions(repository);
    }

    @Test
    void cachedTombstoneMeansGone() {
        when(cache.get("demo")).thenReturn(UrlCache.GONE);

        assertThatThrownBy(() -> service.resolve("demo")).isInstanceOf(ShortUrlGoneException.class);
        verifyNoInteractions(repository);
    }
}