import { http, HttpResponse, type HttpHandler } from 'msw'
import type { Me, MyInvoiceSummary } from '../api/types'
import { claimView, mockClaim, paymentData, transferOf, without, type MockPaymentInvoice } from './payments'
import { currentAccount, mockState } from './state'

// The student routes of S2-F28 under /api/me, as PaymentClaimController, StudentPaymentHistoryController
// and StaticTransferInstructionsController answer them. Mock only.
const CSRF = 'mock-csrf-token'
const MAX_BYTES = 5_242_880

const ok = <T,>(data: T) => HttpResponse.json({ success: true, data, message: null })
const fail = (status: number, code: string) => HttpResponse.json({ success: false, data: null, error: { code, message: 'server text', details: [] } }, { status })
const invalid = () => fail(400, 'VALIDATION_FAILED')
const hidden = () => fail(404, 'PAYMENT_RESOURCE_NOT_FOUND')

const me = (): Me | null => (mockState.session && mockState.accessValid ? (currentAccount()?.me ?? null) : null)

function denied(request: Request) {
  if (request.method !== 'GET' && request.headers.get('X-XSRF-TOKEN') !== CSRF) return fail(403, 'CSRF_INVALID')
  const caller = me()
  if (!caller) return fail(401, 'AUTH_REQUIRED')
  return caller.classification === 'STUDENT' ? null : fail(403, 'FORBIDDEN')
}

const own = (id: unknown) => paymentData.invoices.find((i) => i.id === id && i.studentAccountId === me()!.accountId)
const ownClaim = (id: unknown) => paymentData.claims.find((c) => c.id === id && c.studentAccountId === me()!.accountId)

const summary = (invoice: MockPaymentInvoice): MyInvoiceSummary => without(invoice, 'studentAccountId', 'lines', 'adjustments', 'postings')

// The same requestId answers as before; with another body it is refused.
function replay(requestId: string, body: string, run: () => unknown) {
  const key = `${me()!.accountId} ${requestId}`
  const seen = paymentData.replays.get(key)
  if (seen) return seen.body === body ? ok(seen.data) : fail(409, 'IDEMPOTENCY_CONFLICT')
  const data = run()
  paymentData.replays.set(key, { body, data })
  return ok(data)
}

const UUID = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i

