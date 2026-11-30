// Load test of the VotaSeguro API (k6). Simulates administrators browsing the catalogs and the voter registry
// through API Gateway, the load balancer and the api-gateway container.
//
// Environment variables:
//   API_URL            API Gateway URL without a trailing slash (required)
//   QA_TEST_PASSWORD   password of the test account (required); QA_TEST_USERNAME defaults to qa-automation
//   RATE               requests per second at the plateau (default 8)
//   DURATION           length of the plateau (default 2m); a 1 minute ramp-up and 30 s ramp-down are added
//   P95_MS             95th percentile limit in milliseconds (default 800)
//
// The api-gateway allows 600 requests per minute per client address (10 per second) and, behind the load
// balancer, every client shares that budget: above RATE=10 the gateway answers 429 on purpose.
import http from 'k6/http';
import { check, fail } from 'k6';

const API_URL = __ENV.API_URL;
const USERNAME = __ENV.QA_TEST_USERNAME || 'qa-automation';
const RATE = Number(__ENV.RATE || 8);
const DURATION = __ENV.DURATION || '2m';
const P95_MS = Number(__ENV.P95_MS || 800);

// Length of a k6 duration such as "90s", "2m" or "1m30s", in seconds.
function seconds(duration) {
  const units = { h: 3600, m: 60, s: 1 };
  let total = 0;
  for (const [, amount, unit] of duration.matchAll(/(\d+)([hms])/g)) {
    total += Number(amount) * units[unit];
  }
  return total;
}
const TOTAL_SECONDS = 60 + seconds(DURATION) + 30;

export const options = {
  scenarios: {
    browse: {
      executor: 'ramping-arrival-rate',
      exec: 'browse',
      startRate: 1,
      timeUnit: '1s',
      preAllocatedVUs: 20,
      maxVUs: 60,
      stages: [
        { target: RATE, duration: '1m' },
        { target: RATE, duration: DURATION },
        { target: 0, duration: '30s' },
      ],
    },
    // The apps send a heartbeat every minute; without it the session would end after 5 idle minutes.
    heartbeat: {
      executor: 'constant-arrival-rate',
      exec: 'heartbeat',
      rate: 1,
      timeUnit: '1m',
      duration: `${TOTAL_SECONDS}s`,
      preAllocatedVUs: 1,
      gracefulStop: '0s',
    },
  },
  thresholds: {
    http_req_failed: ['rate<0.01'],
    http_req_duration: [`p(95)<${P95_MS}`],
    checks: ['rate>0.99'],
  },
  summaryTrendStats: ['avg', 'min', 'med', 'max', 'p(90)', 'p(95)', 'p(99)'],
};

// Read-only requests of the web console, with the share each one has in the mix.
const REQUESTS = [
  { name: 'GET /v1/voters (search)', path: '/v1/voters?page=0&size=20', weight: 30 },
  { name: 'GET /v1/provinces', path: '/v1/provinces', weight: 15 },
  { name: 'GET /v1/provinces/{code}/cantons', path: '/v1/provinces/17/cantons', weight: 10 },
  { name: 'GET /v1/cantons/{code}/parishes', path: '/v1/cantons/1701/parishes', weight: 10 },
  { name: 'GET /v1/faculties', path: '/v1/faculties', weight: 15 },
  { name: 'GET /v1/faculties/{code}/buildings', path: '/v1/faculties/FICA/buildings', weight: 10 },
  { name: 'GET /v1/polling-places', path: '/v1/polling-places', weight: 10 },
];
const TOTAL_WEIGHT = REQUESTS.reduce((total, request) => total + request.weight, 0);

function pick() {
  let roll = Math.random() * TOTAL_WEIGHT;
  for (const request of REQUESTS) {
    roll -= request.weight;
    if (roll < 0) {
      return request;
    }
  }
  return REQUESTS[0];
}

// Each request carries its own transaction id (qa-load-...), to find it in the logs and in Grafana.
function headers(token) {
  const id = `qa-load-${Date.now().toString(36)}-${Math.random().toString(36).slice(2, 12)}`;
  return { Authorization: `Bearer ${token}`, 'X-Transaction-Id': id };
}

// One sign-in for the whole test: the account has a single session per client type.
export function setup() {
  if (!API_URL || !__ENV.QA_TEST_PASSWORD) {
    fail('Set API_URL and QA_TEST_PASSWORD');
  }
  const response = http.post(`${API_URL}/v1/auth/login`, JSON.stringify({
    username: USERNAME,
    password: __ENV.QA_TEST_PASSWORD,
    clientType: 'DESKTOP',
    deviceLabel: 'QA pipeline - load test',
  }), { headers: { 'Content-Type': 'application/json' }, tags: { name: 'POST /v1/auth/login' } });
  if (response.status !== 200) {
    fail(`Sign-in failed with HTTP ${response.status}: ${response.json('code')}`);
  }
  return { token: response.json('accessToken') };
}

export function browse(data) {
  const request = pick();
  const response = http.get(`${API_URL}${request.path}`, { headers: headers(data.token), tags: { name: request.name } });
  check(response, {
    'status is 200': (r) => r.status === 200,
    'not rate limited (429)': (r) => r.status !== 429,
  });
}

export function heartbeat(data) {
  http.post(`${API_URL}/v1/auth/sessions/current/heartbeat`, null,
    { headers: headers(data.token), tags: { name: 'POST /v1/auth/sessions/current/heartbeat' } });
}

export function teardown(data) {
  http.post(`${API_URL}/v1/auth/logout`, null, { headers: headers(data.token), tags: { name: 'POST /v1/auth/logout' } });
}
