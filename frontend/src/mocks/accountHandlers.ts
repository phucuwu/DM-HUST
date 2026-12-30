import { http, HttpResponse, type HttpHandler } from 'msw'
import { ROLES, type Role } from '../api/types'
import { accountData, COMMON_PASSWORD, GOOGLE_AUTH_URL, LINK_TOKEN, RATE_LIMITED_EMAIL } from './accounts'
import { accounts, type MockAccount } from './fixtures'
import { housingData } from './housing'
import { reasonProblem } from './profileHandlers'
import { currentAccount, findAccount, findById, mockState } from './state'

// S2-F12 routes of identity and staff building access. Mock only.
const CSRF = 'mock-csrf-token'
const EMAIL = /^[^\s@]+@[^\s@]+\.[^\s@]+$/

const ok = <T,>(data: T, status = 200) => HttpResponse.json({ success: true, data, message: null }, { status })
const fail = (status: number, code: string, details: unknown[] = [], headers?: Record<string, string>) =>
  HttpResponse.json({ success: false, data: null, error: { code, message: code, details } }, { status, headers })
const invalid = (...problems: [string, string][]) =>
  fail(400, 'VALIDATION_FAILED', problems.map(([field, code]) => ({ field, code, message: code })))
const noContent = () => new HttpResponse(null, { status: 204 })

const csrfOk = (r: Request) => r.headers.get('X-XSRF-TOKEN') === CSRF

// The caller when they hold the role, else the refusal to answer with.
function caller(request: Request, role?: Role) {
  if (request.method !== 'GET' && !csrfOk(request)) return { refusal: fail(403, 'CSRF_INVALID') }
  const me = mockState.session && mockState.accessValid ? currentAccount() : undefined
  if (!me) return { refusal: fail(401, 'AUTH_REQUIRED') }
  if (role && !me.me.roles.includes(role)) return { refusal: fail(403, 'FORBIDDEN') }
  return { me: me.me }
}

const staffAccounts = () => [...accounts, ...mockState.extraAccounts].filter((a) => a.me.classification === 'STAFF')
const statusOf = (id: string) => (accountData.inactive.has(id) ? ('INACTIVE' as const) : ('ACTIVE' as const))
const view = (a: MockAccount) => ({
  accountId: a.me.accountId,
  fullName: a.me.fullName,
  email: a.me.email,
  roles: [...a.me.roles].sort(),
  status: statusOf(a.me.accountId),
})

const fold = (s: string) => s.normalize('NFD').replace(/[̀-ͯ]/g, '').replace(/đ/g, 'd').replace(/Đ/g, 'D').toLowerCase()

function matches(a: MockAccount, url: URL) {
  const name = url.searchParams.get('fullName')?.trim()
  const email = url.searchParams.get('email')?.trim()
  const status = url.searchParams.getAll('status')
  return (
    (!name || fold(a.me.fullName ?? '').includes(fold(name))) &&
    (!email || fold(a.me.email).includes(fold(email))) &&
    (!status.length || status.includes(statusOf(a.me.accountId)))
  )
}

function paginate<T>(items: T[], url: URL) {
  const page = Number(url.searchParams.get('page') ?? 0)
  const size = Number(url.searchParams.get('size') ?? 20)
  return { items: items.slice(page * size, page * size + size), page, size, totalElements: items.length, totalPages: Math.ceil(items.length / size) }
}

function roleProblem(roles: string[] | undefined): [string, string] | null {
  if (!roles?.length) return ['roles', 'REQUIRED']
  if (roles.some((r) => !(ROLES as readonly string[]).includes(r))) return ['roles', 'UNKNOWN_ROLE']
  if (roles.includes('STUDENT')) return ['roles', 'STUDENT_ROLE']
  return new Set(roles).size === roles.length ? null : ['roles', 'DUPLICATE_ROLE']
}

const lastAdministrator = (target: MockAccount) =>
  target.me.roles.includes('SYSTEM_ADMINISTRATOR') &&
  statusOf(target.me.accountId) === 'ACTIVE' &&
  !staffAccounts().some(
    (a) => a !== target && a.me.roles.includes('SYSTEM_ADMINISTRATOR') && statusOf(a.me.accountId) === 'ACTIVE',
  )

// The server ends the sessions of a changed account, the caller's own included.
function endSessionsOf(accountId: string) {
  if (currentAccount()?.me.accountId === accountId) {
    mockState.accessValid = false
    mockState.refreshValid = false
  }
}

function emailRequest(path: string) {
  return http.post(path, async ({ request }) => {
    if (!csrfOk(request)) return fail(403, 'CSRF_INVALID')
    const { email } = (await request.json()) as { email?: string }
    if (!email?.trim()) return invalid(['email', 'REQUIRED'])
    if (email.trim().toLowerCase() === RATE_LIMITED_EMAIL) return fail(429, 'RATE_LIMITED', [], { 'Retry-After': '42' })
    return ok({ message: 'accepted' }, 202)
  })
}

