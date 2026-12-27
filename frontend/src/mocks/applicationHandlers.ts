import { http, HttpResponse, type HttpHandler } from 'msw'
import type { ApplicationInput, Me } from '../api/types'
import { applicationData, at, latestAppeal, toOwn, type MockApplication } from './applications'
import { currentAccount, mockState } from './state'

// Routes of specs/013-s2-applications/contracts/http-api.md. Mock only.
const CSRF = 'mock-csrf-token'

const ok = <T,>(data: T, status = 200) => HttpResponse.json({ success: true, data, message: null }, { status })
const fail = (status: number, code: string, fields: string[] = []) =>
  HttpResponse.json(
    { success: false, data: null, error: { code, message: code, details: fields.map((field) => ({ field, code: 'INVALID', message: code })) } },
    { status },
  )

const me = (): Me | null => (mockState.session && mockState.accessValid ? (currentAccount()?.me ?? null) : null)

function page<T>(items: T[], url: URL) {
  const p = Number(url.searchParams.get('page') ?? 0)
  const size = Number(url.searchParams.get('size') ?? 20)
  return { items: items.slice(p * size, p * size + size), page: p, size, totalElements: items.length, totalPages: Math.ceil(items.length / size) }
}

function denied(request: Request, allowed: (me: Me) => boolean) {
  if (request.method !== 'GET' && request.headers.get('X-XSRF-TOKEN') !== CSRF) return fail(403, 'CSRF_INVALID')
  const caller = me()
  if (!caller) return fail(401, 'AUTH_REQUIRED')
  return allowed(caller) ? null : fail(403, 'FORBIDDEN')
}

const isStudent = (m: Me) => m.classification === 'STUDENT'
const active = (a: MockApplication) => ['SUBMITTED', 'UNDER_REVIEW', 'APPROVED'].includes(a.status)
const newestFirst = (a: MockApplication, b: MockApplication) => b.submittedAt.localeCompare(a.submittedAt) || a.reference.localeCompare(b.reference)
const isOpen = (intakeId: string) => {
  const i = applicationData.intakes.find((x) => x.id === intakeId)
  const now = Date.now()
  return i?.status === 'PUBLISHED' && now >= Date.parse(i.opensAt!) && now < Date.parse(i.closesAt!)
}

function invalid(body: ApplicationInput): string[] {
  const fields: string[] = []
  if (!body.stayStart) fields.push('stayStart')
  if (!body.stayEnd || body.stayStart > body.stayEnd) fields.push('stayEnd')
  if ((body.preferences ?? '').length > 500) fields.push('preferences')
  return fields
}

const own = (id: unknown) => applicationData.applications.find((x) => x.id === id && x.studentAccountId === me()!.accountId)

// Edit and withdrawal: revision first, then the state (Application.java).
function changeRefusal(a: MockApplication, revision: number) {
  if (a.revision !== revision) return fail(409, 'APPLICATION_REVISION_CHANGED')
  if (a.allocated) return fail(409, 'APPLICATION_ALLOCATED')
  return active(a) ? null : fail(409, 'APPLICATION_STATE_CONFLICT')
}

function outside(intakeId: string, body: ApplicationInput): boolean {
  const i = applicationData.intakes.find((x) => x.id === intakeId)!
  return body.stayStart < i.stayStart! || body.stayEnd > i.stayEnd!
}

