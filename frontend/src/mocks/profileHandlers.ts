import { http, HttpResponse, type HttpHandler } from 'msw'
import type { CorrectionRequest, HistoryEntry, Role, StudentProfile, StudentProfileView } from '../api/types'
import { students } from './profiles'
import { currentAccount, findAccount, findById, mockState } from './state'

// S1-F07 and S1-F08 operations of identity-api.yaml and student-api.yaml. Mock only.
const CSRF = 'mock-csrf-token'

const ok = <T,>(data: T, status = 200) => HttpResponse.json({ success: true, data, message: null }, { status })
const fail = (status: number, code: string, details: unknown[] = []) =>
  HttpResponse.json({ success: false, data: null, error: { code, message: code, details } }, { status })

function caller() {
  if (!mockState.session || !mockState.accessValid) return null
  return currentAccount() ?? null
}

const has = (roles: Role[], role: Role) => roles.includes(role)
const csrfOk = (r: Request) => r.headers.get('X-XSRF-TOKEN') === CSRF

// The backend refuses these account actions without a reason of 1 to 500 characters.
export async function reasonProblem(request: Request) {
  const body = (await request.json().catch(() => null)) as { reason?: string } | null
  const reason = body?.reason?.trim()
  if (!reason) return fail(400, 'VALIDATION_FAILED', [{ field: 'reason', code: 'REQUIRED', message: 'x' }])
  return reason.length > 500 ? fail(400, 'VALIDATION_FAILED', [{ field: 'reason', code: 'TOO_LONG', message: 'x' }]) : null
}

function paginate<T>(items: T[], url: URL) {
  const page = Number(url.searchParams.get('page') ?? 0)
  const size = Number(url.searchParams.get('size') ?? 20)
  return {
    items: items.slice(page * size, page * size + size),
    page,
    size,
    totalElements: items.length,
    totalPages: Math.ceil(items.length / size),
  }
}

const fold = (s: string) => s.normalize('NFD').replace(/[̀-ͯ]/g, '').replace(/đ/g, 'd').replace(/Đ/g, 'D').toLowerCase()

function addHistory(accountId: string, entry: Omit<HistoryEntry, 'occurredAt'>) {
  students.get(accountId)?.history.unshift({ occurredAt: new Date().toISOString(), ...entry })
}

function syncMe(profile: StudentProfile) {
  const account = findById(profile.accountId)
  if (!account) return
  account.me.profileStatus = profile.status
  account.me.fullName = profile.fullName
  account.me.email = profile.email
  if (account.home) account.home.profile = { studentId: profile.studentId, fullName: profile.fullName, profileStatus: profile.status }
}

// Field matrix of specs/003-student-accounts/spec.md, as ProfileVisibility shapes it:
// only the System Administrator receives `version`.
function viewFor(roles: Role[], p: StudentProfile, accountStatus: 'ACTIVE' | 'INACTIVE'): StudentProfileView {
  const base = { accountId: p.accountId, studentId: p.studentId, fullName: p.fullName, email: p.email }
  if (has(roles, 'SYSTEM_ADMINISTRATOR') || has(roles, 'HOUSING_MANAGER')) {
    return { ...base, phone: p.phone, faculty: p.faculty, academicProgram: p.academicProgram, enrollmentStatus: p.enrollmentStatus, gender: p.gender, profileStatus: p.status, rejectionReason: p.rejectionReason, reviewedAt: p.status === 'PENDING' ? null : '2026-11-19T10:00:00+07:00', reviewedByRole: p.status === 'PENDING' ? null : 'HOUSING_MANAGER', accountStatus, ...(has(roles, 'SYSTEM_ADMINISTRATOR') ? { version: p.version } : {}) }
  }
  if (has(roles, 'ACCOMMODATION_STAFF')) {
    return { ...base, phone: p.phone, faculty: p.faculty, academicProgram: p.academicProgram, enrollmentStatus: p.enrollmentStatus, gender: p.gender, accountStatus }
  }
  return base
}

