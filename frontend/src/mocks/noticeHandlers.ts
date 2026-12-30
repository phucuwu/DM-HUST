import { http, HttpResponse, type HttpHandler } from 'msw'
import { type DebtReportRow, type Me, type NoticeTeam, type Role } from '../api/types'
import { noticeData } from './notices'
import { currentAccount, mockState } from './state'

// The routes of modules/notification/api (S2-F26). Mock only.
const CSRF = 'mock-csrf-token'
const UUID = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i

const ok = <T,>(data: T) => HttpResponse.json({ success: true, data, message: null })
const noContent = () => new HttpResponse(null, { status: 204 })
const fail = (status: number, code: string, field?: string) =>
  HttpResponse.json({ success: false, data: null, error: { code, message: 'server text', details: field ? [{ field, code: 'INVALID', message: 'server text' }] : [] } }, { status })
const invalid = (field: string) => fail(400, 'VALIDATION_FAILED', field)

const me = (): Me | null => (mockState.session && mockState.accessValid ? (currentAccount()?.me ?? null) : null)
const has = (caller: Me, role: Role) => caller.roles.includes(role)

function denied(request: Request, allowed: (caller: Me) => boolean) {
  if (request.method !== 'GET' && request.headers.get('X-XSRF-TOKEN') !== CSRF) return fail(403, 'CSRF_INVALID')
  const caller = me()
  if (!caller) return fail(401, 'AUTH_REQUIRED')
  return allowed(caller) ? null : fail(403, 'FORBIDDEN')
}

const student = (request: Request) => denied(request, (c) => c.classification === 'STUDENT')
const finance = (request: Request) => denied(request, (c) => has(c, 'FINANCE_STAFF'))
const staff = (request: Request) => denied(request, (c) => has(c, 'FINANCE_STAFF') || has(c, 'ACCOMMODATION_STAFF'))
const teamRole: Record<NoticeTeam, Role> = { ACCOMMODATION: 'ACCOMMODATION_STAFF', FINANCE: 'FINANCE_STAFF' }
const isTeam = (value: string): value is NoticeTeam => value in teamRole

const params = (request: Request) => new URL(request.url).searchParams

function page<T>(items: T[], query: URLSearchParams) {
  const p = Number(query.get('page') ?? 0)
  const size = Number(query.get('size') ?? 20)
  return { items: items.slice(p * size, p * size + size), page: p, size, totalElements: items.length, totalPages: Math.ceil(items.length / size) }
}

const mine = () => noticeData.notices.filter((n) => n.owner === me()!.accountId)
const shown = ({ id, kind, recordType, recordRef, createdAt, read }: (typeof noticeData.notices)[number]) => ({ id, kind, recordType, recordRef, createdAt, read })

const STATUSES = ['OUTSTANDING', 'SETTLED', 'CREDIT', 'ALL']
const inStatus = (row: DebtReportRow, status: string) => {
  if (status === 'ALL') return true
  if (status === 'CREDIT') return (row.credit ?? 0) > 0
  if (status === 'SETTLED') return row.outstanding === 0 && row.credit === 0
  return (row.outstanding ?? 0) > 0
}

// The filtered report of a request, or the refusal of the backend.
function report(query: URLSearchParams) {
  const asked = query.get('reference')
  if (asked !== null && (Number.isNaN(Date.parse(asked)) || Date.parse(asked) > Date.now())) return invalid('reference')
  const studentId = query.get('studentId')
  if (studentId !== null && !UUID.test(studentId)) return invalid('studentId')
  const billingMonth = query.get('billingMonth')
  if (billingMonth !== null && !/^\d{4}-(0[1-9]|1[0-2])$/.test(billingMonth)) return invalid('billingMonth')
  const status = query.get('status') ?? 'OUTSTANDING'
  if (!STATUSES.includes(status)) return invalid('status')

  const rows = noticeData.rows.filter((r) => (!studentId || r.studentAccountId === studentId) && (!billingMonth || r.billingMonth === billingMonth) && inStatus(r, status))
  const reference = asked ?? new Date().toISOString()
  const flagged = noticeData.flags.length > 0
  const sum = (list: DebtReportRow[], of: (r: DebtReportRow) => number | null) => (flagged ? null : list.reduce((total, r) => total + (of(r) ?? 0), 0))
  return {
    reference,
    rows,
    studentId,
    billingMonth,
    status,
    sum,
    fingerprint: `fp-${noticeData.revision}-${[studentId, billingMonth, status].join('|')}`,
  }
}

const asBoolean = (value: unknown) => (typeof value === 'boolean' ? value : null)

