# URL Shortener

![CI](https://github.com/Krit-coder/url-shortener/actions/workflows/ci.yml/badge.svg)

A URL shortener built for the read-heavy case: redirects come from a Redis cache, API callers
are limited by an atomic token bucket, and clicks are counted without a database write per click.

## Highlights
- **Cache-aside redirects** that never serve a disabled link from a stale write (tombstone + `SET NX`)
- **Token-bucket rate limiter** in a Lua script: 200 parallel calls against 10 tokens let exactly 10 through
- **Click analytics** with write-behind: counted in Redis, saved to MySQL in batches, never counted twice after a retry
- **Keeps redirecting when Redis is down**: falls back to MySQL
- **36 tests**, including Testcontainers with real MySQL and Redis

## Architecture

```mermaid
flowchart LR
    V[Visitor] -->|GET /code| R[Redirect]
    C[API client] -->|X-API-Key| K[API key check] --> L[Token bucket] --> A[Links API]
    R -->|1. read| RC[(Redis<br/>cache)]
    R -->|2. on a miss| DB[(MySQL)]
    R -->|3. HINCRBY| CC[(Redis<br/>click counters)]
    L --- RL[(Redis<br/>buckets)]
    A --> DB
    CC -->|every 10 s| F[Flush job] --> DB
```

## Load test (k6)
The scripts are in [`load-tests/`](load-tests/). Results will be added here from a recorded run.

## Tech stack
Java 21, Spring Boot 4.2, MySQL 8.4, Flyway, Redis 8, Lua, Docker Compose, JUnit, Mockito,
Testcontainers, k6, GitHub Actions

## Run it
**Requirement:** Docker.

```bash
git clone https://github.com/Krit-coder/url-shortener.git
cd url-shortener
cp .env.example .env          # then set your own passwords
docker compose --profile app up -d --build
```

The API is at http://localhost:8084. For development, `docker compose up -d` starts only MySQL and Redis;
run `UrlShortenerApplication` from the IDE.

```bash
# 1. Get an API key (shown once)
curl -X POST localhost:8084/api/keys -H "Content-Type: application/json" -d '{"name":"me"}'

# 2. Create a link
curl -X POST localhost:8084/api/urls -H "X-API-Key: <key>" -H "Content-Type: application/json" \
     -d '{"longUrl":"https://spring.io","alias":"spring-home"}'

# 3. Open it, then read the statistics (up to 10 s behind)
curl -i localhost:8084/spring-home
curl localhost:8084/api/urls/spring-home/stats -H "X-API-Key: <key>"
```

## API
| Method | Path | Key | Purpose |
|---|---|---|---|
| POST | `/api/keys` | no | Create an API key (limited per IP) |
| POST | `/api/urls` | yes | Create a link: `longUrl`, optional `alias` and `expiresAt` |
| GET | `/{code}` | no | 302 to the long URL, 404 if unknown, 410 if expired or disabled |
| GET | `/api/urls/{code}/stats` | owner | Total clicks, last 30 days, top 10 referrers |
| DELETE | `/api/urls/{code}` | owner | Disable a link |

Errors use the `ProblemDetail` format (RFC 9457). A 429 carries `Retry-After`.

## Design decisions
- **Code = scrambled ID in Base62**, not a hash of the URL: unique by design, so there is no collision check.
- **302, not 301**: browsers cache a 301, so repeat clicks would not be counted and a link could not be disabled.
- **Tombstone, not a cache delete**, when a link is disabled: a slow reader could otherwise write the old URL back.
- **Lua for the limiter**: reading and updating the bucket in two commands lets parallel requests share one token.
- **Counters in Redis, batches in MySQL**: a popular link would otherwise fight for one row lock on every click.
- **Batch ID saved in the same transaction as the counts**: a retry after a crash is recognised and skipped.

## Known limits
- If Redis is down while a link is disabled, an old cached copy can be served for up to 10 minutes.
- If Redis is down, rate limiting is off (fail open) and those clicks are not counted.
- API keys can't be revoked yet.

## At 10x the traffic
Several app instances behind a load balancer (the app keeps no state in memory), MySQL read replicas for
cache misses, a Redis cluster, and click events through Kafka instead of Redis counters.
