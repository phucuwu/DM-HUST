import { http, HttpResponse, type HttpHandler } from 'msw'
import type { ApplicationInput, ApplicationSummary, EvidenceFile, EvidenceRef, Intake, IntakeDraft, Me, StaffApplication } from '../api/types'
import { applicationData, at, evidence, latestAppeal, review, toOwn, type MockApplication } from './applications'
import { currentAccount, mockState } from './state'

// Routes of specs/013-s2-applications/contracts/http-api.md. Mock only.
const CSRF = 'mock-csrf-token'
const FILE_TYPES = ['application/pdf', 'image/jpeg', 'image/png']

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

const isStaff = (m: Me) => m.roles.includes('ACCOMMODATION_STAFF')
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

const DRAFT_FIELDS = ['name', 'opensAt', 'closesAt', 'stayStart', 'stayEnd', 'reviewDeadline', 'allocationClosesAt', 'eligibilityText', 'documentRules'] as const

// IntakeDraft.requireConsistent
function draftErrors(d: IntakeDraft): string[] {
  const before = (a: string | null, b: string | null) => !a || !b || Date.parse(a) < Date.parse(b)
  const fields: string[] = []
  if (!d.name?.trim() || d.name.length > 200) fields.push('name')
  if (!before(d.opensAt, d.closesAt)) fields.push('closesAt')
  if (d.stayStart && d.stayEnd && d.stayStart > d.stayEnd) fields.push('stayEnd')
  if (!before(d.closesAt, d.reviewDeadline)) fields.push('reviewDeadline')
  if (!before(d.reviewDeadline ?? d.closesAt, d.allocationClosesAt)) fields.push('allocationClosesAt')
  return fields
}

const pickDraft = (body: IntakeDraft) => Object.fromEntries(DRAFT_FIELDS.map((f) => [f, body[f] ?? null])) as unknown as IntakeDraft

function publishRefusal(i: Intake) {
  if (i.status !== 'DRAFT') return fail(409, 'INTAKE_PUBLISHED')
  const needed = [i.opensAt, i.closesAt, i.stayStart, i.stayEnd, i.allocationClosesAt, i.documentRules?.DISABILITY?.length, i.documentRules?.FINANCIAL_HARDSHIP?.length]
  if (needed.some((v) => !v)) return fail(409, 'INTAKE_INCOMPLETE')
  const overlaps = applicationData.intakes.some(
    (o) => o.status === 'PUBLISHED' && Date.parse(i.opensAt!) <= Date.parse(o.allocationClosesAt!) && Date.parse(o.opensAt!) <= Date.parse(i.allocationClosesAt!),
  )
  return overlaps ? fail(409, 'INTAKE_WINDOW_OVERLAP') : null
}

const toSummary = (a: MockApplication): ApplicationSummary => ({
  id: a.id,
  reference: a.reference,
  intakeId: a.intakeId,
  intakeName: a.intakeName,
  studentAccountId: a.studentAccountId,
  studentId: a.studentId,
  studentName: a.studentName,
  status: a.status,
  allocated: a.allocated,
  stayStart: a.stayStart,
  stayEnd: a.stayEnd,
  claimsDisability: a.claimsDisability,
  claimsHardship: a.claimsHardship,
  submittedAt: a.submittedAt,
  applicationTime: a.applicationTime,
  revision: a.revision,
})

const toStaff = (a: MockApplication): StaffApplication => ({
  ...toSummary(a),
  preferences: a.preferences,
  withdrawnAt: a.withdrawnAt,
  withdrawalReason: a.withdrawalReason,
  revisions: a.revisions,
  reviews: a.reviews,
  appeal: latestAppeal(a.id),
})

function reviewRefusal(a: MockApplication, revision: number) {
  if (a.revision !== revision) return fail(409, 'APPLICATION_REVISION_CHANGED')
  if (a.status !== 'SUBMITTED' && a.status !== 'UNDER_REVIEW') return fail(409, 'APPLICATION_STATE_CONFLICT')
  const intake = applicationData.intakes.find((i) => i.id === a.intakeId)!
  return Date.now() >= Date.parse(intake.reviewDeadline!) ? fail(409, 'REVIEW_CLOSED') : null
}

