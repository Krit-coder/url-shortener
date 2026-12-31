// Two API keys: "noisy" sends 5x its limit, "polite" stays below it.
// Proves the extra requests get 429 and the polite caller is not affected.
//   k6 run load-tests/rate-limit.js
import http from 'k6/http';
import { check } from 'k6';
import { Counter, Rate } from 'k6/metrics';

const BASE_URL = __ENV.BASE_URL || 'http://localhost:8084';
const JSON_HEADERS = { 'Content-Type': 'application/json' };

const noisyAllowed = new Counter('noisy_allowed');
const noisyRejected = new Rate('noisy_rejected');
const politeRejected = new Rate('polite_rejected');

const scenario = (exec, rate) => ({
    executor: 'constant-arrival-rate',
    exec, rate, timeUnit: '1s', duration: '30s', preAllocatedVUs: 10, maxVUs: 50,
});

export const options = {
    scenarios: {
        noisy: scenario('noisy', 25),
        polite: scenario('polite', 3),
    },
    thresholds: {
        // a burst of 20 plus 5 per second for 30 s = 170, with a little room for timing
        noisy_allowed: ['count>=160', 'count<=180'],
        noisy_rejected: ['rate>0.7'],
        polite_rejected: ['rate==0'],
        checks: ['rate==1'],
    },
};

export function setup() {
    return { noisy: newCaller('noisy'), polite: newCaller('polite') };
}

export function noisy(data) {
    const res = stats(data.noisy);
    noisyRejected.add(res.status === 429);
    if (res.status === 200) noisyAllowed.add(1);
    check(res, {
        '200, or 429 with Retry-After': (r) =>
            r.status === 200 || (r.status === 429 && Number(r.headers['Retry-After']) >= 1),
    });
}

export function polite(data) {
    politeRejected.add(stats(data.polite).status !== 200);
}

function stats({ apiKey, code }) {
    return http.get(`${BASE_URL}/api/urls/${code}/stats`, {
        headers: { 'X-API-Key': apiKey },
        tags: { name: 'stats' },
        responseCallback: http.expectedStatuses(200, 429),
    });
}

function newCaller(name) {
    const key = http.post(`${BASE_URL}/api/keys`, JSON.stringify({ name: `k6 ${name}` }),
        { headers: JSON_HEADERS });
    if (key.status !== 201) {
        throw new Error(`Could not create an API key: ${key.status}. After 429, wait 2 minutes.`);
    }
    const apiKey = key.json('apiKey');
    const link = http.post(`${BASE_URL}/api/urls`, JSON.stringify({ longUrl: 'https://example.com' }),
        { headers: { ...JSON_HEADERS, 'X-API-Key': apiKey } });
    return { apiKey, code: link.json('code') };
}