const linkUsable = (token?: string) => token === LINK_TOKEN && !accountData.usedTokens.has(token)

// Public routes; registered before the account gates, which let them through.
export const recoveryHandlers: HttpHandler[] = [
  emailRequest('/api/auth/password-reset-requests'),
  emailRequest('/api/auth/temporary-password/replacement-requests'),

  http.post('/api/auth/temporary-password/confirmations', async ({ request }) => {
    if (!csrfOk(request)) return fail(403, 'CSRF_INVALID')
    const { token } = (await request.json()) as { token?: string }
    if (!linkUsable(token)) return fail(409, 'LINK_UNUSABLE')
    accountData.usedTokens.add(token!)
    return ok({ message: 'accepted' }, 202)
  }),

  http.post('/api/auth/password-resets', async ({ request }) => {
    if (!csrfOk(request)) return fail(403, 'CSRF_INVALID')
    const { token, newPassword } = (await request.json()) as { token?: string; newPassword?: string }
    if (!linkUsable(token)) return fail(409, 'LINK_UNUSABLE')
    if (!newPassword) return invalid(['newPassword', 'REQUIRED'])
    if (newPassword.length < 8) return invalid(['newPassword', 'TOO_SHORT'])
    if (newPassword.length > 64) return invalid(['newPassword', 'TOO_LONG'])
    if (newPassword === COMMON_PASSWORD) return invalid(['newPassword', 'COMMON'])
    accountData.usedTokens.add(token!)
    mockState.session = null
    return noContent()
  }),

  http.post('/api/auth/google/sign-in-requests', ({ request }) => {
    if (!csrfOk(request)) return fail(403, 'CSRF_INVALID')
    if (!accountData.google.available) return fail(409, 'GOOGLE_NOT_CONFIGURED')
    return ok({ authorizationUrl: GOOGLE_AUTH_URL })
  }),
]

