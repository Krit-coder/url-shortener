-- Token bucket. Redis runs a script as one step, so no other command can run in between.
-- KEYS[1] bucket
-- ARGV[1] capacity, ARGV[2] tokens added per period, ARGV[3] period in ms
-- Returns { allowed (1 or 0), tokens left, ms until the next token }

local capacity = tonumber(ARGV[1])
local tokensPerMs = tonumber(ARGV[2]) / tonumber(ARGV[3])

-- Redis's own clock, so app servers with different clocks agree
local time = redis.call('TIME')
local now = tonumber(time[1]) * 1000 + math.floor(tonumber(time[2]) / 1000)

local bucket = redis.call('HMGET', KEYS[1], 'tokens', 'updatedAt')
local tokens = tonumber(bucket[1]) or capacity          -- a new caller starts with a full bucket
local updatedAt = tonumber(bucket[2]) or now

-- Refill for the time that passed, never above the capacity
local elapsed = math.max(0, now - updatedAt)
tokens = math.min(capacity, tokens + elapsed * tokensPerMs)

local allowed = 0
local waitMs = 0
if tokens >= 1 then
    tokens = tokens - 1
    allowed = 1
else
    waitMs = math.ceil((1 - tokens) / tokensPerMs)
end

redis.call('HSET', KEYS[1], 'tokens', tostring(tokens), 'updatedAt', string.format('%.0f', now))
-- After this time the bucket would be full again, which is the same as having no key
redis.call('PEXPIRE', KEYS[1], math.ceil(capacity / tokensPerMs))

return { allowed, math.floor(tokens), waitMs }
