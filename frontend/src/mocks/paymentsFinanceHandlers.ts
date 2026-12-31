import { http, HttpResponse, type HttpHandler } from 'msw'
import type { ExceptionKind, PaymentPosting, ReceiptException } from '../api/types'
import { denied, fail, ok, paged, UUID } from './financeHandlers'
import { claimView, paymentData, type MockClaim, type MockPaymentInvoice } from './payments'

// The Finance routes of S2-F28 under /api/finance, as the controllers of modules/finance answer them. Mock only.
const MAX_PDF = 5_000_000
const MAX_IMAGE = 5_242_880
const KINDS: ExceptionKind[] = ['UNCLAIMED', 'AMBIGUOUS', 'SPLIT', 'UNVERIFIED_ID', 'UNVERIFIED_AMOUNT']

const invalid = () => fail(400, 'VALIDATION_FAILED')
const hidden = () => fail(404, 'PAYMENT_RESOURCE_NOT_FOUND')
const cannotPost = () => fail(409, 'RECEIPT_POSTING_CONFLICT')
const now = () => new Date().toISOString()
const today = () => new Date(Date.now() + 7 * 3_600_000).toISOString().slice(0, 10)
const claimOf = (id: unknown) => paymentData.claims.find((c) => c.id === id)

function replay(requestId: string, body: string, run: () => Response | object) {
  const key = `finance ${requestId}`
  const seen = paymentData.replays.get(key)
  if (seen) return seen.body === body ? ok(seen.data) : fail(409, 'IDEMPOTENCY_CONFLICT')
  const data = run()
  if (data instanceof Response) return data
  paymentData.replays.set(key, { body, data })
  return ok(data)
}

async function json(request: Request, required: string[], optional: string[] = []) {
  const body = (await request.json().catch(() => null)) as Record<string, unknown> | null
  if (!body || required.some((k) => !(k in body)) || Object.keys(body).some((k) => !required.includes(k) && !optional.includes(k))) return null
  return UUID.test(String(body.requestId)) ? body : null
}

// Each part once, the listed ones only, and exactly one file.
async function multipart(request: Request, fileName: string, required: string[], optional: string[] = []) {
  const form = await request.formData()
  const names = [...form.keys()]
  const allowed = [...required, ...optional, fileName]
  if (new URL(request.url).search || [...required, fileName].some((n) => !names.includes(n))) return null
  if (names.some((n) => !allowed.includes(n)) || new Set(names).size !== names.length) return null
  const file = form.get(fileName)
  if (!file || typeof file === 'string') return null
  const fields = Object.fromEntries([...form].filter(([name]) => name !== fileName)) as Record<string, string>
  return UUID.test(fields.requestId ?? '') ? { fields, file } : null
}

function fileRefusal(file: File, limit: number, types: string[]) {
  if (file.size > limit) return fail(413, 'TOO_LARGE')
  if (!types.includes(file.type)) return fail(415, 'UNSUPPORTED_MEDIA')
  return file.size === 0 ? fail(400, 'INVALID_CONTENT') : null
}

const fingerprint = (fields: object, file: File) => JSON.stringify([fields, file.name, file.size, file.type])

function badReceived(date?: string, at?: string) {
  if (date && (!/^\d{4}-\d{2}-\d{2}$/.test(date) || date > today())) return true
  if (!at) return false
  const instant = Date.parse(at)
  return !date || Number.isNaN(instant) || instant > Date.now() || new Date(instant + 7 * 3_600_000).toISOString().slice(0, 10) !== date
}

// The mock server does the sums; the pages never do.
export function post(invoice: MockPaymentInvoice, kind: PaymentPosting['kind'], deltaVnd: string, priorPostingId: string | null) {
  const posting = { id: crypto.randomUUID(), postedAt: now(), kind, deltaVnd, priorPostingId }
  invoice.postings.push(posting)
  const paid = BigInt(invoice.netConfirmedVnd) + BigInt(deltaVnd)
  const rest = BigInt(invoice.adjustedVnd) - paid
  invoice.netConfirmedVnd = String(paid)
  invoice.outstandingVnd = String(rest > 0n ? rest : 0n)
  invoice.creditVnd = String(rest < 0n ? -rest : 0n)
  invoice.settlement = rest <= 0n ? 'PAID' : paid > 0n ? 'PARTIALLY_PAID' : 'UNPAID'
  return posting
}

