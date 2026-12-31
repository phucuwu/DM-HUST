import { http, HttpResponse, type HttpHandler } from 'msw'
import type { BillingBatch, ImportRow } from '../api/types'
import { financeData, mockInvoice, mockLines, mockNow, type MockImport } from './finance'
import { currentAccount, mockState } from './state'

// Follows the controllers of modules/finance (statuses, closed bodies, replay, revisions). Mock only.
const CSRF = 'mock-csrf-token'
export const UUID = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i

export const ok = <T,>(data: T, status = 200) => HttpResponse.json({ success: true, data, message: null }, { status })
export const fail = (status: number, code: string, field?: string) =>
  HttpResponse.json({ success: false, data: null, error: { code, message: code, details: field ? [{ field, code: 'INVALID', message: code }] : [] } }, { status })

export class Refusal extends Error {
  readonly status: number
  readonly code: string
  readonly field?: string
  constructor(status: number, code: string, field?: string) {
    super(code)
    this.status = status
    this.code = code
    this.field = field
  }
}

export const invalid = (field: string): never => {
  throw new Refusal(400, 'VALIDATION_FAILED', field)
}
export const conflict = (code: string): never => {
  throw new Refusal(409, code)
}
export const missing = (): never => {
  throw new Refusal(404, 'NOT_FOUND')
}

export function denied(request: Request) {
  if (request.method !== 'GET' && request.headers.get('X-XSRF-TOKEN') !== CSRF) return fail(403, 'CSRF_INVALID')
  const caller = mockState.session && mockState.accessValid ? currentAccount()?.me : null
  if (!caller) return fail(401, 'AUTH_REQUIRED')
  return caller.roles.includes('FINANCE_STAFF') ? null : fail(403, 'FORBIDDEN')
}

export function paged<T>(items: T[], request: Request) {
  const query = new URL(request.url).searchParams
  const page = Number(query.get('page') ?? 0)
  const size = Number(query.get('size') ?? 20)
  if (size < 1 || size > 100) invalid('size')
  return { items: items.slice(page * size, page * size + size), page, size, totalElements: items.length, totalPages: Math.ceil(items.length / size) }
}

type Params = Record<string, string>

function answer(run: () => Response) {
  try {
    return run()
  } catch (cause) {
    if (cause instanceof Refusal) return fail(cause.status, cause.code, cause.field)
    throw cause
  }
}

export const read = (path: string, run: (params: Params, request: Request) => unknown) =>
  http.get(`/api/finance${path}`, ({ request, params }) => denied(request) ?? answer(() => ok(run(params as Params, request))))

// A command: a closed JSON body with a requestId, replayed by that id.
export const command = <B extends object = Record<string, string>>(path: string, status: number, required: string[], run: (body: B, params: Params) => unknown, optional: string[] = []) =>
  http.post(`/api/finance${path}`, async ({ request, params }) => {
    const no = denied(request)
    if (no) return no
    const body = (await request.json().catch(() => null)) as Record<string, unknown> | null
    return answer(() => {
      if (!body || required.some((k) => !(k in body)) || Object.keys(body).some((k) => !required.includes(k) && !optional.includes(k))) invalid('body')
      if (!UUID.test(String(body!.requestId))) invalid('requestId')
      const key = `${new URL(request.url).pathname}:${String(body!.requestId)}`
      const text = JSON.stringify(body)
      const seen = financeData.replays.get(key)
      if (seen) return seen.body === text ? ok(seen.data, status) : conflict('IDEMPOTENCY_CONFLICT')
      const data = run(body as B, params as Params)
      financeData.replays.set(key, { body: text, data })
      return ok(data, status)
    })
  })

const latest = (tariffId: string) => financeData.tariffs.filter((x) => x.id === tariffId).slice(-1)[0]
const currentTariffs = () => [...new Set(financeData.tariffs.map((x) => x.id))].map((x) => latest(x)!)
const meterOf = (meterId: string) => financeData.meters.find((m) => m.id === meterId) ?? missing()
const PRICE = /^(?:0|[1-9]\d{0,11})(?:\.\d{1,6})?$/

