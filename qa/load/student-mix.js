// TRACE: US-S3-F22-003 AC-S3-F22-003-01 AC-S3-F22-003-02 AC-S3-F22-003-06
// Load profile of record: specs/022-s3-system-acceptance-test/contracts/load-profile.md (AGREED,
// record S3-02, Q-1/Q-2/Q-4). Scenarios `student-mix` and `staff-mix`. k6 itself fails the run
// when a threshold is missed (exit code 99); a missed threshold is reported as missed.
//
//   k6 run --summary-export build/k6-summary.json qa/load/student-mix.js
//   PROFILE=dryrun  -> 100 VUs for 5 min (task T028), PROFILE=record (default) -> 0..3,000 VUs, 42 min
//
// Env: BASE_URL, DMS_LOAD_STUDENT_PASSWORD (seeded accounts), STUDENTS (default 3000),
// INVOICE_LIST_PATH / INVOICE_DETAIL_PATH (S2-F16 own-invoice routes; until they exist the
// invoice weights move to GET /api/me/home, as the contract says).
import exec from 'k6/execution';
import { sleep, check } from 'k6';
import {
  read,
  write,
  signIn,
  keepFresh,
  think,
  studentEmail,
  staffEmail,
  password,
} from './lib/session.js';
import { NoticePool } from './lib/notices.js';

const PROFILE = __ENV.PROFILE || 'record';
const STUDENTS = parseInt(__ENV.STUDENTS || '3000', 10);
const STAFF_VUS = PROFILE === 'record' ? 20 : 4;

// Stage boundaries in seconds from the start of the run (contract "Scenario student-mix").
const STAGES =
  PROFILE === 'record'
    ? [
        { name: 'ramp1k', until: 5 * 60 },
        { name: 'hold1k', until: 15 * 60 },
        { name: 'ramp3k', until: 25 * 60 },
        { name: 'hold3k', until: 40 * 60 },
        { name: 'down', until: 42 * 60 },
      ]
    : [{ name: 'dryrun', until: 5 * 60 }];

const studentStages =
  PROFILE === 'record'
    ? [
        { duration: '5m', target: 1000 },
        { duration: '10m', target: 1000 },
        { duration: '10m', target: 3000 },
        { duration: '15m', target: 3000 },
        { duration: '2m', target: 0 },
      ]
    : [{ duration: '1m', target: 100 }, { duration: '4m', target: 100 }];

function thresholds() {
  const t = {
    'http_req_duration{class:signin}': ['p(95)<=3000'],
    'http_req_duration{scenario:staff_mix}': ['p(95)<=3000'],
    'http_req_failed{scenario:staff_mix}': ['rate<0.01'],
  };
  if (PROFILE === 'record') {
    Object.assign(t, {
      'http_req_duration{scenario:student_mix,stage:hold1k,class:read}': ['p(95)<=500', 'p(99)<=1000'],
      'http_req_duration{scenario:student_mix,stage:hold1k,class:write}': ['p(95)<=1000'],
      'http_req_failed{scenario:student_mix,stage:hold1k}': ['rate<0.01'],
      'http_req_duration{scenario:student_mix,stage:hold3k,class:read}': ['p(95)<=1500', 'p(99)<=3000'],
      'http_req_duration{scenario:student_mix,stage:hold3k,class:write}': ['p(95)<=2000'],
      'http_req_failed{scenario:student_mix,stage:hold3k}': ['rate<0.01'],
      // Ramp stages are reported, not judged (contract). Declared so the summary shows them.
      'http_req_duration{scenario:student_mix,stage:ramp1k}': ['max>=0'],
      'http_req_duration{scenario:student_mix,stage:ramp3k}': ['max>=0'],
    });
  } else {
    Object.assign(t, {
      'http_req_duration{scenario:student_mix,stage:dryrun,class:read}': ['p(95)<=500'],
      'http_req_failed{scenario:student_mix,stage:dryrun}': ['rate<0.01'],
    });
  }
  return t;
}

export const options = {
  // A VU is one signed-in user: keep its cookies across iterations (k6 resets them by default).
  noCookiesReset: true,
  scenarios: {
    student_mix: {
      executor: 'ramping-vus',
      exec: 'student',
      startVUs: 0,
      stages: studentStages,
      gracefulRampDown: '30s',
    },
    staff_mix: {
      executor: 'constant-vus',
      exec: 'staff',
      vus: STAFF_VUS,
      duration: PROFILE === 'record' ? '42m' : '5m',
    },
  },
  thresholds: thresholds(),
  summaryTrendStats: ['avg', 'min', 'med', 'p(90)', 'p(95)', 'p(99)', 'max', 'count'],
};