function decide(claim: MockClaim, status: 'CONFIRMED' | 'REJECTED', reason: string | null = null) {
  Object.assign(claim, { status, decisionAt: now(), permittedReason: reason })
  return claimView(claim)
}

const byId = <T extends { id: string }>(a: T, b: T) => a.id.localeCompare(b.id)

function sorted<T extends { id: string }>(items: T[], request: Request, time: keyof T, fallback: string) {
  const [field, direction] = (new URL(request.url).searchParams.get('sort') ?? fallback).split(',')
  if ((field !== String(time) && field !== 'id') || (direction !== 'asc' && direction !== 'desc')) return null
  const list = [...items].sort((a, b) => (field === 'id' ? byId(a, b) : String(a[time]).localeCompare(String(b[time]))))
  return direction === 'asc' ? list : list.reverse()
}

function listed<T extends { id: string }>(request: Request, items: T[], time: keyof T, fallback: string) {
  const list = sorted(items, request, time, fallback)
  return list ? ok(paged(list, request)) : invalid()
}

export const paymentsFinanceHandlers: HttpHandler[] = [
  http.get('/api/finance/payment-claims', ({ request }) =>
    denied(request) ??
    listed(
      request,
      paymentData.claims.filter((c) => c.status === 'PENDING').map((c) => ({ ...claimView(c), studentAccountId: c.studentAccountId })),
      'submittedAt',
      'submittedAt,desc',
    ),
  ),

  http.get('/api/finance/payment-claims/:id/evidence', ({ request, params }) => {
    const refused = denied(request)
    if (refused) return refused
    const claim = claimOf(params.id)
    if (!claim) return hidden()
    return new HttpResponse('%PDF-test', { headers: { 'Content-Type': claim.evidenceType, 'Content-Disposition': 'attachment' } })
  }),

  http.post('/api/finance/payment-claims/:id/reject', async ({ request, params }) => {
    const refused = denied(request)
    if (refused) return refused
    const body = await json(request, ['requestId', 'reason'])
    if (!body || typeof body.reason !== 'string' || !body.reason.trim()) return invalid()
    return replay(String(body.requestId), JSON.stringify([params.id, body.reason]), () => {
      const claim = claimOf(params.id)
      if (!claim) return hidden()
      if (claim.status !== 'PENDING') return fail(409, 'PAYMENT_CLAIM_STATE_CONFLICT')
      return { claim: decide(claim, 'REJECTED', body.reason as string), activePostingId: null, receiptId: null }
    })
  }),

  http.post('/api/finance/payment-claims/:id/confirm', async ({ request, params }) => {
    const refused = denied(request)
    if (refused) return refused

    const confirm = (exceptionId: string | undefined, amount: string | null) => {
      const claim = claimOf(params.id)
      if (!claim) return hidden()
      const exception = exceptionId ? paymentData.exceptions.find((e) => e.id === exceptionId) : undefined
      if (exceptionId && (!exception || exception.kind === 'SPLIT' || (exception.claimId && exception.claimId !== claim.id))) return cannotPost()
      // Without a new extract only a stored, unused receipt can be posted.
      if (amount === null && !(exception?.receiptId && (exception.kind === 'UNCLAIMED' || exception.kind === 'REVERSED'))) return cannotPost()
      const invoice = paymentData.invoices.find((i) => i.id === claim.invoiceId)
      if (claim.status !== 'PENDING' || !invoice) return cannotPost()
      paymentData.exceptions = paymentData.exceptions.filter((e) => e !== exception)
      const posting = post(invoice, 'CONFIRM', amount ?? paymentData.receipts.get(exception!.receiptId!) ?? claim.reportedAmountVnd, null)
      return { claim: decide(claim, 'CONFIRMED'), activePostingId: posting.id, receiptId: exception?.receiptId ?? crypto.randomUUID() }
    }

    if (!(request.headers.get('Content-Type') ?? '').startsWith('multipart/')) {
      const body = await json(request, ['requestId', 'exceptionId'])
      if (!body) return invalid()
      return replay(String(body.requestId), JSON.stringify([params.id, body.exceptionId]), () => confirm(String(body.exceptionId), null))
    }
    const form = await multipart(request, 'bankExtract', ['requestId', 'receivingAccountId', 'canonicalBankId', 'receivedDate', 'creditedCurrency', 'creditedAmountVnd'], ['receivedAt', 'exceptionId'])
    if (!form) return invalid()
    const { fields, file } = form
    const refusedFile = fileRefusal(file, MAX_PDF, ['application/pdf'])
    if (refusedFile) return refusedFile
    if (!/^[1-9]\d{0,27}$/.test(fields.creditedAmountVnd!) || fields.creditedCurrency !== 'VND' || !fields.canonicalBankId!.trim() || badReceived(fields.receivedDate, fields.receivedAt)) return invalid()
    return replay(fields.requestId!, fingerprint([params.id, fields], file), () => {
      const known = paymentData.accounts.some((a) => a.accountId === fields.receivingAccountId)
      if (!known || paymentData.bankIds.has(fields.canonicalBankId!)) return cannotPost()
      const result = confirm(fields.exceptionId, fields.creditedAmountVnd!)
      if (!(result instanceof Response)) paymentData.bankIds.add(fields.canonicalBankId!)
      return result
    })
  }),

  http.get('/api/finance/receipt-exceptions', ({ request }) => denied(request) ?? listed(request, paymentData.exceptions, 'openedAt', 'openedAt,desc')),

  http.post('/api/finance/receipt-exceptions', async ({ request }) => {
    const refused = denied(request)
    if (refused) return refused
    const optional = ['claimId', 'receivingAccountId', 'receivedDate', 'receivedAt', 'canonicalBankId', 'creditedCurrency', 'creditedAmount']
    const form = await multipart(request, 'bankExtract', ['requestId', 'kind', 'reason'], optional)
    if (!form) return invalid()
    const { fields, file } = form
    const refusedFile = fileRefusal(file, MAX_PDF, ['application/pdf'])
    if (refusedFile) return refusedFile
    const kind = fields.kind as ExceptionKind
    if (!KINDS.includes(kind) || !fields.reason!.trim() || Object.values(fields).some((v) => !v.trim())) return invalid()
    if (badReceived(fields.receivedDate, fields.receivedAt) || (fields.creditedAmount && !/^\d+(\.\d+)?$/.test(fields.creditedAmount))) return invalid()
    if (fields.claimId && !claimOf(fields.claimId)) return hidden()
    if (fields.receivingAccountId && !paymentData.accounts.some((a) => a.accountId === fields.receivingAccountId)) return invalid()
    return replay(fields.requestId!, fingerprint(fields, file), () => {
      const complete = fields.receivingAccountId && fields.canonicalBankId && fields.receivedDate && fields.creditedCurrency === 'VND' && fields.creditedAmount
      if (complete && paymentData.bankIds.has(fields.canonicalBankId!)) return cannotPost()
      const receiptId = complete && !kind.startsWith('UNVERIFIED') ? crypto.randomUUID() : null
      if (receiptId) {
        paymentData.bankIds.add(fields.canonicalBankId!)
        paymentData.receipts.set(receiptId, fields.creditedAmount!)
      }
      const item: ReceiptException = { id: crypto.randomUUID(), openedAt: now(), kind, reason: fields.reason!, receiptId, claimId: fields.claimId ?? null }
      paymentData.exceptions.push(item)
      return item
    })
  }),

  http.get('/api/finance/receipts/:id/bank-evidence', ({ request, params }) => {
    const refused = denied(request)
    if (refused) return refused
    if (!paymentData.exceptions.some((e) => e.receiptId === params.id)) return hidden()
    return new HttpResponse('%PDF-test', { headers: { 'Content-Type': 'application/pdf', 'Content-Disposition': 'attachment; filename="bank-extract.pdf"' } })
  }),

  http.post('/api/finance/postings/:id/correct', async ({ request, params }) => {
    const refused = denied(request)
    if (refused) return refused
    const body = await json(request, ['requestId', 'reason'], ['targetClaimId'])
    if (!body || typeof body.reason !== 'string' || !body.reason.trim()) return invalid()
    if ('targetClaimId' in body && !UUID.test(String(body.targetClaimId))) return invalid()
    return replay(String(body.requestId), JSON.stringify([params.id, body.reason, body.targetClaimId]), () => {
      const source = paymentData.invoices.find((i) => i.postings.some((p) => p.id === params.id))
      const original = source?.postings.find((p) => p.id === params.id)
      if (!source || !original) return hidden()
      if (original.kind === 'REVERSAL' || source.postings.some((p) => p.priorPostingId === original.id)) return cannotPost()
      const reversal = post(source, 'REVERSAL', `-${original.deltaVnd}`, original.id)
      const receiptId = crypto.randomUUID()
      paymentData.receipts.set(receiptId, original.deltaVnd)
      // A target that is missing, of the same invoice or no longer pending is left out without an error.
      const claim = claimOf(body.targetClaimId)
      const target = claim?.status === 'PENDING' && claim.invoiceId !== source.id ? paymentData.invoices.find((i) => i.id === claim.invoiceId) : undefined
      const result = { originalPostingId: original.id, reversalPostingId: reversal.id, receiptId, recordedAt: now() }
      if (claim && target) {
        decide(claim, 'CONFIRMED')
        return { ...result, correctedPostingId: post(target, 'CORRECTED_POSTING', original.deltaVnd, original.id).id, exceptionId: null }
      }
      const exceptionId = crypto.randomUUID()
      paymentData.exceptions.push({ id: exceptionId, openedAt: now(), kind: 'REVERSED', reason: body.reason as string, receiptId, claimId: null })
      return { ...result, correctedPostingId: null, exceptionId }
    })
  }),

  http.get('/api/finance/receiving-instructions', ({ request }) => denied(request) ?? listed(request, paymentData.accounts, 'effectiveFrom', 'effectiveFrom,desc')),

  http.post('/api/finance/receiving-instructions', async ({ request }) => {
    const refused = denied(request)
    if (refused) return refused
    const fields = ['bank', 'beneficiary', 'accountNumber', 'reason'] as const
    const body = await json(request, ['requestId', ...fields, 'effectiveFrom', 'expectedCurrentVersionId'])
    if (!body || fields.some((f) => typeof body[f] !== 'string' || !(body[f] as string).trim())) return invalid()
    const from = Date.parse(String(body.effectiveFrom))
    if (Number.isNaN(from)) return invalid()
    return replay(String(body.requestId), JSON.stringify(body), () => {
      const newest = sorted(paymentData.accounts, request, 'effectiveFrom', 'effectiveFrom,desc')![0]
      const stale = body.expectedCurrentVersionId !== (newest?.id ?? null)
      if (stale || from < Date.now() || (newest && from <= Date.parse(newest.effectiveFrom))) return fail(409, 'RECEIVING_INSTRUCTION_CONFLICT')
      if (newest) newest.effectiveUntil = String(body.effectiveFrom)
      const text = (f: (typeof fields)[number]) => body[f] as string
      const version = { id: crypto.randomUUID(), accountId: crypto.randomUUID(), bank: text('bank'), beneficiary: text('beneficiary'), accountNumber: text('accountNumber'), effectiveFrom: String(body.effectiveFrom), effectiveUntil: null, reason: text('reason') }
      paymentData.accounts.push(version)
      return version
    })
  }),

  http.put('/api/finance/receiving-instructions/:versionId/qr', async ({ request, params }) => {
    const refused = denied(request)
    if (refused) return refused
    const form = await multipart(request, 'qr', ['requestId'])
    if (!form) return invalid()
    const refusedFile = fileRefusal(form.file, MAX_IMAGE, ['image/png', 'image/jpeg'])
    if (refusedFile) return refusedFile
    const versionId = String(params.versionId)
    return replay(form.fields.requestId!, fingerprint([versionId], form.file), () => {
      if (!paymentData.accounts.some((a) => a.id === versionId)) return fail(404, 'RECEIVING_INSTRUCTION_NOT_FOUND')
      if (paymentData.qr.has(versionId)) return fail(409, 'RECEIVING_QR_CONFLICT')
      paymentData.qr.add(versionId)
      return { versionId, associatedAt: now(), mediaType: form.file.type }
    })
  }),
]
