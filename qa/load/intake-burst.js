// TRACE: US-S3-F22-003 AC-S3-F22-003-03
// Separate run of the load contract: 1,000 VUs, each signs in and submits one application to the
// open intake within 5 minutes; a repeated submission expects 409. Afterwards run
// qa/load/integrity.sql: at most one application per (student, intake).
//
//   k6 run -e INTAKE_ID=<published intake id> -e STAY_START=YYYY-MM-DD -e STAY_END=YYYY-MM-DD qa/load/intake-burst.js
//
// The seed (qa/seed/generate_seed.py) prints the intake id and stay range it created.
import exec from 'k6/execution';
import { check, sleep } from 'k6';
import { signIn, write, think, studentEmail, password } from './lib/session.js';

const VUS = parseInt(__ENV.VUS || '1000', 10);

export const options = {
  // A VU is one signed-in user: keep its cookies across iterations (k6 resets them by default).
  noCookiesReset: true,
  scenarios: {
    intake_burst: {
      executor: 'per-vu-iterations',
      vus: VUS,
      iterations: 1,
      maxDuration: '5m',
    },
  },
  thresholds: {
    'http_req_duration{class:write}': ['p(95)<=2000'],
    http_req_failed: ['rate<0.01'],
    'http_req_duration{class:signin}': ['p(95)<=3000'],
  },
  summaryTrendStats: ['avg', 'min', 'med', 'p(90)', 'p(95)', 'p(99)', 'max', 'count'],
};

function required(name) {
  const v = __ENV[name];
  if (!v) throw new Error(`Set ${name}`);
  return v;
}

export default function () {
  const body = {
    intakeId: required('INTAKE_ID'),
    stayStart: required('STAY_START'),
    stayEnd: required('STAY_END'),
    preferences: null,
    claimsDisability: false,
    claimsHardship: false,
    declarationAccepted: true,
  };
  // Spread the sign-ins over the first minute, as students arriving when the window opens.
  sleep(think(0, 60));
  if (!signIn(studentEmail(exec.vu.idInTest), password())) return;
  const first = write('/api/me/applications', 'POST /api/me/applications', body, [201, 200]);
  check(first, { 'application accepted': (r) => r.status === 201 || r.status === 200 });
  const again = write('/api/me/applications', 'POST /api/me/applications (repeat)', body, [409]);
  check(again, { 'repeat refused 409': (r) => r.status === 409 });
}