function tagStage() {
  const elapsed = (Date.now() - exec.scenario.startTime) / 1000;
  const stage = STAGES.find((s) => elapsed < s.until) || STAGES[STAGES.length - 1];
  exec.vu.tags.stage = stage.name;
}

const WEIGHTS = [
  [25, 'home'],
  [20, 'notices'],
  [10, 'assignments'],
  [15, 'invoices'],
  [10, 'invoice'],
  [10, 'applications'],
  [5, 'profile'],
  [5, 'markRead'],
];
const TOTAL = WEIGHTS.reduce((a, [w]) => a + w, 0);

function pick() {
  let r = Math.random() * TOTAL;
  for (const [w, action] of WEIGHTS) {
    if ((r -= w) < 0) return action;
  }
  return 'home';
}

let signedIn = false;
// Every own notice, read or not: mark-read is idempotent, so the 5% write share never dries up.
const notices = new NoticePool();

function home() {
  return read('/api/me/home', 'GET /api/me/home');
}

const ACTIONS = {
  home,
  notices: () => {
    const res = read('/api/me/notices?page=0&size=20', 'GET /api/me/notices');
    if (res.status === 200) {
      notices.remember(res.json('data.items'));
    }
    return res;
  },
  assignments: () => read('/api/me/room-assignments', 'GET /api/me/room-assignments'),
  invoices: () =>
    __ENV.INVOICE_LIST_PATH ? read(__ENV.INVOICE_LIST_PATH, 'GET own invoices') : home(),
  // Detail of the first own invoice; INVOICE_DETAIL_PATH holds `{id}` (S2-F16, not on main yet).
  invoice: () => {
    if (!__ENV.INVOICE_LIST_PATH || !__ENV.INVOICE_DETAIL_PATH) return home();
    const list = read(__ENV.INVOICE_LIST_PATH, 'GET own invoices');
    const first = list.status === 200 ? (list.json('data.items') || [])[0] : null;
    return first
      ? read(__ENV.INVOICE_DETAIL_PATH.replace('{id}', first.id), 'GET own invoice detail')
      : list;
  },
  applications: () => read('/api/me/applications', 'GET /api/me/applications'),
  profile: () => read('/api/me/student-profile', 'GET /api/me/student-profile'),
  markRead: () => {
    // The pool is filled at sign-in; only a student with no notice at all falls back to a read.
    const id = notices.next();
    if (id === null) return ACTIONS.notices();
    return write(`/api/me/notices/${id}/read`, 'POST /api/me/notices/{id}/read', undefined, [204]);
  },
};

export function student() {
  tagStage();
  if (!signedIn) {
    // One distinct seeded student per VU (VU ids start at 1).
    const n = ((exec.vu.idInTest - 1) % STUDENTS) + 1;
    signedIn = signIn(studentEmail(n), password());
    if (!signedIn) {
      sleep(think(3, 10));
      return;
    }
    // Fill the mark-read pool once per VU (a read, outside the weighted mix).
    ACTIONS.notices();
  }
  keepFresh();
  const res = ACTIONS[pick()]();
  check(res, { 'expected status': (r) => r.status >= 200 && r.status < 300 });
  sleep(think(3, 10));
}

let staffSignedIn = false;
export function staff() {
  tagStage();
  const finance = exec.vu.idInTest % 2 === 0;
  if (!staffSignedIn) {
    const n = (Math.floor(exec.vu.idInTest / 2) % 10) + 1;
    staffSignedIn = signIn(staffEmail(finance ? 'finance' : 'accommodation', n), password());
    if (!staffSignedIn) {
      sleep(think(10, 30));
      return;
    }
  }
  keepFresh();
  const res = finance
    ? read('/api/finance/debt-report?status=OUTSTANDING&page=0&size=20', 'GET /api/finance/debt-report')
    : read('/api/applications?page=0&size=20', 'GET /api/applications');
  check(res, { 'staff 200': (r) => r.status === 200 });
  sleep(think(10, 30));
}

