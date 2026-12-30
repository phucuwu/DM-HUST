import { http, HttpResponse, type HttpHandler } from 'msw'
import { accountHandlers, recoveryHandlers } from './accountHandlers'
import { applicationHandlers } from './applicationHandlers'
import { financeHandlers } from './financeHandlers'
import { residencyHandlers } from './residencyHandlers'
import { noticeHandlers } from './noticeHandlers'
import { paymentsFinanceHandlers } from './paymentsFinanceHandlers'
import { paymentsStudentHandlers } from './paymentsStudentHandlers'
import { capacityHistory, MOCK_PASSWORD, occupancy, rentHistory } from './fixtures'
import { housingHandlers } from './housingHandlers'
import { profileHandlers } from './profileHandlers'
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

// The backend's two account gates, checked before any business handler
// (ForcedPasswordChangeFilter, PreApprovalAllowlistFilter).
const PASSWORD_ALLOWED = ['POST /api/me/password', 'POST /api/auth/logout', 'GET /api/auth/csrf']
const PRE_APPROVAL_ALLOWED = [
  'GET /api/me',
  'GET /api/me/student-profile',
  'GET /api/me/student-profile/history',
  'PUT /api/me/student-profile',
  'POST /api/me/password',
  'POST /api/auth/logout',
  'GET /api/auth/csrf',
]
const PUBLIC = ['POST /api/auth/login', 'POST /api/auth/register', 'POST /api/auth/refresh']

const accountGates = http.all('/api/*', ({ request }) => {
  const operation = `${request.method} ${new URL(request.url).pathname}`
  const account = signedIn()
  if (!account || PUBLIC.includes(operation)) return undefined
  if (account.me.mustChangePassword && !PASSWORD_ALLOWED.includes(operation)) {
    return fail(403, 'PASSWORD_CHANGE_REQUIRED', 'Password change required')
  }
  if (account.me.classification === 'STUDENT' && account.me.profileStatus !== 'APPROVED' && !PRE_APPROVAL_ALLOWED.includes(operation)) {
    return fail(403, 'PROFILE_NOT_APPROVED', 'Profile not approved')
  }
  return undefined
})

export const handlers: HttpHandler[] = [
  ...recoveryHandlers,
  accountGates,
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

  http.get('/api/occupancy', ({ request }) => {
    const account = signedIn()
    if (!account) return authRequired()
    const allowed = account.me.roles.some((r) => r === 'HOUSING_MANAGER' || r === 'ACCOMMODATION_STAFF')
    if (!allowed) return forbidden()
    const q = new URL(request.url).searchParams
    const roomStatus = q.get('roomStatus')
    if (roomStatus && !['Available', 'UnderMaintenance', 'Inactive'].includes(roomStatus)) {
      return fail(400, 'VALIDATION_FAILED', 'Invalid roomStatus', [{ field: 'roomStatus', code: 'NOT_ALLOWED', message: 'x' }])
    }
    const building = q.get('building')
    const rooms = occupancy.rooms.filter((r) => (!building || r.building === building) && (!roomStatus || r.roomStatus === roomStatus))
    const buildings = occupancy.buildings.filter((b) => !building || b.building === building)
    return ok({ ...occupancy, rooms, buildings })
  }),
  ...(['rent-history', 'capacity-history'] as const).map((kind) =>
    http.get('/api/occupancy/' + kind, ({ request }) => {
      const account = signedIn()
      if (!account) return authRequired()
      // ROOM_*_HISTORY_READ: Housing Manager and Accommodation Staff only (T014).
      if (!account.me.roles.some((r) => r === 'HOUSING_MANAGER' || r === 'ACCOMMODATION_STAFF')) return forbidden()
      const building = new URL(request.url).searchParams.get('building')
      if (building !== null && !building.trim()) {
        return fail(400, 'VALIDATION_FAILED', 'Invalid', [{ field: 'building', code: 'NOT_BLANK', message: 'x' }])
      }
      const data = kind === 'rent-history' ? rentHistory : capacityHistory
      return ok({ ...data, entries: data.entries.filter((e) => !building || e.building === building) })
    }),
  ),
  ...accountHandlers,
  ...profileHandlers,
  ...housingHandlers,
  ...applicationHandlers,
  ...residencyHandlers,
  ...noticeHandlers,
  ...paymentsStudentHandlers,
  ...paymentsFinanceHandlers,
  ...financeHandlers,
]