export const noticeHandlers: HttpHandler[] = [
  http.get('/api/me/notices', ({ request }) => {
    const refusal = student(request)
    if (refusal) return refusal
    const list = [...mine()].sort((a, b) => b.createdAt.localeCompare(a.createdAt))
    return ok({ ...page(list.map(shown), params(request)), unreadCount: list.filter((n) => !n.read).length })
  }),

  http.post('/api/me/notices/:noticeId/read', ({ request, params: p }) => {
    const refusal = student(request)
    if (refusal) return refusal
    const found = mine().find((n) => n.id === p.noticeId)
    if (!found) return fail(404, 'NOT_FOUND')
    found.read = true
    return noContent()
  }),

  http.post('/api/me/notices/:noticeId/open', ({ request, params: p }) => {
    const refusal = student(request)
    if (refusal) return refusal
    const found = mine().find((n) => n.id === p.noticeId)
    if (!found) return fail(404, 'NOT_FOUND')
    found.read = true
    return ok({ recordType: found.recordType, recordRef: found.recordRef })
  }),

  http.get('/api/me/notification-preference', ({ request }) => student(request) ?? ok({ businessEmails: noticeData.businessEmails })),

  http.put('/api/me/notification-preference', async ({ request }) => {
    const refusal = student(request)
    if (refusal) return refusal
    const value = asBoolean(((await request.json()) as { businessEmails?: unknown }).businessEmails)
    if (value === null) return invalid('businessEmails')
    noticeData.businessEmails = value
    return ok({ businessEmails: value })
  }),

  http.get('/api/notice-failures', ({ request }) => {
    const refusal = staff(request)
    if (refusal) return refusal
    const team = params(request).get('team') ?? ''
    if (!isTeam(team)) return invalid('team')
    if (!has(me()!, teamRole[team])) return fail(403, 'FORBIDDEN')
    const list = noticeData.failures.filter((f) => f.team === team && f.status === 'FAILED')
    return ok(
      page(
        list.map(({ id, kind, recordType, recordRef, attempts, lastErrorClass, failedAt }) => ({ id, kind, recordType, recordRef, attempts, lastErrorClass, failedAt })),
        params(request),
      ),
    )
  }),

  http.post('/api/notice-failures/:deliveryId/retry', ({ request, params: p }) => {
    const refusal = staff(request)
    if (refusal) return refusal
    const found = noticeData.failures.find((f) => f.id === p.deliveryId)
    if (!found || !has(me()!, teamRole[found.team])) return fail(404, 'NOT_FOUND')
    if (found.status === 'FAILED') found.status = 'PENDING'
    return ok({ id: found.id, status: found.status })
  }),

  http.get('/api/finance/debt-report', ({ request }) => {
    const refusal = finance(request)
    if (refusal) return refusal
    const query = params(request)
    const result = report(query)
    if (result instanceof HttpResponse) return result
    const paged = page(result.rows, query)
    const students = [...new Set(paged.items.map((r) => r.studentAccountId))]
    return ok({
      reference: result.reference,
      coverage: { complete: noticeData.flags.length === 0, reasons: [], sourceRevision: noticeData.revision, invoiceCount: result.rows.length },
      filters: { studentId: result.studentId, billingMonth: result.billingMonth, status: [result.status] },
      rows: paged.items,
      page: paged.page,
      size: paged.size,
      totalElements: paged.totalElements,
      totalPages: paged.totalPages,
      studentTotals: students.map((account) => {
        const own = result.rows.filter((r) => r.studentAccountId === account)
        return { studentAccountId: account, outstanding: result.sum(own, (r) => r.outstanding), credit: result.sum(own, (r) => r.credit) }
      }),
      totals: {
        outstanding: result.sum(result.rows, (r) => r.outstanding),
        overdue: result.sum(result.rows.filter((r) => r.dueDate < result.reference.slice(0, 10)), (r) => r.outstanding),
        credit: result.sum(result.rows, (r) => r.credit),
      },
      flags: noticeData.flags,
      resultFingerprint: result.fingerprint,
    })
  }),

  http.get('/api/finance/debt-report.csv', ({ request }) => {
    const refusal = finance(request)
    if (refusal) return refusal
    const query = params(request)
    if (!query.get('reference')) return invalid('reference')
    const fingerprint = query.get('fingerprint')
    if (!fingerprint) return invalid('fingerprint')
    const result = report(query)
    if (result instanceof HttpResponse) return result
    if (result.fingerprint !== fingerprint) return fail(409, 'REPORT_CHANGED')
    if (noticeData.flags.length) return fail(409, 'REPORT_INCOMPLETE')
    return new HttpResponse(['invoiceRef', ...result.rows.map((r) => r.invoiceRef)].join('\n'), { headers: { 'Content-Type': 'text/csv;charset=UTF-8' } })
  }),

  http.get('/api/audit-history', ({ request }) => {
    const refusal = staff(request)
    if (refusal) return refusal
    const query = params(request)
    const domain = query.get('domain') ?? ''
    if (!isTeam(domain)) return invalid('domain')
    if (!has(me()!, teamRole[domain])) return fail(403, 'FORBIDDEN')
    const actorId = query.get('actorId')
    if (actorId !== null && !UUID.test(actorId)) return invalid('actorId')
    const [from, to] = [query.get('from'), query.get('to')]
    if ([from, to].some((v) => v !== null && Number.isNaN(Date.parse(v)))) return invalid('from')
    const size = Number(query.get('size') ?? noticeData.auditPageSize)
    if (!(size >= 1 && size <= 100)) return invalid('size')
    const [recordType, recordRef, eventType] = [query.get('recordType'), query.get('recordRef'), query.get('eventType')]
    const list = noticeData.audit
      .filter(
        (a) =>
          a.domain === domain &&
          (!recordType || a.recordType === recordType) &&
          (!recordRef || a.recordRef === recordRef) &&
          (!eventType || a.eventType === eventType) &&
          (!actorId || a.actorId === actorId) &&
          (!from || Date.parse(a.recordedAt) >= Date.parse(from)) &&
          (!to || Date.parse(a.recordedAt) <= Date.parse(to)),
      )
      .sort((a, b) => b.recordedAt.localeCompare(a.recordedAt))
    const start = Number(query.get('cursor') ?? 0)
    const next = start + size < list.length ? String(start + size) : null
    const gaps = recordType && recordRef ? noticeData.gaps.filter((g) => g.domain === domain && g.recordType === recordType && g.recordRef === recordRef) : []
    return ok({ items: list.slice(start, start + size), gaps, size, hasMore: next !== null, nextCursor: next })
  }),
]
