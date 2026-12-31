-- One row per link, day and referrer. The primary key also serves the stats queries.
CREATE TABLE click_stats (
    url_id      BIGINT        NOT NULL,
    click_date  DATE          NOT NULL,
    referrer    VARCHAR(100)  NOT NULL,
    clicks      BIGINT        NOT NULL,

    PRIMARY KEY (url_id, click_date, referrer),
    CONSTRAINT fk_click_stats_url FOREIGN KEY (url_id) REFERENCES urls (id)
);

-- Batches already added to click_stats, so a retry can't count them twice
CREATE TABLE click_batches (
    batch_id    VARCHAR(36)  NOT NULL,
    applied_at  DATETIME(6)  NOT NULL,

    PRIMARY KEY (batch_id),
    INDEX idx_click_batches_applied_at (applied_at)
);