const currentFiles = (studentAccountId: string) => applicationData.files[studentAccountId] ?? []

// A changed file of a claimed category sends an approval of an open intake back to review (005-04).
function setFiles(slot: string, files: EvidenceFile[]) {
  const student = me()!.accountId
  applicationData.files[student] = files
  for (const a of applicationData.applications) {
    const claimed = (a.claimsDisability && slot.startsWith('disability')) || (a.claimsHardship && slot.startsWith('hardship'))
    if (a.studentAccountId !== student || a.status !== 'APPROVED' || a.allocated || !claimed || !isOpen(a.intakeId)) continue
    Object.assign(a, { status: 'UNDER_REVIEW', applicationTime: at(0), revision: a.revision + 1, queuePosition: null })
  }
}

function lacksFile(studentAccountId: string, body: ApplicationInput): boolean {
  const has = (slot: string) => currentFiles(studentAccountId).some((f) => f.slot.startsWith(slot))
  return (body.claimsDisability && !has('disability')) || (body.claimsHardship && !has('hardship'))
}

interface Decision {
  disabilityPoint: number
  hardshipPoint: number
  evidenceRefs?: EvidenceRef[]
}

// Every reference is a current file, and a point has a file of its category (S2-F13 S7).
function evidenceRefusal(a: MockApplication, d: Decision) {
  const used = (d.evidenceRefs ?? []).map((ref) => currentFiles(a.studentAccountId).find((f) => f.fileId === ref.fileId && f.version === ref.version))
  const invalidField = (field: string, code: string) =>
    HttpResponse.json({ success: false, data: null, error: { code: 'VALIDATION_FAILED', message: code, details: [{ field, code, message: code }] } }, { status: 400 })
  if (used.includes(undefined)) return invalidField('evidenceRefs', 'NOT_CURRENT')
  const unsupported = (point: number, slot: string) => point === 1 && !used.some((f) => f!.slot.startsWith(slot))
  if (unsupported(d.disabilityPoint, 'disability')) return invalidField('disabilityPoint', 'EVIDENCE_REQUIRED')
  return unsupported(d.hardshipPoint, 'hardship') ? invalidField('hardshipPoint', 'EVIDENCE_REQUIRED') : null
}

