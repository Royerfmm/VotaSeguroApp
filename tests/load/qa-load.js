// Load test of the VotaSeguro API (k6): 100,000 requests in one minute through API Gateway, the Lambda authorizer
// and the load balancer, simulating administrators browsing the catalogs, the voter registry and the elections.
//
// Environment variables:
//   API_URL            API Gateway URL without a trailing slash (required)
//   QA_TEST_PASSWORD   password of the test account (required); QA_TEST_USERNAME defaults to qa-automation
//   REQUESTS           requests sent in the measured minute (default 100000, about 1,667 per second)
//   P95_MS             95th percentile limit in milliseconds (default 1000)
//
// A 30 second warm-up climbs to the same rate before the measured minute starts; only that minute is checked.
import http from 'k6/http';
import { check, fail } from 'k6';

const API_URL = __ENV.API_URL;
const USERNAME = __ENV.QA_TEST_USERNAME || 'qa-automation';
const REQUESTS_PER_MINUTE = Number(__ENV.REQUESTS || 100000);
const RATE = Math.ceil(REQUESTS_PER_MINUTE / 60);
const P95_MS = Number(__ENV.P95_MS || 1000);

export const options = {
  scenarios: {
    warmup: {
      executor: 'ramping-arrival-rate',
      exec: 'browse',
      startRate: 10,
      timeUnit: '1s',
      preAllocatedVUs: 100,
      maxVUs: 1500,
      stages: [{ target: RATE, duration: '30s' }],
    },
    // Exactly REQUESTS_PER_MINUTE iterations (one request each) in one minute.
    measured: {
      executor: 'constant-arrival-rate',
      exec: 'browse',
      rate: REQUESTS_PER_MINUTE,
      timeUnit: '1m',
      duration: '1m',
      startTime: '30s',
      preAllocatedVUs: 600,
      maxVUs: 4000,
    },
    // The apps send a heartbeat every minute; without it the session would end after 5 idle minutes.
    heartbeat: {
      executor: 'constant-arrival-rate',
      exec: 'heartbeat',
      rate: 1,
      timeUnit: '1m',
      duration: '2m',
      preAllocatedVUs: 1,
      gracefulStop: '0s',
    },
  },
  thresholds: {
    'http_reqs{scenario:measured}': [`count>=${Math.floor(REQUESTS_PER_MINUTE * 0.99)}`],
    'http_req_failed{scenario:measured}': ['rate<0.01'],
    'http_req_duration{scenario:measured}': [`p(95)<${P95_MS}`],
    'checks{scenario:measured}': ['rate>0.99'],
  },
  summaryTrendStats: ['avg', 'min', 'med', 'max', 'p(90)', 'p(95)', 'p(99)'],
};

// Read-only requests of the web console, with the share each one has in the mix.
const REQUESTS = [
  { name: 'GET /v1/voters (search)', path: '/v1/voters?page=0&size=20', weight: 15 },
  { name: 'GET /v1/elections', path: '/v1/elections', weight: 15 },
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
