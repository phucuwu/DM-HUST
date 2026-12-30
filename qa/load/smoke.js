// TRACE: US-S3-F22-003 AC-S3-F22-003-04
// Staging smoke of the load contract: at most 50 VUs for 5 minutes, reported in its own section of
// the load report and never as 3.04's result (record S3-02, Q-1). Read-only student mix.
//
//   k6 run -e BASE_URL=https://<staging> -e SMOKE_EMAILS=a@x,b@x -e DMS_LOAD_STUDENT_PASSWORD=... qa/load/smoke.js
//
// On staging the seeded load accounts do not exist (synthetic UAT accounts only, AC-S3-F22-004-05):
// give SMOKE_EMAILS as a comma-separated list of synthetic student accounts and
// DMS_LOAD_STUDENT_PASSWORD as their shared password. Without SMOKE_EMAILS the script uses the
// seeded load accounts (local dry run).
import exec from 'k6/execution';
import { check, sleep } from 'k6';
import { read, signIn, keepFresh, think, studentEmail, password } from './lib/session.js';

const VUS = Math.min(parseInt(__ENV.VUS || '50', 10), 50);

export const options = {
  // A VU is one signed-in user: keep its cookies across iterations (k6 resets them by default).
  noCookiesReset: true,
  scenarios: {
    smoke: { executor: 'constant-vus', vus: VUS, duration: __ENV.DURATION || '5m' },
  },
  thresholds: {
    'http_req_duration{class:read}': ['p(95)<=1500'],
    http_req_failed: ['rate<0.01'],
  },
  summaryTrendStats: ['avg', 'min', 'med', 'p(90)', 'p(95)', 'p(99)', 'max', 'count'],
};

const emails = (__ENV.SMOKE_EMAILS || '').split(',').filter((e) => e);
let signedIn = false;

const PATHS = [
  ['/api/me/home', 'GET /api/me/home'],
  ['/api/me/notices?page=0&size=20', 'GET /api/me/notices'],
  ['/api/me/room-assignments', 'GET /api/me/room-assignments'],
  ['/api/me/applications', 'GET /api/me/applications'],
  ['/api/me/student-profile', 'GET /api/me/student-profile'],
];

export default function () {
  if (!signedIn) {
    const i = exec.vu.idInTest - 1;
    const email = emails.length ? emails[i % emails.length] : studentEmail(i + 1);
    signedIn = signIn(email, password());
    if (!signedIn) {
      sleep(think(3, 10));
      return;
    }
  }
  keepFresh();
  const [path, name] = PATHS[Math.floor(Math.random() * PATHS.length)];
  check(read(path, name), { '200': (r) => r.status === 200 });
  sleep(think(3, 10));
}