export const applicationHandlers: HttpHandler[] = [
  http.get('/api/me/intakes', ({ request }) => {
    const no = denied(request, isStudent)
    if (no) return no
    const list = applicationData.intakes
      .filter((i) => i.status === 'PUBLISHED')
      .sort((a, b) => b.opensAt!.localeCompare(a.opensAt!))
      .map((i) => ({
        id: i.id,
        name: i.name,
        opensAt: i.opensAt,
        closesAt: i.closesAt,
        stayStart: i.stayStart,
        stayEnd: i.stayEnd,
        reviewDeadline: i.reviewDeadline,
        allocationClosesAt: i.allocationClosesAt,
        eligibilityText: i.eligibilityText,
        documentRules: i.documentRules,
        rankingPolicy: i.rankingPolicy,
      }))
    return ok(page(list, new URL(request.url)))
  }),

  http.get('/api/me/applications', ({ request }) => {
    const no = denied(request, isStudent)
    if (no) return no
    const mine = applicationData.applications.filter((a) => a.studentAccountId === me()!.accountId).sort(newestFirst)
    return ok(page(mine.map(toOwn), new URL(request.url)))
  }),

  http.get('/api/me/applications/:id', ({ request, params }) => {
    const no = denied(request, isStudent)
    if (no) return no
    const a = own(params.id)
    return a ? ok(toOwn(a)) : fail(404, 'NOT_FOUND')
  }),

  http.post('/api/me/applications', async ({ request }) => {
    const no = denied(request, isStudent)
    if (no) return no
    const caller = me()!
    const body = (await request.json()) as ApplicationInput & { intakeId: string; declarationAccepted: boolean }
    const fields = invalid(body)
    if (body.declarationAccepted !== true) fields.push('declarationAccepted')
    if (fields.length) return fail(400, 'VALIDATION_FAILED', fields)
    const intake = applicationData.intakes.find((i) => i.id === body.intakeId && i.status === 'PUBLISHED')
    if (!intake) return fail(404, 'NOT_FOUND')
    if (!isOpen(intake.id)) return fail(409, 'INTAKE_NOT_OPEN')
    if (outside(intake.id, body)) return fail(409, 'STAY_OUTSIDE_INTAKE')
    if (applicationData.applications.some((a) => a.intakeId === intake.id && a.studentAccountId === caller.accountId && active(a))) {
      return fail(409, 'APPLICATION_ACTIVE_EXISTS')
    }
    const now = new Date().toISOString()
    const input: ApplicationInput = {
      stayStart: body.stayStart,
      stayEnd: body.stayEnd,
      preferences: body.preferences,
      claimsDisability: body.claimsDisability,
      claimsHardship: body.claimsHardship,
    }
    const created: MockApplication = {
      ...input,
      id: crypto.randomUUID(),
      reference: `APP-2026-${String(applicationData.nextReference++).padStart(6, '0')}`,
      intakeId: intake.id,
      intakeName: intake.name,
      studentAccountId: caller.accountId,
      studentId: currentAccount()?.home?.profile.studentId ?? '',
      studentName: caller.fullName ?? '',
      status: 'SUBMITTED',
      allocated: false,
      submittedAt: now,
      applicationTime: now,
      revision: 1,
      withdrawnAt: null,
      withdrawalReason: null,
      revisions: [{ ...input, revision: 1, changedAt: now }],
      reviews: [],
      queuePosition: null,
    }
    applicationData.applications.push(created)
    return ok(toOwn(created), 201)
  }),

  http.patch('/api/me/applications/:id', async ({ request, params }) => {
    const no = denied(request, isStudent)
    if (no) return no
    const a = own(params.id)
    if (!a) return fail(404, 'NOT_FOUND')
    const body = (await request.json()) as ApplicationInput & { revision: number }
    const fields = invalid(body)
    if (fields.length) return fail(400, 'VALIDATION_FAILED', fields)
    const refused = changeRefusal(a, body.revision)
    if (refused) return refused
    if (!isOpen(a.intakeId)) return fail(409, 'INTAKE_NOT_OPEN')
    if (outside(a.intakeId, body)) return fail(409, 'STAY_OUTSIDE_INTAKE')
    const { stayStart, stayEnd, preferences, claimsDisability, claimsHardship } = body
    const input = { stayStart, stayEnd, preferences, claimsDisability, claimsHardship }
    Object.assign(a, input, {
      status: a.status === 'APPROVED' ? 'UNDER_REVIEW' : a.status,
      applicationTime: at(0),
      revision: a.revision + 1,
      queuePosition: null,
    })
    a.revisions.push({ ...input, revision: a.revision, changedAt: a.applicationTime })
    return ok(toOwn(a))
  }),

  http.post('/api/me/applications/:id/withdraw', async ({ request, params }) => {
    const no = denied(request, isStudent)
    if (no) return no
    const a = own(params.id)
    if (!a) return fail(404, 'NOT_FOUND')
    const body = (await request.json()) as { revision: number; reason?: string | null }
    if ((body.reason ?? '').length > 500) return fail(400, 'VALIDATION_FAILED', ['reason'])
    const refused = changeRefusal(a, body.revision)
    if (refused) return refused
    Object.assign(a, { status: 'WITHDRAWN', withdrawnAt: at(0), withdrawalReason: body.reason?.trim() || null, revision: a.revision + 1, queuePosition: null })
    return ok(toOwn(a))
  }),

  http.post('/api/me/applications/:id/appeals', async ({ request, params }) => {
    const no = denied(request, isStudent)
    if (no) return no
    const a = own(params.id)
    if (!a) return fail(404, 'NOT_FOUND')
    const reason = ((await request.json()) as { reason: string }).reason?.trim() ?? ''
    if (!reason || reason.length > 2000) return fail(400, 'VALIDATION_FAILED', ['reason'])
    const rejection = a.reviews[a.reviews.length - 1]
    if (a.status !== 'REJECTED') return fail(409, 'APPLICATION_STATE_CONFLICT')
    if (latestAppeal(a.id)?.rejectionReviewId === rejection.id) return fail(409, 'APPEAL_EXISTS')
    if (Date.now() >= Date.parse(rejection.appealOpenUntil!)) return fail(409, 'APPEAL_WINDOW_CLOSED')
    applicationData.appeals.push({
      id: crypto.randomUUID(),
      applicationId: a.id,
      reference: a.reference,
      studentName: a.studentName,
      rejectionReviewId: rejection.id,
      reason,
      filedAt: at(0),
      status: 'PENDING',
      decisionNote: null,
      decidedBy: null,
      decidedAt: null,
    })
    return ok(toOwn(a), 201)
  }),
]
