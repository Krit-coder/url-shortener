-- 100,000 links named k6-1 to k6-100000. Safe to run again: existing codes are skipped.
SET SESSION cte_max_recursion_depth = 100000;

INSERT IGNORE INTO urls (code, long_url, created_at)
WITH RECURSIVE seq AS (
    SELECT 1 AS n
    UNION ALL
    SELECT n + 1 FROM seq WHERE n < 100000
)
SELECT CONCAT('k6-', n), CONCAT('https://example.com/page/', n), UTC_TIMESTAMP(6)
FROM seq;

SELECT COUNT(*) AS seeded_links FROM urls WHERE code LIKE 'k6-%';