const seesAllStates = (roles: Role[]) => has(roles, 'SYSTEM_ADMINISTRATOR') || has(roles, 'HOUSING_MANAGER')
const isStaff = (roles: Role[]) => !has(roles, 'STUDENT')
const limited = (roles: Role[]) => !seesAllStates(roles) && !has(roles, 'ACCOMMODATION_STAFF')

export const profileHandlers: HttpHandler[] = [
  // Own profile (identity-api)
  http.get('/api/me/student-profile', () => {
    const me = caller()
    if (!me) return fail(401, 'AUTH_REQUIRED')
    const record = students.get(me.me.accountId)
    if (!record) return fail(403, 'FORBIDDEN')
    return record.profile ? ok(record.profile) : fail(404, 'NOT_FOUND')
  }),

  http.put('/api/me/student-profile', async ({ request }) => {
    if (!csrfOk(request)) return fail(403, 'CSRF_INVALID')
    const me = caller()
    if (!me) return fail(401, 'AUTH_REQUIRED')
    const record = students.get(me.me.accountId)
    if (!record) return fail(403, 'FORBIDDEN')
    const input = (await request.json()) as Omit<StudentProfile, 'accountId' | 'email' | 'status' | 'submittedAt' | 'rejectionReason' | 'version'>
    if (!input.studentId?.trim() || !input.fullName?.trim()) {
      return fail(400, 'VALIDATION_FAILED', [{ field: input.studentId?.trim() ? 'fullName' : 'studentId', code: 'REQUIRED', message: 'required' }])
    }
    const current = record.profile
    if (current?.status === 'APPROVED') {
      const keys = ['studentId', 'fullName', 'faculty', 'academicProgram', 'enrollmentStatus', 'gender'] as const
      if (keys.some((k) => (input[k] ?? null) !== (current[k] ?? null))) return fail(403, 'FORBIDDEN')
      if (input.phone !== current.phone) {
        addHistory(me.me.accountId, { event: 'PROFILE_PHONE_UPDATED', actorRole: 'STUDENT', changes: [{ field: 'phone', oldValue: current.phone, newValue: input.phone }], reason: null })
        current.phone = input.phone
        current.version += 1
      }
      return ok(current)
    }
    const taken = [...students.values()].some(
      (s) => s.profile && s.profile.accountId !== me.me.accountId && s.profile.status !== 'REJECTED' && s.profile.studentId === input.studentId.trim(),
    )
    if (taken) return fail(409, 'STUDENT_ID_TAKEN')
    const profile: StudentProfile = {
      ...input,
      studentId: input.studentId.trim(),
      fullName: input.fullName.trim(),
      accountId: me.me.accountId,
      email: me.me.email,
      status: 'PENDING',
      submittedAt: new Date().toISOString(),
      rejectionReason: null,
      version: (current?.version ?? 0) + 1,
    }
    record.profile = profile
    syncMe(profile)
    addHistory(me.me.accountId, { event: 'PROFILE_SUBMITTED', actorRole: 'STUDENT', changes: [], reason: null })
    return ok(profile)
  }),

  // Review queue (identity-api)
  http.get('/api/student-profiles', ({ request }) => {
    const me = caller()
    if (!me) return fail(401, 'AUTH_REQUIRED')
    if (!has(me.me.roles, 'ACCOMMODATION_STAFF')) return fail(403, 'FORBIDDEN')
    const pending = [...students.values()]
      .filter((s) => s.profile?.status === 'PENDING' && s.accountStatus === 'ACTIVE')
      .map((s) => s.profile!)
      .sort((a, b) => a.submittedAt.localeCompare(b.submittedAt))
    return ok(paginate(pending, new URL(request.url)))
  }),

  ...(['approve', 'reject'] as const).map((action) =>
    http.post(`/api/student-profiles/:accountId/${action}`, async ({ request, params }) => {
      if (!csrfOk(request)) return fail(403, 'CSRF_INVALID')
      const me = caller()
      if (!me) return fail(401, 'AUTH_REQUIRED')
      if (!has(me.me.roles, 'ACCOMMODATION_STAFF')) return fail(403, 'FORBIDDEN')
      const body = (await request.json()) as { version: number; reason?: string }
      const profile = students.get(String(params.accountId))?.profile
      if (!profile) return fail(404, 'NOT_FOUND')
      if (action === 'reject' && !body.reason?.trim()) return fail(400, 'VALIDATION_FAILED', [{ field: 'reason', code: 'REQUIRED', message: 'required' }])
      if (profile.status !== 'PENDING') return fail(409, 'PROFILE_STATE_CONFLICT')
      if (profile.version !== body.version) return fail(409, 'PROFILE_VERSION_CONFLICT')
      profile.status = action === 'approve' ? 'APPROVED' : 'REJECTED'
      profile.rejectionReason = action === 'reject' ? body.reason!.trim() : null
      profile.version += 1
      syncMe(profile)
      addHistory(profile.accountId, {
        event: action === 'approve' ? 'PROFILE_APPROVED' : 'PROFILE_REJECTED',
        actorRole: 'ACCOMMODATION_STAFF',
        changes: [],
        reason: profile.rejectionReason,
      })
      return ok(profile)
    }),
  ),

  // Own history and correction requests (student-api)
  http.get('/api/me/student-profile/history', ({ request }) => {
    const me = caller()
    if (!me) return fail(401, 'AUTH_REQUIRED')
    const record = students.get(me.me.accountId)
    if (!record) return fail(403, 'FORBIDDEN')
    if (me.home) me.home.adminChangeNotice = null
    return ok(paginate(record.history, new URL(request.url)))
  }),

  http.get('/api/me/student-profile/correction-requests', ({ request }) => {
    const me = caller()
    if (!me) return fail(401, 'AUTH_REQUIRED')
    const record = students.get(me.me.accountId)
    if (!record) return fail(403, 'FORBIDDEN')
    const own = [...record.requests].sort((a, b) => b.submittedAt.localeCompare(a.submittedAt))
    return ok(paginate(own, new URL(request.url)))
  }),

  http.post('/api/me/student-profile/correction-requests', async ({ request }) => {
    if (!csrfOk(request)) return fail(403, 'CSRF_INVALID')
    const me = caller()
    if (!me) return fail(401, 'AUTH_REQUIRED')
    const record = students.get(me.me.accountId)
    if (!record) return fail(403, 'FORBIDDEN')
    if (record.profile?.status !== 'APPROVED') return fail(403, 'PROFILE_NOT_APPROVED')
    if (record.requests.some((r) => r.status === 'OPEN')) return fail(409, 'CORRECTION_REQUEST_ALREADY_OPEN')
    const body = (await request.json()) as { changes: CorrectionRequest['changes']; reason: string }
    if (!body.reason?.trim() || Object.keys(body.changes ?? {}).length === 0) return fail(400, 'VALIDATION_FAILED', [{ field: 'reason', code: 'REQUIRED', message: 'required' }])
    const created: CorrectionRequest = {
      requestId: crypto.randomUUID(),
      status: 'OPEN',
      changes: body.changes,
      reason: body.reason.trim(),
      submittedAt: new Date().toISOString(),
      decidedAt: null,
      decisionReason: null,
    }
    record.requests.push(created)
    addHistory(me.me.accountId, { event: 'CORRECTION_REQUESTED', actorRole: 'STUDENT', changes: [], reason: created.reason })
    return ok(created, 201)
  }),

  // Correction queue (student-api)
  http.get('/api/correction-requests', ({ request }) => {
    const me = caller()
    if (!me) return fail(401, 'AUTH_REQUIRED')
    if (!has(me.me.roles, 'SYSTEM_ADMINISTRATOR')) return fail(403, 'FORBIDDEN')
    const open = [...students.values()]
      .flatMap((s) => s.requests.filter((r) => r.status === 'OPEN').map((r) => ({ ...r, studentId: s.profile?.studentId, fullName: s.profile?.fullName })))
      .sort((a, b) => a.submittedAt.localeCompare(b.submittedAt))
    return ok(paginate(open, new URL(request.url)))
  }),

  ...(['approve', 'reject'] as const).map((action) =>
    http.post(`/api/correction-requests/:requestId/${action}`, async ({ request, params }) => {
      if (!csrfOk(request)) return fail(403, 'CSRF_INVALID')
      const me = caller()
      if (!me) return fail(401, 'AUTH_REQUIRED')
      if (!has(me.me.roles, 'SYSTEM_ADMINISTRATOR')) return fail(403, 'FORBIDDEN')
      const owner = [...students.values()].find((s) => s.requests.some((r) => r.requestId === params.requestId))
      const req = owner?.requests.find((r) => r.requestId === params.requestId)
      if (!owner?.profile || !req) return fail(404, 'NOT_FOUND')
      const body = action === 'reject' ? ((await request.json()) as { reason?: string }) : {}
      if (action === 'reject' && !body.reason?.trim()) return fail(400, 'VALIDATION_FAILED', [{ field: 'reason', code: 'REQUIRED', message: 'required' }])
      if (req.status !== 'OPEN') return fail(409, 'CORRECTION_REQUEST_STATE_CONFLICT')
      if (action === 'approve') {
        const email = req.changes.email
        if (email && findAccount(email) && findAccount(email)!.me.accountId !== owner.profile.accountId) return fail(409, 'EMAIL_ALREADY_USED')
        Object.assign(owner.profile, req.changes)
        owner.profile.version += 1
        syncMe(owner.profile)
      }
      req.status = action === 'approve' ? 'APPROVED' : 'REJECTED'
      req.decidedAt = new Date().toISOString()
      req.decisionReason = body.reason?.trim() ?? null
      addHistory(owner.profile.accountId, {
        event: action === 'approve' ? 'CORRECTION_REQUEST_APPROVED' : 'CORRECTION_REQUEST_REJECTED',
        actorRole: 'SYSTEM_ADMINISTRATOR',
        changes: [],
        reason: req.decisionReason,
      })
      return ok(req)
    }),
  ),

  // Staff student pages (student-api)
  http.get('/api/students', ({ request }) => {
    const me = caller()
    if (!me) return fail(401, 'AUTH_REQUIRED')
    const roles = me.me.roles
    if (!isStaff(roles)) return fail(403, 'FORBIDDEN')
    const url = new URL(request.url)
    const q = url.searchParams
    const hidden = ['phone', 'faculty', 'program', 'enrollmentStatus', 'gender', 'accountStatus', 'profileStatus']
    if (limited(roles) && hidden.some((h) => q.has(h))) return fail(403, 'FORBIDDEN')
    const statuses = q.getAll('accountStatus').length ? q.getAll('accountStatus') : ['ACTIVE']
    const list = [...students.values()]
      .filter((s) => s.profile && (seesAllStates(roles) || s.profile.status === 'APPROVED'))
      .filter((s) => statuses.includes(s.accountStatus))
      .filter((s) => !q.get('studentId') || s.profile!.studentId.startsWith(q.get('studentId')!))
      .filter((s) => !q.get('name') || fold(s.profile!.fullName).includes(fold(q.get('name')!)))
      .filter((s) => !q.get('email') || s.profile!.email.toLowerCase().includes(q.get('email')!.toLowerCase()))
      .filter((s) => !q.getAll('enrollmentStatus').length || q.getAll('enrollmentStatus').includes(String(s.profile!.enrollmentStatus)))
      .filter((s) => !q.getAll('gender').length || q.getAll('gender').includes(String(s.profile!.gender)))
      .filter((s) => !q.getAll('profileStatus').length || q.getAll('profileStatus').includes(s.profile!.status))
    const sort = q.get('sort') ?? 'studentId'
    const key = sort.replace('-', '') as 'studentId' | 'fullName' | 'submittedAt'
    list.sort((a, b) => a.profile![key].localeCompare(b.profile![key]) * (sort.startsWith('-') ? -1 : 1))
    return ok(paginate(list.map((s) => viewFor(roles, s.profile!, s.accountStatus)), url))
  }),

  http.get('/api/students/:accountId', ({ params }) => {
    const me = caller()
    if (!me) return fail(401, 'AUTH_REQUIRED')
    if (!isStaff(me.me.roles)) return fail(403, 'FORBIDDEN')
    const s = students.get(String(params.accountId))
    if (!s?.profile || (!seesAllStates(me.me.roles) && s.profile.status !== 'APPROVED')) return fail(404, 'NOT_FOUND')
    return ok(viewFor(me.me.roles, s.profile, s.accountStatus))
  }),

  http.patch('/api/students/:accountId', async ({ request, params }) => {
    if (!csrfOk(request)) return fail(403, 'CSRF_INVALID')
    const me = caller()
    if (!me) return fail(401, 'AUTH_REQUIRED')
    if (!has(me.me.roles, 'SYSTEM_ADMINISTRATOR')) return fail(403, 'FORBIDDEN')
    const s = students.get(String(params.accountId))
    if (!s?.profile) return fail(404, 'NOT_FOUND')
    const body = (await request.json()) as Record<string, unknown> & { version: number }
    if ('studentId' in body || 'phone' in body) return fail(400, 'VALIDATION_FAILED', [{ field: 'studentId' in body ? 'studentId' : 'phone', code: 'FIELD_NOT_EDITABLE', message: 'x' }])
    if (s.profile.status !== 'APPROVED') return fail(409, 'PROFILE_STATE_CONFLICT')
    if (body.version !== s.profile.version) return fail(409, 'PROFILE_VERSION_CONFLICT')
    const email = body.email as string | undefined
    if (email && findAccount(email) && findAccount(email)!.me.accountId !== s.profile.accountId) return fail(409, 'EMAIL_ALREADY_USED')
    const changes: Record<string, unknown> = { ...body }
    delete changes.version
    const changed = Object.entries(changes).map(([field, value]) => ({
      field,
      oldValue: (s.profile as unknown as Record<string, string | null>)[field] ?? null,
      newValue: (value as string | null) ?? null,
    }))
    Object.assign(s.profile, changes)
    s.profile.version += 1
    syncMe(s.profile)
    addHistory(s.profile.accountId, { event: 'PROFILE_CORRECTED', actorRole: 'SYSTEM_ADMINISTRATOR', changes: changed, reason: null })
    const target = findById(s.profile.accountId)
    if (target?.home) target.home.adminChangeNotice = { changedAt: new Date().toISOString() }
    return ok(viewFor(me.me.roles, s.profile, s.accountStatus))
  }),

  ...(['deactivate', 'reactivate'] as const).map((action) =>
    http.post(`/api/accounts/:accountId/${action}`, async ({ request, params }) => {
      if (!csrfOk(request)) return fail(403, 'CSRF_INVALID')
      const me = caller()
      if (!me) return fail(401, 'AUTH_REQUIRED')
      if (!has(me.me.roles, 'SYSTEM_ADMINISTRATOR')) return fail(403, 'FORBIDDEN')
      const s = students.get(String(params.accountId))
      if (!s) return fail(404, 'NOT_FOUND')
      const invalid = await reasonProblem(request)
      if (invalid) return invalid
      const next = action === 'deactivate' ? 'INACTIVE' : 'ACTIVE'
      const changed = s.accountStatus !== next
      s.accountStatus = next
      return ok({ accountId: String(params.accountId), accountStatus: next, changed })
    }),
  ),

  http.post('/api/accounts/:accountId/password-reset', async ({ request, params }) => {
    if (!csrfOk(request)) return fail(403, 'CSRF_INVALID')
    const me = caller()
    if (!me) return fail(401, 'AUTH_REQUIRED')
    if (!has(me.me.roles, 'SYSTEM_ADMINISTRATOR') || me.me.accountId === params.accountId) return fail(403, 'FORBIDDEN')
    const target = findById(String(params.accountId))
    if (!target) return fail(404, 'NOT_FOUND')
    const invalid = await reasonProblem(request)
    if (invalid) return invalid
    target.me.mustChangePassword = true
    return HttpResponse.json(
      { success: true, data: { temporaryPassword: 'Tm7#kQ2v9Lx4Pz8w', expiresAt: '2027-01-01T10:00:00+07:00' }, message: null },
      { headers: { 'Cache-Control': 'no-store' } },
    )
  }),
]