export const paymentsStudentHandlers: HttpHandler[] = [
  http.get('/api/me/invoices', ({ request }) => {
    const refused = denied(request)
    if (refused) return refused
    const query = new URL(request.url).searchParams
    const page = Number(query.get('page') ?? 0)
    const size = Number(query.get('size') ?? 20)
    const sort = query.get('sort') ?? 'issuedAt,desc'
    if (page < 0 || size < 1 || size > 100 || !['issuedAt,asc', 'issuedAt,desc', 'id,asc', 'id,desc'].includes(sort)) return invalid()
    if (paymentData.balanceDown) return fail(503, 'PAYMENT_BALANCE_UNAVAILABLE')
    const [field, direction] = sort.split(',') as ['issuedAt' | 'id', string]
    const all = paymentData.invoices
      .filter((i) => i.studentAccountId === me()!.accountId)
      .sort((a, b) => a[field].localeCompare(b[field]) * (direction === 'asc' ? 1 : -1))
    return ok({ items: all.slice(page * size, (page + 1) * size).map(summary), page, size, totalElements: all.length, totalPages: Math.ceil(all.length / size) })
  }),

  http.get('/api/me/invoices/:id', ({ request, params }) => {
    const refused = denied(request)
    if (refused) return refused
    const invoice = own(params.id)
    if (!invoice) return hidden()
    if (paymentData.balanceDown) return fail(503, 'PAYMENT_BALANCE_UNAVAILABLE')
    return ok({ ...without(invoice, 'studentAccountId'), claims: paymentData.claims.filter((c) => c.invoiceId === invoice.id).map(claimView) })
  }),

  http.get('/api/me/invoices/:id/transfer-instructions', ({ request, params }) => {
    const refused = denied(request)
    if (refused) return refused
    const invoice = own(params.id)
    if (!invoice) return hidden()
    return paymentData.balanceDown ? fail(503, 'PAYMENT_BALANCE_UNAVAILABLE') : ok(transferOf(invoice))
  }),

  http.post('/api/me/invoices/:id/payment-claims', async ({ request, params }) => {
    const refused = denied(request)
    if (refused) return refused
    const form = await request.formData()
    const names = [...form.keys()]
    const required = ['requestId', 'reportedDate', 'reportedAmountVnd', 'reportedReference', 'evidence']
    const allowed = [...required, 'priorClaimId']
    if (new URL(request.url).search || required.some((n) => !names.includes(n)) || names.some((n) => !allowed.includes(n)) || new Set(names).size !== names.length) return invalid()
    const text = (name: string) => form.get(name) as string | null
    const file = form.get('evidence')
    const requestId = text('requestId')!
    const priorClaimId = text('priorClaimId')
    const fields = { reportedDate: text('reportedDate')!, reportedAmountVnd: text('reportedAmountVnd')!, reportedReference: text('reportedReference')! }
    if (!UUID.test(requestId) || !/^\d{4}-\d{2}-\d{2}$/.test(fields.reportedDate) || !/^[1-9]\d{0,27}$/.test(fields.reportedAmountVnd) || !fields.reportedReference.trim()) return invalid()
    if (!file || typeof file === 'string') return invalid()
    const invoice = own(params.id)
    if (!invoice) return hidden()
    if (file.size > MAX_BYTES) return fail(413, 'TOO_LARGE')
    if (!['application/pdf', 'image/jpeg', 'image/png'].includes(file.type)) return fail(415, 'UNSUPPORTED_MEDIA')
    if (file.size === 0) return fail(400, 'INVALID_CONTENT')
    const body = JSON.stringify([invoice.id, priorClaimId, fields, file.name, file.size, file.type])
    if (priorClaimId && !paymentData.replays.has(`${me()!.accountId} ${requestId}`)) {
      const prior = ownClaim(priorClaimId)
      if (!prior || prior.invoiceId !== invoice.id) return hidden()
      if (prior.status !== 'WITHDRAWN' && prior.status !== 'REJECTED') return fail(409, 'PAYMENT_CLAIM_STATE_CONFLICT')
    }
    return replay(requestId, body, () => {
      const claim = mockClaim({ invoiceId: invoice.id, studentAccountId: me()!.accountId, priorClaimId, submittedAt: new Date().toISOString(), evidenceType: file.type, ...fields })
      paymentData.claims.unshift(claim)
      return claimView(claim)
    })
  }),

  http.post('/api/me/payment-claims/:id/withdraw', async ({ request, params }) => {
    const refused = denied(request)
    if (refused) return refused
    const body = (await request.json().catch(() => ({}))) as { requestId?: string }
    if (!body.requestId || !UUID.test(body.requestId) || Object.keys(body).length !== 1) return invalid()
    const claim = ownClaim(params.id)
    if (!claim) return hidden()
    if (!paymentData.replays.has(`${me()!.accountId} ${body.requestId}`) && claim.status !== 'PENDING') return fail(409, 'PAYMENT_CLAIM_STATE_CONFLICT')
    return replay(body.requestId, `withdraw ${claim.id}`, () => {
      Object.assign(claim, { status: 'WITHDRAWN', decisionAt: new Date().toISOString() })
      return claimView(claim)
    })
  }),

  http.get('/api/me/payment-claims/:id/evidence', ({ request, params }) => {
    const refused = denied(request)
    if (refused) return refused
    const claim = ownClaim(params.id)
    if (!claim) return hidden()
    return new HttpResponse('%PDF-test', { headers: { 'Content-Type': claim.evidenceType, 'Content-Disposition': 'attachment' } })
  }),
]