const uploadEvidence = http.post('/api/finance/evidence', async ({ request }) => {
  const no = denied(request)
  if (no) return no
  const query = new URL(request.url).searchParams
  const kind = query.get('kind') ?? ''
  const requestId = query.get('requestId') ?? ''
  const mediaType = (request.headers.get('Content-Type') ?? '').split(';')[0]
  const content = await request.text()
  return answer(() => {
    if (!['READING_SOURCE', 'REPLACEMENT', 'ROLLOVER', 'CORRECTION'].includes(kind)) invalid('kind')
    if (!UUID.test(requestId)) invalid('requestId')
    if (!['text/csv', 'text/plain', 'application/json'].includes(mediaType) || content.length === 0) invalid('evidence')
    const key = `evidence:${requestId}`
    const text = `${kind}:${mediaType}:${content}`
    const seen = financeData.replays.get(key)
    if (seen) return seen.body === text ? ok(seen.data, 201) : conflict('IDEMPOTENCY_CONFLICT')
    const row = { id: crypto.randomUUID(), kind, mediaType, content, createdAt: mockNow().toISOString() }
    financeData.evidence.push(row)
    const data = { id: row.id, kind, sha256: '0'.repeat(64), sizeBytes: content.length, mediaType, createdAt: row.createdAt, actorId: currentAccount()!.me.accountId, retentionHeld: false }
    financeData.replays.set(key, { body: text, data })
    return ok(data, 201)
  })
})

export const evidenceOf = (evidenceId: string, kind: string, field: string) => {
  const row = financeData.evidence.find((e) => e.id === evidenceId) ?? missing()
  return row.kind === kind ? row : invalid(field)
}

type SourceRow = { meterId: string; observedAt: string; registerValue: string; unit: string; evidenceReference: string }
const ROW_FIELDS = ['meterId', 'observedAt', 'registerValue', 'unit', 'evidenceReference']

function rowReason(r: SourceRow): string | null {
  const meter = financeData.meters.find((m) => m.id === r.meterId)
  if (!meter) return 'METER_UNKNOWN'
  if (!PRICE.test(r.registerValue)) return 'DECIMAL_INVALID'
  if (Number.isNaN(Date.parse(r.observedAt))) return 'TIMESTAMP_INVALID'
  if (r.unit !== meter.unit) return 'METER_UNIT_MISMATCH'
  return financeData.evidence.some((e) => e.id === r.evidenceReference && e.kind === 'READING_SOURCE') ? null : 'EVIDENCE_UNVERIFIED'
}

const summaryOf = (i: MockImport) => ({
  id: i.id,
  revision: String(i.revision),
  accepted: i.accepted,
  rowResults: i.rows.slice(0, 100),
  totalRows: i.rows.length,
  validRows: i.rows.filter((r) => r.status === 'VALID').length,
  duplicateRows: i.rows.filter((r) => r.status === 'DUPLICATE').length,
  exceptionRows: i.rows.filter((r) => r.status === 'EXCEPTION').length,
})

const importOf = (importId: string) => financeData.imports.find((i) => i.id === importId) ?? missing()

// The CSV of a file, or the rows typed by hand, which must match their retained JSON source.
function stage(body: { sourceReference: string; rows?: SourceRow[] }) {
  const source = evidenceOf(body.sourceReference, 'READING_SOURCE', 'sourceReference')
  let values: SourceRow[]
  if (body.rows) {
    if (body.rows.length === 0 || body.rows.length > 500) invalid('rows')
    if (body.rows.some((r) => Object.keys(r).join() !== ROW_FIELDS.join() || Object.values(r).some((v) => typeof v !== 'string'))) invalid('rows')
    if (source.mediaType !== 'application/json' || source.content !== JSON.stringify(body.rows)) invalid('rows')
    values = body.rows
  } else {
    const [header, ...lines] = source.content.trim().split(/\r?\n/)
    if (header !== ROW_FIELDS.join()) invalid('sourceReference')
    values = lines.map((line) => Object.fromEntries(line.split(',').map((v, i) => [ROW_FIELDS[i], v])) as SourceRow)
  }
  const rows = values.map((r, i): ImportRow => {
    const reason = rowReason(r)
    if (reason) return { row: i, status: 'EXCEPTION', reason }
    const known = financeData.readings.some((x) => x.meterId === r.meterId && x.observedAt === r.observedAt)
    return { row: i, status: known ? 'DUPLICATE' : 'VALID', reason: null }
  })
  const staged = { id: crypto.randomUUID(), revision: 1, accepted: false, rows, values }
  financeData.imports.push(staged)
  return summaryOf(staged)
}