// 0 or 1, and 1 only for a claimed category.
function badPoints(a: MockApplication, p: { disabilityPoint: number; hardshipPoint: number }): string[] {
  const bad = (point: number, claimed: boolean) => (point !== 0 && point !== 1) || (point === 1 && !claimed)
  return [bad(p.disabilityPoint, a.claimsDisability) && 'disabilityPoint', bad(p.hardshipPoint, a.claimsHardship) && 'hardshipPoint'].filter((f) => f !== false)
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
    if (lacksFile(caller.accountId, body)) return fail(409, 'EVIDENCE_REQUIRED')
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
    if (lacksFile(a.studentAccountId, body)) return fail(409, 'EVIDENCE_REQUIRED')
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

  http.get('/api/me/profile/evidence-files', ({ request }) => {
    const no = denied(request, isStudent)
    return no ?? ok(currentFiles(me()!.accountId))
  }),

  http.post('/api/me/profile/evidence-files', async ({ request }) => {
    const no = denied(request, isStudent)
    if (no) return no
    const form = await request.formData()
    const slot = String(form.get('slot'))
    const file = form.get('file') as File
    if (!FILE_TYPES.includes(file.type)) return fail(400, 'VALIDATION_FAILED', ['file'])
    const files = currentFiles(me()!.accountId)
    const old = files.find((f) => f.slot === slot)
    const saved = { ...evidence(slot, (old?.version ?? 0) + 1, 0), contentType: file.type, sizeBytes: file.size }
    setFiles(slot, [...files.filter((f) => f !== old), saved])
    return ok(saved, 201)
  }),

  http.post('/api/me/profile/evidence-files/:slot/remove', ({ request, params }) => {
    const no = denied(request, isStudent)
    if (no) return no
    const files = currentFiles(me()!.accountId)
    if (!files.some((f) => f.slot === params.slot)) return fail(404, 'NOT_FOUND')
    setFiles(String(params.slot), files.filter((f) => f.slot !== params.slot))
    return new HttpResponse(null, { status: 204 })
  }),

  http.get('/api/me/profile/evidence-files/:fileId/content', ({ request, params }) => {
    const no = denied(request, isStudent)
    if (no) return no
    const file = currentFiles(me()!.accountId).find((f) => f.fileId === params.fileId)
    if (!file) return fail(404, 'NOT_FOUND')
    return new HttpResponse('mock file', { headers: { 'Content-Type': file.contentType, 'Content-Disposition': 'attachment' } })
  }),

  http.post('/api/me/applications/:id/appeals', async ({ request, params }) => {
    const no = denied(request, isStudent)
    if (no) return no
    const a = own(params.id)
    if (!a) return fail(404, 'NOT_FOUND')
    const form = request.headers.get('Content-Type')?.startsWith('multipart/') ? await request.formData() : null
    const reason = String(form ? form.get('reason') : ((await request.json()) as { reason: string }).reason).trim()
    const files = (form?.getAll('files') ?? []) as File[]
    if (files.length > 5) return fail(400, 'VALIDATION_FAILED', ['files'])
    if (!reason || reason.length > 2000) return fail(400, 'VALIDATION_FAILED', ['reason'])
    const rejection = a.reviews[a.reviews.length - 1]
    if (a.status !== 'REJECTED') return fail(409, 'APPLICATION_STATE_CONFLICT')
    if (latestAppeal(a.id)?.rejectionReviewId === rejection.id) return fail(409, 'APPEAL_EXISTS')
    if (Date.now() >= Date.parse(rejection.appealOpenUntil!)) return fail(409, 'APPEAL_WINDOW_CLOSED')
    const id = crypto.randomUUID()
    applicationData.appealFiles[id] = files.map((f) => ({ ...evidence('appeal', 1, 0), contentType: f.type, sizeBytes: f.size }))
    applicationData.appeals.push({
      id,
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

  http.get('/api/intakes', ({ request }) => {
    const no = denied(request, isStaff)
    if (no) return no
    return ok(page(applicationData.intakes, new URL(request.url)))
  }),

  http.get('/api/intakes/:id', ({ request, params }) => {
    const no = denied(request, isStaff)
    if (no) return no
    const i = applicationData.intakes.find((x) => x.id === params.id)
    return i ? ok(i) : fail(404, 'NOT_FOUND')
  }),

  http.post('/api/intakes', async ({ request }) => {
    const no = denied(request, isStaff)
    if (no) return no
    const draft = pickDraft((await request.json()) as IntakeDraft)
    const fields = draftErrors(draft)
    if (fields.length) return fail(400, 'VALIDATION_FAILED', fields)
    const created: Intake = {
      ...draft,
      id: crypto.randomUUID(),
      rankingPolicy: 'SCORE_THEN_TIME',
      status: 'DRAFT',
      publishedAt: null,
      cancelledAt: null,
      version: 1,
    }
    applicationData.intakes.push(created)
    return ok(created, 201)
  }),

  http.patch('/api/intakes/:id', async ({ request, params }) => {
    const no = denied(request, isStaff)
    if (no) return no
    const i = applicationData.intakes.find((x) => x.id === params.id)
    if (!i) return fail(404, 'NOT_FOUND')
    const body = (await request.json()) as IntakeDraft & { version: number }
    const draft = pickDraft(body)
    const fields = draftErrors(draft)
    if (fields.length) return fail(400, 'VALIDATION_FAILED', fields)
    if (body.version !== i.version) return fail(409, 'INTAKE_VERSION_CHANGED')
    if (i.status !== 'DRAFT') return fail(409, 'INTAKE_PUBLISHED')
    Object.assign(i, draft, { version: i.version + 1 })
    return ok(i)
  }),

  http.post('/api/intakes/:id/publish', async ({ request, params }) => {
    const no = denied(request, isStaff)
    if (no) return no
    const i = applicationData.intakes.find((x) => x.id === params.id)
    if (!i) return fail(404, 'NOT_FOUND')
    if (((await request.json()) as { version: number }).version !== i.version) return fail(409, 'INTAKE_VERSION_CHANGED')
    const refused = publishRefusal(i)
    if (refused) return refused
    // 00:00 Vietnam time of the eighth day after the closing date.
    const closing = new Date(Date.parse(i.closesAt!) + 7 * 3_600_000).toISOString().slice(0, 10)
    const deadline = new Date(Date.parse(`${closing}T00:00:00+07:00`) + 8 * 86_400_000).toISOString()
    Object.assign(i, { status: 'PUBLISHED', publishedAt: at(0), reviewDeadline: i.reviewDeadline ?? deadline, version: i.version + 1 })
    return ok(i)
  }),

  http.post('/api/intakes/:id/cancel', async ({ request, params }) => {
    const no = denied(request, isStaff)
    if (no) return no
    const i = applicationData.intakes.find((x) => x.id === params.id)
    if (!i) return fail(404, 'NOT_FOUND')
    if (((await request.json()) as { version: number }).version !== i.version) return fail(409, 'INTAKE_VERSION_CHANGED')
    if (i.status === 'DRAFT') return fail(409, 'INTAKE_NOT_PUBLISHED')
    if (i.status === 'CANCELLED') return ok(i)
    if (Date.now() >= Date.parse(i.opensAt!)) return fail(409, 'INTAKE_ALREADY_OPEN')
    Object.assign(i, { status: 'CANCELLED', cancelledAt: at(0), version: i.version + 1 })
    return ok(i)
  }),

  http.get('/api/applications', ({ request }) => {
    const no = denied(request, isStaff)
    if (no) return no
    const url = new URL(request.url)
    const status = url.searchParams.get('status')
    const intakeId = url.searchParams.get('intakeId')
    const list = applicationData.applications
      .filter((a) => (!status || a.status === status) && (!intakeId || a.intakeId === intakeId))
      .sort((a, b) => a.submittedAt.localeCompare(b.submittedAt) || a.reference.localeCompare(b.reference))
    return ok(page(list.map(toSummary), url))
  }),

  http.get('/api/applications/:id', ({ request, params }) => {
    const no = denied(request, isStaff)
    if (no) return no
    const a = applicationData.applications.find((x) => x.id === params.id)
    return a ? ok(toStaff(a)) : fail(404, 'NOT_FOUND')
  }),

  http.get('/api/applications/:id/evidence', ({ request, params }) => {
    const no = denied(request, isStaff)
    if (no) return no
    const a = applicationData.applications.find((x) => x.id === params.id)
    return a ? ok(currentFiles(a.studentAccountId)) : fail(404, 'NOT_FOUND')
  }),

  http.get('/api/applications/:id/evidence/:fileId', ({ request, params }) => {
    const no = denied(request, isStaff)
    if (no) return no
    const a = applicationData.applications.find((x) => x.id === params.id)
    const file = a && currentFiles(a.studentAccountId).find((f) => f.fileId === params.fileId)
    if (!file) return fail(404, 'NOT_FOUND')
    return new HttpResponse('mock file', { headers: { 'Content-Type': file.contentType, 'Content-Disposition': 'attachment' } })
  }),

  http.post('/api/applications/:id/approve', async ({ request, params }) => {
    const no = denied(request, isStaff)
    if (no) return no
    const a = applicationData.applications.find((x) => x.id === params.id)
    if (!a) return fail(404, 'NOT_FOUND')
    const body = (await request.json()) as Decision & { revision: number }
    const fields = badPoints(a, body)
    if (fields.length) return fail(400, 'VALIDATION_FAILED', fields)
    const refused = reviewRefusal(a, body.revision) ?? evidenceRefusal(a, body)
    if (refused) return refused
    const { disabilityPoint, hardshipPoint, evidenceRefs = [] } = body
    a.reviews.push(review('APPROVED', { revision: a.revision, disabilityPoint, hardshipPoint, evidenceRefs, score: disabilityPoint + hardshipPoint }))
    Object.assign(a, { status: 'APPROVED', revision: a.revision + 1 })
    return ok(toStaff(a))
  }),

  http.post('/api/applications/:id/reject', async ({ request, params }) => {
    const no = denied(request, isStaff)
    if (no) return no
    const a = applicationData.applications.find((x) => x.id === params.id)
    if (!a) return fail(404, 'NOT_FOUND')
    const body = (await request.json()) as { revision: number; reason: string }
    const reason = body.reason?.trim() ?? ''
    if (!reason || reason.length > 1000) return fail(400, 'VALIDATION_FAILED', ['reason'])
    const refused = reviewRefusal(a, body.revision)
    if (refused) return refused
    a.reviews.push(review('REJECTED', { revision: a.revision, reason }))
    Object.assign(a, { status: 'REJECTED', revision: a.revision + 1 })
    return ok(toStaff(a))
  }),

  http.get('/api/appeals', ({ request }) => {
    const no = denied(request, isStaff)
    if (no) return no
    const url = new URL(request.url)
    const status = url.searchParams.get('status')
    const list = applicationData.appeals
      .filter((a) => !status || a.status === status)
      .sort((a, b) => a.filedAt.localeCompare(b.filedAt) || a.id.localeCompare(b.id))
    return ok(page(list, url))
  }),

  http.get('/api/appeals/:id/files', ({ request, params }) => {
    const no = denied(request, isStaff)
    if (no) return no
    return applicationData.appeals.some((x) => x.id === params.id) ? ok(applicationData.appealFiles[String(params.id)] ?? []) : fail(404, 'NOT_FOUND')
  }),

  http.get('/api/appeals/:id/files/:fileId', ({ request, params }) => {
    const no = denied(request, isStaff)
    if (no) return no
    const file = applicationData.appealFiles[String(params.id)]?.find((f) => f.fileId === params.fileId)
    if (!file) return fail(404, 'NOT_FOUND')
    return new HttpResponse('mock file', { headers: { 'Content-Type': file.contentType, 'Content-Disposition': 'attachment' } })
  }),

  http.post('/api/appeals/:id/uphold', async ({ request, params }) => {
    const no = denied(request, isStaff)
    if (no) return no
    const appeal = applicationData.appeals.find((x) => x.id === params.id)
    if (!appeal) return fail(404, 'NOT_FOUND')
    const a = applicationData.applications.find((x) => x.id === appeal.applicationId)!
    const body = (await request.json()) as Decision & { decisionNote: string | null }
    const fields = badPoints(a, body)
    if ((body.decisionNote ?? '').length > 1000) fields.push('decisionNote')
    if (fields.length) return fail(400, 'VALIDATION_FAILED', fields)
    if (appeal.status !== 'PENDING') return fail(409, 'APPEAL_DECIDED')
    const refused = evidenceRefusal(a, body)
    if (refused) return refused
    const { disabilityPoint, hardshipPoint, evidenceRefs = [], decisionNote } = body
    const approval = review('APPROVED', { revision: a.revision, disabilityPoint, hardshipPoint, evidenceRefs, score: disabilityPoint + hardshipPoint, viaAppealId: appeal.id })
    a.reviews.push(approval)
    Object.assign(a, { status: 'APPROVED', revision: a.revision + 1 })
    Object.assign(appeal, { status: 'UPHELD', decisionNote, decidedBy: approval.decidedBy, decidedAt: approval.decidedAt })
    return ok(appeal)
  }),

  http.post('/api/appeals/:id/dismiss', async ({ request, params }) => {
    const no = denied(request, isStaff)
    if (no) return no
    const appeal = applicationData.appeals.find((x) => x.id === params.id)
    if (!appeal) return fail(404, 'NOT_FOUND')
    const decisionNote = ((await request.json()) as { decisionNote: string }).decisionNote?.trim() ?? ''
    if (!decisionNote || decisionNote.length > 1000) return fail(400, 'VALIDATION_FAILED', ['decisionNote'])
    if (appeal.status !== 'PENDING') return fail(409, 'APPEAL_DECIDED')
    Object.assign(appeal, { status: 'DISMISSED', decisionNote, decidedBy: me()!.accountId, decidedAt: at(0) })
    return ok(appeal)
  }),
]
