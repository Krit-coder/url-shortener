-- Moves the current counters into a batch of their own. New clicks start a fresh hash.
-- KEYS[1] pending counters, KEYS[2] batch hash, KEYS[3] set of open batches
-- ARGV[1] batch id

if redis.call('EXISTS', KEYS[1]) == 0 then
    return 0
end
redis.call('RENAME', KEYS[1], KEYS[2])
redis.call('SADD', KEYS[3], ARGV[1])
return 1