const today = () => new Date(mockNow().getTime() + 7 * 3_600_000).toISOString().slice(0, 10)
const batchOf = (batchId: string) => financeData.batches.find((b) => b.id === batchId) ?? missing()

function prepare(body: { billingMonth: string; studentAccountIds: string[] }) {
  const ids = body.studentAccountIds
  if (!Array.isArray(ids) || ids.length === 0 || ids.length > 250 || new Set(ids).size !== ids.length) invalid('studentAccountIds')
  if (!/^\d{4}-\d{2}-01$/.test(body.billingMonth) || body.billingMonth.slice(0, 7) >= today().slice(0, 7)) invalid('billingMonth')
  const batch: BillingBatch = {
    id: crypto.randomUUID(),
    billingMonth: body.billingMonth,
    revision: crypto.randomUUID(),
    preparedAt: mockNow().toISOString(),
    stale: false,
    ready: ids.every((id) => !financeData.incomplete.includes(id)),
    cases: ids.map((studentAccountId) => {
      const complete = !financeData.incomplete.includes(studentAccountId)
      const free = financeData.noCharge.includes(studentAccountId)
      return {
        studentAccountId,
        state: 'PREVIEW',
        complete,
        lines: complete && !free ? mockLines(body.billingMonth) : [],
        totalVnd: !complete ? null : free ? '0' : '438700',
        reasons: complete ? [] : ['MISSING'],
      }
    }),
  }
  financeData.batches.push(batch)
  return batch
}

function issue(body: { expectedRevision: string; dueDate: string }, { batchId }: Record<string, string>) {
  const batch = batchOf(batchId)
  if (batch.stale || body.expectedRevision !== batch.revision) conflict('REVISION_CONFLICT')
  if (!batch.ready) conflict('BILLING_BATCH_NOT_READY')
  if (body.dueDate < today()) invalid('dueDate')
  const invoiceIds: string[] = []
  const noChargeResultIds: string[] = []
  for (const c of batch.cases) {
    if (c.state !== 'PREVIEW') conflict('REVISION_CONFLICT')
    if (c.totalVnd === '0') {
      c.state = 'NO_CHARGE'
      const resultId = crypto.randomUUID()
      noChargeResultIds.push(resultId)
      financeData.results.push({ id: crypto.randomUUID(), resultId, revision: '1', state: 'NO_CHARGE', sourceCorrectionId: null, recordedAt: mockNow().toISOString(), studentAccountId: c.studentAccountId, billingMonth: batch.billingMonth, invoiceId: null })
      continue
    }
    c.state = 'ISSUED'
    const id = crypto.randomUUID()
    invoiceIds.push(id)
    financeData.invoices.push(mockInvoice(c.studentAccountId, batch.billingMonth, { id, dueDate: body.dueDate, originalTotalVnd: c.totalVnd!, outstandingVnd: c.totalVnd, lines: c.lines, knownAmounts: { netAdjustmentsVnd: '0', netReceiptsVnd: '0', outstandingVnd: c.totalVnd, creditVnd: '0' } }))
  }
  batch.revision = crypto.randomUUID()
  return { batchId, revision: batch.revision, invoiceIds, noChargeResultIds }
}

// The figures of now, unless a retained reference is asked for.
function referenceOf(request: Request) {
  const query = new URL(request.url).searchParams
  const id = query.get('referenceId')
  if (!id) {
    const current = { referenceId: crypto.randomUUID(), asOf: mockNow().toISOString(), ledgerRevision: '1' }
    financeData.references.push(current)
    return current
  }
  return financeData.references.find((r) => r.referenceId === id) ?? missing()
}

const resultsOf = (resultId: string) => {
  const all = financeData.results.filter((r) => r.resultId === resultId)
  return all.length ? all : missing()
}

function reasoned(body: { reason: string; sourceCorrectionReference: string }) {
  if (!UUID.test(body.sourceCorrectionReference)) invalid('sourceCorrectionReference')
  if (!body.reason.trim() || [...body.reason].length > 1000) invalid('reason')
}

