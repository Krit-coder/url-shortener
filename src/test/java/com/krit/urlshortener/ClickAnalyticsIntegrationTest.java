package com.krit.urlshortener;

import com.krit.urlshortener.analytics.ClickBatchWriter;
import com.krit.urlshortener.analytics.ClickFlushJob;
import com.krit.urlshortener.analytics.ClickRecorder;
import com.krit.urlshortener.auth.ApiKeyService;
import com.krit.urlshortener.dto.ClickStatsResponse;
import com.krit.urlshortener.dto.ClickStatsResponse.ReferrerClicks;
import com.krit.urlshortener.dto.CreateUrlRequest;
import com.krit.urlshortener.service.UrlService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@IntegrationTest
class ClickAnalyticsIntegrationTest {

    @Autowired ClickRecorder recorder;
    @Autowired ClickFlushJob flushJob;
    @Autowired ClickBatchWriter batchWriter;
    @Autowired UrlService urlService;
    @Autowired ApiKeyService apiKeyService;
    @Autowired StringRedisTemplate redis;

    private Long ownerId;

    @BeforeEach
    void createOwner() {
        ownerId = apiKeyService.create("analytics-test").id();
    }

    @Test
    void clicksReachMySqlAndAddUpAcrossFlushes() {
        String code = createLink("clicks-sum");
        recorder.record(code, "https://www.google.com/search?q=private");
        recorder.record(code, "https://google.com/");
        recorder.record(code, null);
        flushJob.flush();
        recorder.record(code, null);
        flushJob.flush();

        ClickStatsResponse stats = urlService.stats(code, ownerId);

        assertThat(stats.totalClicks()).isEqualTo(4);
        assertThat(stats.last30Days()).hasSize(1);
        assertThat(stats.last30Days().getFirst().clicks()).isEqualTo(4);
        assertThat(stats.topReferrers()).containsExactly(
                new ReferrerClicks("direct", 2), new ReferrerClicks("google.com", 2));
        assertThat(redis.keys("clicks:*")).isEmpty();              // nothing left behind
    }

    // A crash after the MySQL commit but before the Redis delete makes the job run a batch again
    @Test
    void sameBatchIsNeverCountedTwice() {
        String code = createLink("clicks-retry");
        String batchId = UUID.randomUUID().toString();
        Map<String, Long> counters = Map.of(code + "|" + LocalDate.now() + "|direct", 5L);

        batchWriter.apply(batchId, counters);
        batchWriter.apply(batchId, counters);

        assertThat(urlService.stats(code, ownerId).totalClicks()).isEqualTo(5);
    }

    // A crash before the MySQL commit leaves the batch in Redis
    @Test
    void leftoverBatchIsPickedUpByTheNextFlush() {
        String code = createLink("clicks-leftover");
        String batchId = UUID.randomUUID().toString();
        redis.opsForHash().put("clicks:batch:" + batchId, code + "|" + LocalDate.now() + "|direct", "3");
        redis.opsForSet().add("clicks:batches", batchId);

        flushJob.flush();

        assertThat(urlService.stats(code, ownerId).totalClicks()).isEqualTo(3);
    }

    private String createLink(String alias) {
        return urlService.create(new CreateUrlRequest("https://example.com", alias, null), ownerId).code();
    }
}
