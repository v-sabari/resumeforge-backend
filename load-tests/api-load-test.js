import http from 'k6/http';
import { check, sleep } from 'k6';

const BASE = __ENV.BASE_URL || 'http://localhost:8080';

export const options = {
  stages: [
    { duration: '1m', target: 50 },
    { duration: '2m', target: 100 },
    { duration: '3m', target: 150 },
    { duration: '1m', target: 0 },
  ],
  thresholds: {
    http_req_duration: ['p(95)<500'],
    http_req_failed: ['rate<0.01'],
  },
};

export function setup() {
  const res = http.post(
    `${BASE}/api/auth/login`,
    JSON.stringify({ email: __ENV.TEST_EMAIL, password: __ENV.TEST_PASSWORD }),
    { headers: { 'Content-Type': 'application/json' } }
  );
  const ok = check(res, {
    'login 200': (r) => r.status === 200,
    'cookie set': (r) => r.cookies['resumeforge_token'] !== undefined,
  });
  if (!ok) {
    throw new Error('Login failed, status ' + res.status);
  }
  return { token: res.cookies['resumeforge_token'][0].value };
}

export default function (data) {
  const params = { headers: { Cookie: `resumeforge_token=${data.token}` } };

  const r1 = http.get(`${BASE}/api/resumes`, params);
  const r2 = http.get(`${BASE}/api/auth/me`, params);

  check(r1, { 'resumes 200': (r) => r.status === 200 });
  check(r2, { 'me 200': (r) => r.status === 200 });

  sleep(1);
}
