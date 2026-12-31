package com.krit.urlshortener.analytics;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

class ClickKeyTest {

    @ParameterizedTest
    @CsvSource(nullValues = "null", value = {
            "null,                                    direct",
            "'',                                      direct",
            "https://www.Google.com/search?q=secret,  google.com",
            "https://news.example.org:8443/a,         news.example.org",
            "not a url,                               other",
            "android-app:something,                   other",
    })
    void keepsOnlyTheHostOfTheReferrer(String referer, String expected) {
        assertThat(ClickKey.referrerHost(referer)).isEqualTo(expected);
    }

    @Test
    void survivesTheRoundTripThroughRedis() {
        ClickKey key = new ClickKey("aB-_9", LocalDate.of(2026, 12, 31), "google.com");

        assertThat(key.toField()).isEqualTo("aB-_9|2026-12-31|google.com");
        assertThat(ClickKey.fromField(key.toField())).isEqualTo(key);
    }
}
