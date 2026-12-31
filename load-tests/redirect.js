// Redirect load test. Run it twice, with the cache on and off, and compare.
//   k6 run load-tests/redirect.js
//   k6 run -e RATE=1000 -e DURATION=2m load-tests/redirect.js
//   k6 run -e PROFILE=ramp load-tests/redirect.js        (finds the limit)
import http from 'k6/http';
import { check } from 'k6';
import { Gauge } from 'k6/metrics';

const BASE_URL = __ENV.BASE_URL || 'http://localhost:8084';
const PROFILE = __ENV.PROFILE || 'steady';
const RATE = Number(__ENV.RATE || 500);                 // redirects per second
const DURATION = __ENV.DURATION || '1m';

const LINKS = 100000;                                   // rows created by seed.sql
const HOT_LINKS = 1000;                                 // a few links get most of the traffic
const HOT_SHARE = 0.9;

const dbLookups = new Gauge('db_lookups');              // findByCode calls during the run
const cacheHitRatio = new Gauge('cache_hit_ratio');

const profiles = {
    steady: {
        executor: 'constant-arrival-rate',              // open model: keeps sending even if the app slows down
        rate: RATE,
        timeUnit: '1s',
        duration: DURATION,
        preAllocatedVUs: 100,
        maxVUs: 1000,
        startTime: '20s',
    },
    ramp: {
        executor: 'ramping-arrival-rate',
        startRate: 200,
        timeUnit: '1s',
        preAllocatedVUs: 200,
        maxVUs: 2000,
        startTime: '20s',
        stages: [
            { target: 1000, duration: '30s' },
            { target: 2000, duration: '30s' },
            { target: 4000, duration: '30s' },
            { target: 4000, duration: '30s' },
        ],
    },
};

export const options = {
    scenarios: {
        // lets the JVM compile the hot code and fills the cache; not part of the result
        warmup: {
            executor: 'constant-arrival-rate',
            rate: 200, timeUnit: '1s', duration: '20s', preAllocatedVUs: 50, maxVUs: 200,
        },
        main: profiles[PROFILE],
    },
    summaryTrendStats: ['avg', 'med', 'p(95)', 'p(99)', 'max'],
    thresholds: {
        'http_req_duration{scenario:main}': ['p(95)<200'],
        'http_req_failed{scenario:main}': ['rate<0.01'],
        'http_reqs{scenario:main}': ['count>0'],        // makes k6 print the rate for this scenario
    },
};

export function setup() {
    const res = http.get(`${BASE_URL}/k6-1`, { redirects: 0 });
    if (res.status !== 302) {
        throw new Error(`GET /k6-1 returned ${res.status}. Is the app running, and did you run seed.sql?`);
    }
    return counters();
}

export default function () {
    const hot = Math.random() < HOT_SHARE;
    const n = 1 + Math.floor(Math.random() * (hot ? HOT_LINKS : LINKS));
    const res = http.get(`${BASE_URL}/k6-${n}`, {
        redirects: 0,                                   // test our app, not example.com
        tags: { name: 'redirect' },
        responseCallback: http.expectedStatuses(302),
    });
    check(res, { 'redirects (302)': (r) => r.status === 302 });
}

export function teardown(before) {
    const after = counters();
    const hits = after.hits - before.hits;
    const misses = after.misses - before.misses;
    const lookups = after.lookups - before.lookups;
    const ratio = hits + misses === 0 ? 0 : hits / (hits + misses);

    dbLookups.add(lookups);
    cacheHitRatio.add(ratio);
    console.log(`RESULT (warm-up included)  hits=${hits}  misses=${misses}  ` +
        `hit ratio=${(ratio * 100).toFixed(1)}%  database lookups=${lookups}`);
}

function counters() {
    return {
        hits: metric('url.cache?tag=result:hit'),
        misses: metric('url.cache?tag=result:miss'),
        lookups: metric('spring.data.repository.invocations?tag=method:findByCode'),
    };
}

function metric(path) {
    const res = http.get(`${BASE_URL}/actuator/metrics/${path}`, {
        tags: { name: 'metrics' },
        responseCallback: http.expectedStatuses(200, 404),
    });
    if (res.status !== 200) return 0;                   // nothing counted yet
    return res.json('measurements').find((m) => m.statistic === 'COUNT').value;
}
