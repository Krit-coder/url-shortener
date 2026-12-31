package com.krit.urlshortener.analytics;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.Map;

@Component
@RequiredArgsConstructor
public class ClickBatchWriter {

    private static final Duration KEEP_BATCH_IDS = Duration.ofDays(7);

    private static final String ADD_CLICKS = """
            INSERT INTO click_stats (url_id, click_date, referrer, clicks)
            SELECT u.id, ?, ?, ? FROM urls u WHERE u.code = ?
            ON DUPLICATE KEY UPDATE clicks = click_stats.clicks + ?
            """;

    private final JdbcTemplate jdbc;
    private final Clock clock;

    // The batch ID and the counts are saved in ONE transaction: both or neither
    @Transactional
    public void apply(String batchId, Map<String, Long> counters) {
        int inserted = jdbc.update("INSERT IGNORE INTO click_batches (batch_id, applied_at) VALUES (?, ?)",
                batchId, Timestamp.from(clock.instant()));
        if (inserted == 0) {
            return;                                                // applied before a crash: don't count twice
        }

        List<Object[]> rows = counters.entrySet().stream()
                .map(entry -> {
                    ClickKey key = ClickKey.fromField(entry.getKey());
                    Long clicks = entry.getValue();
                    return new Object[]{key.date(), key.referrer(), clicks, key.code(), clicks};
                })
                .toList();
        jdbc.batchUpdate(ADD_CLICKS, rows);

        jdbc.update("DELETE FROM click_batches WHERE applied_at < ?",
                Timestamp.from(clock.instant().minus(KEEP_BATCH_IDS)));
    }
}
