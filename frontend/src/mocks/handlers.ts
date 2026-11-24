import { http, HttpResponse, type HttpHandler } from 'msw'
import { MOCK_PASSWORD, occupancy, openCorrectionRequestCount, pendingProfileCount } from './fixtures'
import { currentAccount, findAccount, mockState } from './state'

// Follows the specs/002, 003 and 005 contracts. Mock only; never in a production build.
export const MOCK_CSRF = 'mock-csrf-token'

function ok<T>(data: T, status = 200) {
  return HttpResponse.json({ success: true, data, message: null }, { status })
}

function fail(status: number, code: string, message: string, details: unknown[] = []) {
  return HttpResponse.json({ success: false, data: null, error: { code, message, details } }, { status })
}

const authRequired = () => fail(401, 'AUTH_REQUIRED', 'Authentication required')
const csrfInvalid = () => fail(403, 'CSRF_INVALID', 'Invalid CSRF token')
const forbidden = () => fail(403, 'FORBIDDEN', 'Forbidden')
const csrfOk = (request: Request) => request.headers.get('X-XSRF-TOKEN') === MOCK_CSRF

function signedIn() {
  if (!mockState.session || !mockState.accessValid) return null
  return currentAccount() ?? null
}

const countPage = (totalElements: number) => ({ items: [], page: 0, size: 1, totalElements, totalPages: totalElements })

export const handlers: HttpHandler[] = [
  http.get('/api/auth/csrf', () => {
    document.cookie = `XSRF-TOKEN=${MOCK_CSRF}; path=/`
    return new HttpResponse(null, { status: 204 })
  }),

  http.post('/api/auth/register', async ({ request }) => {
    if (!csrfOk(request)) return csrfInvalid()
    const body = (await request.json()) as { email: string; password: string }
    if (findAccount(body.email)) return fail(409, 'EMAIL_ALREADY_USED', 'Email already in use')
    const accountId = crypto.randomUUID()
    mockState.extraAccounts.push({
      me: { accountId, email: body.email, classification: 'STUDENT', fullName: null, roles: ['STUDENT'], mustChangePassword: false, profileStatus: 'NOT_SUBMITTED' },
    })
    return ok({ accountId, email: body.email, classification: 'STUDENT' }, 201)
  }),

  http.post('/api/auth/login', async ({ request }) => {
    if (!csrfOk(request)) return csrfInvalid()
    const body = (await request.json()) as { email: string; password: string }
    const account = findAccount(body.email)
    if (!account || body.password !== MOCK_PASSWORD) return fail(401, 'AUTH_INVALID_CREDENTIALS', 'Invalid credentials')
    mockState.session = account.me.email
    mockState.accessValid = true
    mockState.refreshValid = true
    return ok(account.me)
  }),

  http.post('/api/auth/refresh', ({ request }) => {
    mockState.refreshCalls += 1
    if (!csrfOk(request) || !mockState.session || !mockState.refreshValid) return authRequired()
    mockState.accessValid = true
    return new HttpResponse(null, { status: 204 })
  }),

  http.post('/api/auth/logout', ({ request }) => {
    if (!csrfOk(request)) return csrfInvalid()
    if (mockState.failLogout) return fail(500, 'INTERNAL_ERROR', 'Internal error')
    if (!signedIn()) return authRequired()
    mockState.session = null
    return new HttpResponse(null, { status: 204 })
  }),

  http.get('/api/me', () => {
    const account = signedIn()
    return account ? ok(account.me) : authRequired()
  }),

  http.post('/api/me/password', async ({ request }) => {
    if (!csrfOk(request)) return csrfInvalid()
    const account = signedIn()
    if (!account) return authRequired()
    const body = (await request.json()) as { currentPassword: string; newPassword: string }
    if (body.currentPassword !== MOCK_PASSWORD) {
      return fail(400, 'VALIDATION_FAILED', 'Validation failed', [
        { field: 'currentPassword', code: 'INVALID', message: 'Wrong password' },
      ])
    }
    account.me.mustChangePassword = false
    return new HttpResponse(null, { status: 204 })
  }),

  http.get('/api/me/home', () => {
    const account = signedIn()
    if (!account) return authRequired()
    if (!account.home) return forbidden()
    if (account.me.profileStatus !== 'APPROVED') return fail(403, 'PROFILE_NOT_APPROVED', 'Profile not approved')
    return ok(account.home)
  }),

  http.get('/api/student-profiles', () => {
    const account = signedIn()
    if (!account) return authRequired()
    return account.me.roles.includes('HOUSING_MANAGER') ? ok(countPage(pendingProfileCount)) : forbidden()
  }),

  http.get('/api/admin/correction-requests', () => {
    const account = signedIn()
    if (!account) return authRequired()
    return account.me.roles.includes('SYSTEM_ADMINISTRATOR') ? ok(countPage(openCorrectionRequestCount)) : forbidden()
  }),

  http.get('/api/occupancy', () => {
    const account = signedIn()
    if (!account) return authRequired()
    const allowed = account.me.roles.some((r) => r === 'HOUSING_MANAGER' || r === 'ACCOMMODATION_STAFF')
    return allowed ? ok(occupancy) : forbidden()
  }),
]
