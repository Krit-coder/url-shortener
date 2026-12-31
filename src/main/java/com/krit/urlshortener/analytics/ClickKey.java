package com.krit.urlshortener.analytics;

import java.net.URI;
import java.time.LocalDate;
import java.util.Locale;

// What one counter counts: a link, a day (UTC) and where the visitor came from
public record ClickKey(String code, LocalDate date, String referrer) {

    static final String DIRECT = "direct";
    static final String OTHER = "other";
    private static final int MAX_REFERRER_LENGTH = 100;

    // Hash field in Redis. Neither a code nor a host name can contain '|'.
    String toField() {
        return code + "|" + date + "|" + referrer;
    }

    static ClickKey fromField(String field) {
        String[] parts = field.split("\\|", 3);
        return new ClickKey(parts[0], LocalDate.parse(parts[1]), parts[2]);
    }

    // Keeps only the host: a full URL can hold private data and would make endless counters
    static String referrerHost(String referer) {
        if (referer == null || referer.isBlank()) {
            return DIRECT;
        }
        try {
            String host = URI.create(referer.trim()).getHost();
            if (host == null || host.length() > MAX_REFERRER_LENGTH) {
                return OTHER;
            }
            host = host.toLowerCase(Locale.ROOT);
            return host.startsWith("www.") ? host.substring(4) : host;
        } catch (IllegalArgumentException ex) {
            return OTHER;
        }
    }
}