const historyOf = (readingId: string) => {
  const all = financeData.readings.filter((r) => r.readingId === readingId)
  return all.length ? all : missing()
}
const currentReadings = () => [...new Set(financeData.readings.map((r) => r.readingId))].map((x) => historyOf(x).slice(-1)[0])

export const financeHandlers: HttpHandler[] = [
  command<{ assignmentId: string; expectedRevision: string; newMeterId: string; boundary: string; evidenceReference: string; reason: string }>(
    '/meter-replacements',
    201,
    ['requestId', 'assignmentId', 'expectedRevision', 'newMeterId', 'boundary', 'evidenceReference', 'reason'],
    (body) => {
      const old = financeData.assignments.find((a) => a.id === body.assignmentId) ?? missing()
      const next = meterOf(body.newMeterId)
      if (old.effectiveTo !== null || old.revision !== body.expectedRevision) conflict('METER_ASSIGNMENT_CONFLICT')
      const proof = JSON.parse(evidenceOf(body.evidenceReference, 'REPLACEMENT', 'evidenceReference').content) as { oldMeterId: string; newMeterId: string; effectiveBoundary: string }
      if (proof.oldMeterId !== old.meterId || proof.newMeterId !== next.id || proof.effectiveBoundary !== body.boundary || next.utility !== meterOf(old.meterId).utility) conflict('METER_SOURCE_CONFLICT')
      old.effectiveTo = body.boundary
      old.revision = crypto.randomUUID()
      const opened = { id: crypto.randomUUID(), meterId: next.id, roomId: old.roomId, effectiveFrom: body.boundary, effectiveTo: null, revision: crypto.randomUUID() }
      financeData.assignments.push(opened)
      for (const m of [meterOf(old.meterId), next]) m.revision = String(Number(m.revision) + 1)
      return { closedAssignmentId: old.id, openedAssignmentId: opened.id, roomId: old.roomId, oldMeterId: old.meterId, newMeterId: next.id, boundary: body.boundary, oldFinalReadingId: crypto.randomUUID(), newOpeningReadingId: crypto.randomUUID(), evidenceReference: body.evidenceReference }
    },
  ),
  read('/utility-tariffs/:tariffId/history', ({ tariffId }, request) => {
    const all = financeData.tariffs.filter((x) => x.id === tariffId)
    return paged(all.length ? all : missing(), request)
  }),
  command<{ expectedRevision: string; sourceCorrectionId: string; action: string; unitPrice: string | null; reason: string; evidenceReference: string }>(
    '/utility-tariffs/:tariffId/amendments',
    201,
    ['requestId', 'expectedRevision', 'sourceCorrectionId', 'action', 'unitPrice', 'reason', 'evidenceReference'],
    (body, { tariffId }) => {
      const current = latest(tariffId) ?? missing()
      if (body.action === 'CORRECT_EFFECTIVE') conflict('TARIFF_CONFLICT')
      if (!['SUPERSEDE_FUTURE', 'CANCEL_FUTURE'].includes(body.action)) invalid('action')
      const cancel = body.action === 'CANCEL_FUTURE'
      if (cancel !== (body.unitPrice === null) || (body.unitPrice !== null && !PRICE.test(body.unitPrice))) invalid('unitPrice')
      if (!body.reason.trim() || body.reason.length > 1000) invalid('reason')
      evidenceOf(body.evidenceReference, 'CORRECTION', 'evidenceReference')
      if (body.expectedRevision !== current.revision) conflict('REVISION_CONFLICT')
      if (current.cancelled || current.effectiveMonth <= `${mockNow().toISOString().slice(0, 7)}-01`) conflict('TARIFF_CONFLICT')
      const next = { ...current, unitPrice: body.unitPrice, cancelled: cancel, revision: String(Number(current.revision) + 1) }
      financeData.tariffs.push(next)
      return next
    },
  ),
  command<{ asOf: string }>('/balance-references', 201, ['requestId', 'asOf'], (body) => {
    if (Number.isNaN(Date.parse(body.asOf)) || Date.parse(body.asOf) > mockNow().getTime()) invalid('asOf')
    const reference = { referenceId: crypto.randomUUID(), asOf: body.asOf, ledgerRevision: '1' }
    financeData.references.push(reference)
    return reference
  }),
  read('/readings', (_, request) => {
    const query = new URL(request.url).searchParams
    const [meterId, from, to] = ['meterId', 'from', 'to'].map((k) => query.get(k))
    const items = currentReadings()
      .filter((r) => (!meterId || r.meterId === meterId) && (!from || Date.parse(r.observedAt) >= Date.parse(from)) && (!to || Date.parse(r.observedAt) <= Date.parse(to)))
      .sort((a, b) => Date.parse(b.observedAt) - Date.parse(a.observedAt))
    return paged(items, request)
  }),
  read('/readings/:readingId/history', ({ readingId }, request) => paged(historyOf(readingId), request)),
  command<{ sourceCorrectionId: string; expectedRevision: string; registerValue: string; observedAt: string; unit: string; evidenceReference: string; reason: string; rolloverEvidenceReference?: string | null }>(
    '/readings/:readingId/corrections',
    201,
    ['requestId', 'sourceCorrectionId', 'expectedRevision', 'registerValue', 'observedAt', 'unit', 'evidenceReference', 'reason'],
    (body, { readingId }) => {
      const current = historyOf(readingId).slice(-1)[0]
      if (!PRICE.test(body.registerValue)) invalid('registerValue')
      if (!body.reason.trim() || body.reason.length > 1000) invalid('reason')
      evidenceOf(body.evidenceReference, 'CORRECTION', 'evidenceReference')
      if (body.rolloverEvidenceReference) evidenceOf(body.rolloverEvidenceReference, 'ROLLOVER', 'rolloverEvidenceReference')
      if (body.expectedRevision !== current.revision) conflict('REVISION_CONFLICT')
      const next = { ...current, id: crypto.randomUUID(), registerValue: body.registerValue, observedAt: body.observedAt, revision: String(Number(current.revision) + 1), recordedAt: mockNow().toISOString(), supersedesRevision: current.revision, sourceCorrectionId: body.sourceCorrectionId, reason: body.reason }
      financeData.readings.push(next)
      return next
    },
    ['rolloverEvidenceReference'],
  ),
  read('/invoices', (_, request) => {
    const query = new URL(request.url).searchParams
    const reference = referenceOf(request)
    const items = financeData.invoices
      .filter((i) => !query.get('billingMonth') || i.billingMonth === query.get('billingMonth'))
      .filter((i) => !query.get('studentAccountId') || i.studentAccountId === query.get('studentAccountId'))
      .sort((a, b) => a.issuedAt.localeCompare(b.issuedAt) * (query.get('sort') === 'issuedAt,asc' ? 1 : -1))
      .map((i) => ({ ...i, financialReference: reference }))
    return { ...paged(items, request), financialReference: reference }
  }),
  read('/invoices/:invoiceId', ({ invoiceId }, request) => ({ ...(financeData.invoices.find((i) => i.id === invoiceId) ?? missing()), financialReference: referenceOf(request) })),
  read('/invoices/:invoiceId/adjustments', ({ invoiceId }, request) => {
    const reference = referenceOf(request)
    return { ...paged(financeData.adjustments.filter((a) => a.invoiceId === invoiceId), request), financialReference: reference }
  }),
  command<{ expectedRevision: string; sourceCorrectionReference: string; serviceMonth: string; deltaVnd: string; reason: string }>(
    '/invoices/:invoiceId/adjustments',
    201,
    ['requestId', 'expectedRevision', 'sourceCorrectionReference', 'serviceMonth', 'deltaVnd', 'reason'],
    (body, { invoiceId }) => {
      const invoice = financeData.invoices.find((i) => i.id === invoiceId) ?? missing()
      reasoned(body)
      if (!/^-?[1-9]\d{0,27}$/.test(body.deltaVnd)) invalid('deltaVnd')
      if (body.serviceMonth !== invoice.billingMonth) invalid('serviceMonth')
      if (body.expectedRevision !== invoice.revision) conflict('REVISION_CONFLICT')
      if (financeData.deltas.get(body.sourceCorrectionReference) !== body.deltaVnd) conflict('CORRECTION_CONFLICT')
      invoice.revision = String(Number(invoice.revision) + 1)
      const row = { id: crypto.randomUUID(), invoiceId, postedAt: mockNow().toISOString(), deltaVnd: body.deltaVnd, reason: body.reason, revision: invoice.revision }
      financeData.adjustments.push(row)
      return row
    },
  ),
  read('/billing-results/:resultId', ({ resultId }) => {
    const all = resultsOf(resultId)
    const last = all[all.length - 1]
    return { id: resultId, studentAccountId: last.studentAccountId, billingMonth: last.billingMonth, revision: last.revision, state: last.state, invoiceId: last.invoiceId, complete: true, historyCount: all.length }
  }),
  read('/billing-results/:resultId/history', ({ resultId }, request) =>
    paged(
      resultsOf(resultId).map((r) => ({ id: r.id, resultId, revision: r.revision, state: r.state, sourceCorrectionId: r.sourceCorrectionId, recordedAt: r.recordedAt })),
      request,
    ),
  ),
  command<{ expectedRevision: string; sourceCorrectionReference: string; reason: string }>(
    '/billing-results/:resultId/reopen',
    200,
    ['requestId', 'expectedRevision', 'sourceCorrectionReference', 'reason'],
    (body, { resultId }) => {
      const last = resultsOf(resultId).slice(-1)[0]
      reasoned(body)
      if (body.expectedRevision !== last.revision) conflict('REVISION_CONFLICT')
      if (last.state === 'PREVIEW' || !financeData.deltas.has(body.sourceCorrectionReference)) conflict('CORRECTION_CONFLICT')
      const next = { ...last, id: crypto.randomUUID(), revision: String(Number(last.revision) + 1), state: 'PREVIEW' as const, sourceCorrectionId: body.sourceCorrectionReference, recordedAt: mockNow().toISOString() }
      financeData.results.push(next)
      return { id: crypto.randomUUID(), revision: '1', ready: true, cases: [{ studentAccountId: last.studentAccountId, complete: true, lines: [], totalVnd: '0', reasons: [] }] }
    },
  ),
  command<{ billingMonth: string; studentAccountIds: string[] }>('/billing-batches', 201, ['requestId', 'billingMonth', 'studentAccountIds'], prepare),
  read('/billing-batches/:batchId', ({ batchId }) => batchOf(batchId)),
  command<{ expectedRevision: string; dueDate: string }>('/billing-batches/:batchId/issue', 200, ['requestId', 'expectedRevision', 'dueDate'], issue),
  http.get('/api/finance/evidence/:evidenceId/content', ({ request, params }) => {
    const no = denied(request)
    if (no) return no
    const row = financeData.evidence.find((e) => e.id === params.evidenceId)
    return row ? new HttpResponse(row.content, { headers: { 'Content-Type': 'application/octet-stream' } }) : fail(404, 'NOT_FOUND')
  }),
  command<{ sourceReference: string; rows?: SourceRow[] }>('/meter-imports', 201, ['requestId', 'sourceReference'], stage, ['rows', 'parentImportId']),
  command<{ sourceReference: string }>(
    '/meter-imports/:importId/resubmissions',
    201,
    ['requestId', 'sourceReference'],
    (body, { importId }) => {
      importOf(importId)
      return stage(body)
    },
    ['rows', 'parentImportId'],
  ),
  read('/meter-imports/:importId', ({ importId }) => summaryOf(importOf(importId))),
  read('/meter-imports/:importId/rows', ({ importId }, request) => paged(importOf(importId).rows, request)),
  command<{ expectedRevision: string }>('/meter-imports/:importId/accept', 200, ['requestId', 'expectedRevision'], (body, { importId }) => {
    const found = importOf(importId)
    if (found.accepted || body.expectedRevision !== String(found.revision) || found.rows.some((r) => r.status === 'EXCEPTION')) conflict('REVISION_CONFLICT')
    found.accepted = true
    found.revision += 1
    found.values.forEach((v, i) => {
      if (found.rows[i].status !== 'VALID') return
      const readingId = crypto.randomUUID()
      financeData.readings.push({ id: crypto.randomUUID(), readingId, meterId: v.meterId, observedAt: v.observedAt, registerValue: v.registerValue, unit: v.unit, revision: '1', recordedAt: mockNow().toISOString(), supersedesRevision: null, sourceCorrectionId: null, reason: null })
    })
    return summaryOf(found)
  }),
  uploadEvidence,
  read('/meters', (_, request) => {
    const utility = new URL(request.url).searchParams.get('utility')
    return paged(financeData.meters.filter((m) => !utility || m.utility === utility), request)
  }),
  read('/meters/:meterId', ({ meterId }) => meterOf(meterId)),
  command<{ utility: string; unit: string; identifier: string; registerLimit?: string | null }>(
    '/meters',
    201,
    ['requestId', 'utility', 'unit', 'identifier'],
    (body) => {
      if (!['ELECTRICITY', 'WATER'].includes(body.utility)) invalid('utility')
      if (body.unit !== (body.utility === 'WATER' ? 'm3' : 'kWh')) invalid('unit')
      if (!body.identifier.trim()) invalid('identifier')
      if (body.registerLimit != null && !PRICE.test(body.registerLimit)) invalid('registerLimit')
      if (financeData.meters.some((m) => m.identifier === body.identifier)) conflict('METER_IDENTITY_CONFLICT')
      const meter = { id: crypto.randomUUID(), utility: body.utility as 'WATER', unit: body.unit, identifier: body.identifier, revision: '0', registerLimit: body.registerLimit ?? null }
      financeData.meters.push(meter)
      return meter
    },
    ['registerLimit'],
  ),
  read('/meters/:meterId/assignments', ({ meterId }, request) => paged(financeData.assignments.filter((a) => a.meterId === meterOf(meterId).id), request)),
  command<{ roomId: string; effectiveFrom: string; effectiveTo: string | null; evidenceReference: string; expectedRevision: string }>(
    '/meters/:meterId/assignments',
    200,
    ['requestId', 'roomId', 'effectiveFrom', 'effectiveTo', 'evidenceReference', 'expectedRevision'],
    (body, { meterId }) => {
      const meter = meterOf(meterId)
      evidenceOf(body.evidenceReference, 'REPLACEMENT', 'assignment')
      if (body.effectiveTo !== null && body.effectiveTo <= body.effectiveFrom) invalid('effectiveTo')
      const until = (end: string | null) => end ?? '9999'
      const overlaps = financeData.assignments.some(
        (a) =>
          (a.meterId === meter.id || (a.roomId === body.roomId && meterOf(a.meterId).utility === meter.utility)) &&
          a.effectiveFrom < until(body.effectiveTo) &&
          body.effectiveFrom < until(a.effectiveTo),
      )
      if (body.expectedRevision !== meter.revision || overlaps) conflict('METER_ASSIGNMENT_CONFLICT')
      const assignment = { id: crypto.randomUUID(), meterId, roomId: body.roomId, effectiveFrom: body.effectiveFrom, effectiveTo: body.effectiveTo, revision: crypto.randomUUID() }
      financeData.assignments.push(assignment)
      meter.revision = String(Number(meter.revision) + 1)
      return assignment
    },
  ),
  read('/utility-tariffs', (_, request) => {
    const assignment = new URL(request.url).searchParams.get('meterAssignmentId')
    const items = currentTariffs().filter((x) => !assignment || x.meterAssignmentId === assignment)
    return paged(items.sort((a, b) => b.effectiveMonth.localeCompare(a.effectiveMonth)), request)
  }),
  command<{ meterAssignmentId: string; expectedRevision: string; utility: 'WATER'; effectiveMonth: string; unitPrice: string }>(
    '/utility-tariffs',
    201,
    ['requestId', 'meterAssignmentId', 'expectedRevision', 'utility', 'effectiveMonth', 'unitPrice'],
    (body) => {
      if (!/^\d{4}-\d{2}-01$/.test(body.effectiveMonth)) invalid('effectiveMonth')
      if (!PRICE.test(body.unitPrice)) invalid('unitPrice')
      const assignment = financeData.assignments.find((a) => a.id === body.meterAssignmentId) ?? missing()
      if (assignment.revision !== body.expectedRevision || meterOf(assignment.meterId).utility !== body.utility) conflict('REVISION_CONFLICT')
      const past = body.effectiveMonth < `${mockNow().toISOString().slice(0, 7)}-01`
      if (past || currentTariffs().some((x) => x.meterAssignmentId === assignment.id && x.effectiveMonth === body.effectiveMonth)) conflict('TARIFF_CONFLICT')
      const tariff = { id: crypto.randomUUID(), utility: body.utility, meterAssignmentId: assignment.id, effectiveMonth: body.effectiveMonth, unitPrice: body.unitPrice, revision: '1', cancelled: false }
      financeData.tariffs.push(tariff)
      return tariff
    },
  ),
]
