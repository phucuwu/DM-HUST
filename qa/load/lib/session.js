// TRACE: US-S3-F22-003 AC-S3-F22-003-01 AC-S3-F22-003-02 AC-S3-F22-003-06
// Session handling as the browser client does it (constitution §X): cookies only, a CSRF token
// read from the XSRF-TOKEN cookie and sent as X-XSRF-TOKEN on every unsafe request, refresh when
// the 10-minute access token expires. Nothing here lowers a security setting (AC-S3-F22-003-06).
import http from 'k6/http';
import { check } from 'k6';

// Contract: a request slower than 30 s is an error.
const TIMEOUT = '30s';

export const BASE_URL = (__ENV.BASE_URL || 'http://localhost:8080').replace(/\/$/, '');

// Each VU has its own cookie jar (k6 default), so sessions never mix.
function xsrf() {
  const cookies = http.cookieJar().cookiesForURL(BASE_URL);
  const token = cookies['XSRF-TOKEN'];
  return token && token.length ? token[0] : '';
}

export function ensureCsrf() {
  if (!xsrf()) {
    http.get(`${BASE_URL}/api/auth/csrf`, { tags: { class: 'csrf', name: 'GET /api/auth/csrf' } });
  }
  return xsrf();
}

function unsafeParams(cls, name, extra) {
  return Object.assign(
    {
      headers: { 'Content-Type': 'application/json', 'X-XSRF-TOKEN': ensureCsrf() },
      tags: { class: cls, name },
      timeout: TIMEOUT,
    },
    extra || {},
  );
}

/** Signs in once; returns true on 200. Sign-in is its own request class (own threshold). */
export function signIn(email, password) {
  const res = http.post(
    `${BASE_URL}/api/auth/login`,
    JSON.stringify({ email, password }),
    unsafeParams('signin', 'POST /api/auth/login', { responseCallback: http.expectedStatuses(200) }),
  );
  check(res, { 'sign-in 200': (r) => r.status === 200 });
  if (res.status === 200) lastAuth = Date.now();
  return res.status === 200;
}

// The access token lives 10 minutes (constitution §III). Refreshing at 9 minutes keeps an
// expected 401 out of the error rate; a 401 that still happens is retried once after a refresh.
const REFRESH_AFTER_MS = 9 * 60 * 1000;
let lastAuth = 0;

export function keepFresh() {
  if (lastAuth && Date.now() - lastAuth > REFRESH_AFTER_MS && refresh()) {
    lastAuth = Date.now();
  }
}

/** Refreshes the access cookie, as the client does before the access token expires. */
export function refresh() {
  const res = http.post(
    `${BASE_URL}/api/auth/refresh`,
    null,
    unsafeParams('signin', 'POST /api/auth/refresh', { responseCallback: http.expectedStatuses(200, 204) }),
  );
  return res.status === 200 || res.status === 204;
}

/** A read; on 401 refreshes once and retries (the retry is what is measured). */
export function read(path, name, expected) {
  const params = {
    tags: { class: 'read', name },
    timeout: TIMEOUT,
    responseCallback: http.expectedStatuses(...(expected || [200])),
  };
  let res = http.get(`${BASE_URL}${path}`, params);
  if (res.status === 401 && refresh()) {
    res = http.get(`${BASE_URL}${path}`, params);
  }
  return res;
}

/** A write with JSON body; on 401 refreshes once and retries. */
export function write(path, name, body, expected) {
  const params = unsafeParams('write', name, {
    responseCallback: http.expectedStatuses(...(expected || [200])),
  });
  let res = http.post(`${BASE_URL}${path}`, body === undefined ? null : JSON.stringify(body), params);
  if (res.status === 401 && refresh()) {
    params.headers['X-XSRF-TOKEN'] = ensureCsrf();
    res = http.post(`${BASE_URL}${path}`, body === undefined ? null : JSON.stringify(body), params);
  }
  return res;
}

/** Uniform think time in seconds, [min, max]. */
export function think(min, max) {
  return min + Math.random() * (max - min);
}

/** Seeded account e-mails (qa/seed/generate_seed.py). */
export function studentEmail(n) {
  return `load-student-${String(n).padStart(5, '0')}@example.invalid`;
}

export function staffEmail(kind, n) {
  return `load-${kind}-${String(n).padStart(2, '0')}@example.invalid`;
}

export function password() {
  const p = __ENV.DMS_LOAD_STUDENT_PASSWORD;
  if (!p) {
    throw new Error('Set DMS_LOAD_STUDENT_PASSWORD (never commit it)');
  }
  return p;
}
