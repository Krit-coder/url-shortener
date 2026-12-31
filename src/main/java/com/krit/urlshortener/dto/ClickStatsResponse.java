package com.krit.urlshortener.dto;

import java.time.LocalDate;
import java.util.List;

public record ClickStatsResponse(
        String code,
        long totalClicks,
        List<DailyClicks> last30Days,
        List<ReferrerClicks> topReferrers
) {
    public record DailyClicks(LocalDate date, long clicks) {}

    public record ReferrerClicks(String referrer, long clicks) {}
}
