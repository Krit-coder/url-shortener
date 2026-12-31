package com.krit.urlshortener.analytics;

import com.krit.urlshortener.dto.ClickStatsResponse;
import com.krit.urlshortener.dto.ClickStatsResponse.DailyClicks;
import com.krit.urlshortener.dto.ClickStatsResponse.ReferrerClicks;
import com.krit.urlshortener.entity.ShortUrl;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

// Plain SQL: these are reports, not entities
@Repository
@RequiredArgsConstructor
public class ClickStatsRepository {

    private final JdbcClient jdbc;
    private final Clock clock;

    public ClickStatsResponse findStats(ShortUrl url) {
        Long total = jdbc.sql("SELECT COALESCE(SUM(clicks), 0) FROM click_stats WHERE url_id = ?")
                .param(url.getId())
                .query(Long.class).single();

        List<DailyClicks> daily = jdbc.sql("""
                        SELECT click_date, SUM(clicks) AS total FROM click_stats
                        WHERE url_id = ? AND click_date > ?
                        GROUP BY click_date ORDER BY click_date DESC
                        """)
                .param(url.getId())
                .param(LocalDate.now(clock).minusDays(30))
                .query((rs, row) -> new DailyClicks(
                        rs.getObject("click_date", LocalDate.class), rs.getLong("total")))
                .list();

        List<ReferrerClicks> referrers = jdbc.sql("""
                        SELECT referrer, SUM(clicks) AS total FROM click_stats
                        WHERE url_id = ?
                        GROUP BY referrer ORDER BY total DESC, referrer LIMIT 10
                        """)
                .param(url.getId())
                .query((rs, row) -> new ReferrerClicks(rs.getString("referrer"), rs.getLong("total")))
                .list();

        return new ClickStatsResponse(url.getCode(), total, daily, referrers);
    }
}