export const accountHandlers: HttpHandler[] = [
  http.get('/api/me/google-identity', ({ request }) => {
    const { refusal } = caller(request)
    if (refusal) return refusal
    const { available, linkedAt } = accountData.google
    return ok({ linked: linkedAt !== null, linkedAt, available })
  }),

  http.post('/api/me/google-identity/link-requests', ({ request }) => {
    const { refusal } = caller(request)
    if (refusal) return refusal
    if (accountData.google.linkedAt) return fail(409, 'GOOGLE_ALREADY_LINKED')
    if (!accountData.google.available) return fail(409, 'GOOGLE_NOT_CONFIGURED')
    return ok({ authorizationUrl: GOOGLE_AUTH_URL })
  }),

  http.get('/api/staff-accounts', ({ request }) => {
    const { refusal } = caller(request, 'SYSTEM_ADMINISTRATOR')
    if (refusal) return refusal
    const url = new URL(request.url)
    const roles = url.searchParams.getAll('role')
    const found = staffAccounts().filter((a) => matches(a, url) && (!roles.length || a.me.roles.some((r) => roles.includes(r))))
    found.sort((a, b) => (a.me.fullName ?? '').localeCompare(b.me.fullName ?? '', 'vi'))
    return ok(paginate(found.map(view), url))
  }),

  http.post('/api/staff-accounts', async ({ request }) => {
    const { refusal } = caller(request, 'SYSTEM_ADMINISTRATOR')
    if (refusal) return refusal
    const body = (await request.json()) as { fullName?: string; email?: string; roles?: Role[] }
    const fullName = body.fullName?.trim() ?? ''
    const email = body.email?.trim() ?? ''
    const problems: [string, string][] = []
    if (!fullName) problems.push(['fullName', 'REQUIRED'])
    else if (fullName.length > 200) problems.push(['fullName', 'TOO_LONG'])
    if (!email) problems.push(['email', 'REQUIRED'])
    else if (email.length > 254 || !EMAIL.test(email)) problems.push(['email', 'EMAIL'])
    const roles = roleProblem(body.roles)
    if (roles) problems.push(roles)
    if (problems.length) return invalid(...problems)
    if (findAccount(email)) return fail(409, 'EMAIL_ALREADY_USED')
    const account: MockAccount = {
      me: { accountId: crypto.randomUUID(), email, classification: 'STAFF', fullName, roles: body.roles!, mustChangePassword: true, profileStatus: null },
    }
    mockState.extraAccounts.push(account)
    return ok({ ...view(account), temporaryPassword: 'Nv4#tR8mQ2wL6yHc', expiresAt: '2027-01-01T10:00:00+07:00' }, 201)
  }),

  http.put('/api/staff-accounts/:accountId/roles', async ({ request, params }) => {
    const { refusal } = caller(request, 'SYSTEM_ADMINISTRATOR')
    if (refusal) return refusal
    const reason = await reasonProblem(request.clone())
    if (reason) return reason
    const { roles } = (await request.json()) as { roles?: Role[] }
    const problem = roleProblem(roles)
    if (problem) return invalid(problem)
    const target = findById(String(params.accountId))
    if (!target) return fail(404, 'NOT_FOUND')
    if (target.me.classification !== 'STAFF') return invalid(['accountId', 'NOT_STAFF'])
    const wanted = [...roles!].sort()
    const changed = [...target.me.roles].sort().join() !== wanted.join()
    if (changed) {
      if (!wanted.includes('SYSTEM_ADMINISTRATOR') && lastAdministrator(target)) return fail(409, 'LAST_ADMINISTRATOR')
      target.me.roles = wanted
      endSessionsOf(target.me.accountId)
    }
    return ok({ accountId: target.me.accountId, roles: wanted, status: statusOf(target.me.accountId), changed })
  }),

  // Staff accounts only; a student falls through to the handler of profileHandlers.
  ...(['deactivate', 'reactivate'] as const).map((action) =>
    http.post(`/api/accounts/:accountId/${action}`, async ({ request, params }) => {
      const target = findById(String(params.accountId))
      if (target?.me.classification !== 'STAFF') return undefined
      const { refusal } = caller(request, 'SYSTEM_ADMINISTRATOR')
      if (refusal) return refusal
      const reason = await reasonProblem(request)
      if (reason) return reason
      const id = target.me.accountId
      const next = action === 'deactivate' ? 'INACTIVE' : 'ACTIVE'
      const changed = statusOf(id) !== next
      if (changed && next === 'INACTIVE') {
        if (lastAdministrator(target)) return fail(409, 'LAST_ADMINISTRATOR')
        accountData.inactive.add(id)
        endSessionsOf(id)
      } else if (changed) accountData.inactive.delete(id)
      return ok({ accountId: id, accountStatus: next, changed })
    }),
  ),

  http.get('/api/staff-building-access', ({ request }) => {
    const { refusal } = caller(request, 'ACCOMMODATION_STAFF')
    if (refusal) return refusal
    const url = new URL(request.url)
    const wanted = url.searchParams.getAll('building')
    const found = staffAccounts().filter(
      (a) =>
        a.me.roles.includes('ACCOMMODATION_STAFF') &&
        matches(a, url) &&
        (!wanted.length || (accountData.buildings.get(a.me.accountId) ?? []).some((id) => wanted.includes(id))),
    )
    found.sort((a, b) => (a.me.fullName ?? '').localeCompare(b.me.fullName ?? '', 'vi'))
    return ok(paginate(found.map((a) => ({ ...view(a), roles: undefined, buildings: buildingsOf(a.me.accountId) })), url))
  }),

  http.put('/api/staff-building-access/:accountId', async ({ request, params }) => {
    const { me, refusal } = caller(request, 'ACCOMMODATION_STAFF')
    if (refusal) return refusal
    const id = String(params.accountId)
    if (me.accountId === id) return fail(403, 'SELF_ASSIGNMENT')
    const reason = await reasonProblem(request.clone())
    if (reason) return reason
    const { add = [], remove = [] } = (await request.json()) as { add?: string[]; remove?: string[] }
    if (!add.length && !remove.length) return invalid(['add', 'REQUIRED'])
    if (add.some((b) => remove.includes(b))) return invalid(['remove', 'CONFLICTING'])
    const known = (ids: string[], deletedToo: boolean) =>
      ids.every((b) => housingData.buildings.some((x) => x.id === b && (deletedToo || !x.deleted)))
    if (!known(add, false)) return invalid(['add', 'REFERENCE_NOT_FOUND'])
    if (!known(remove, true)) return invalid(['remove', 'REFERENCE_NOT_FOUND'])
    const target = findById(id)
    if (!target) return fail(404, 'NOT_FOUND')
    if (!target.me.roles.includes('ACCOMMODATION_STAFF')) return fail(409, 'NOT_ACCOMMODATION_STAFF')
    const before = accountData.buildings.get(id) ?? []
    const after = [...before.filter((b) => !remove.includes(b)), ...add.filter((b) => !before.includes(b))]
    accountData.buildings.set(id, after)
    const changed = before.length !== after.length || before.some((b) => !after.includes(b))
    return ok({ accountId: id, fullName: null, email: null, status: null, buildings: buildingsOf(id), changed })
  }),
]

function buildingsOf(accountId: string) {
  return (accountData.buildings.get(accountId) ?? []).map((id) => ({ id, code: housingData.buildings.find((b) => b.id === id)?.code ?? id }))
}
