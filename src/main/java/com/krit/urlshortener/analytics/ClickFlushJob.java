package com.krit.urlshortener.analytics;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.HashOperations;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;

// Moves click counters from Redis to MySQL in batches (write-behind)
@Slf4j
@Component
@RequiredArgsConstructor
public class ClickFlushJob {

    static final String BATCH_KEY_PREFIX = "clicks:batch:";
    static final String OPEN_BATCHES_KEY = "clicks:batches";

    private final StringRedisTemplate redis;
    private final RedisScript<Long> claimClicksScript;
    private final ClickBatchWriter writer;

    @Scheduled(fixedDelayString = "${app.analytics.flush-interval}")
    public void flush() {
        try {
            claimPendingClicks();
            Set<String> openBatches = redis.opsForSet().members(OPEN_BATCHES_KEY);
            if (openBatches != null) {
                openBatches.forEach(this::process);                // includes batches left by a crash
            }
        } catch (DataAccessException ex) {
            log.warn("Click flush failed, will retry: {}", ex.getMessage());
        }
    }

    private void claimPendingClicks() {
        String batchId = UUID.randomUUID().toString();
        redis.execute(claimClicksScript,
                List.of(ClickRecorder.PENDING_KEY, BATCH_KEY_PREFIX + batchId, OPEN_BATCHES_KEY),
                batchId);
    }

    private void process(String batchId) {
        HashOperations<String, String, String> hashes = redis.opsForHash();
        Map<String, String> counters = hashes.entries(BATCH_KEY_PREFIX + batchId);
        if (!counters.isEmpty()) {
            // Sorted, so two instances lock rows in the same order and can't deadlock
            Map<String, Long> sorted = new TreeMap<>();
            counters.forEach((field, count) -> sorted.put(field, Long.valueOf(count)));
            writer.apply(batchId, sorted);                         // commits before the next line
        }
        redis.delete(BATCH_KEY_PREFIX + batchId);
        redis.opsForSet().remove(OPEN_BATCHES_KEY, batchId);
    }
}
