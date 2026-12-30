import { financeData, mockInvoice } from './finance'
import type { MyInvoice, PaymentClaim, ReceiptException, ReceivingVersion, TransferInstructions } from '../api/types'

// One store for both sides of S2-F28, so that a claim of a student shows in the Finance queue.
// Test data only: the account numbers and files are made up.
export type MockPaymentInvoice = Omit<MyInvoice, 'claims'> & { studentAccountId: string }
export type MockClaim = PaymentClaim & { studentAccountId: string; evidenceType: string }

interface PaymentData {
  invoices: MockPaymentInvoice[]
  claims: MockClaim[]
  exceptions: ReceiptException[]
  accounts: ReceivingVersion[]
  // Versions that have a QR image.
  qr: Set<string>
  // Bank transaction codes already recorded.
  bankIds: Set<string>
  // The credited amount of a kept receipt.
  receipts: Map<string, string>
  balanceDown: boolean
  // requestId to the body it was first used with and its answer.
  replays: Map<string, { body: string; data: unknown }>
}

const empty = (): PaymentData => ({ invoices: [], claims: [], exceptions: [], accounts: [], qr: new Set(), bankIds: new Set(), receipts: new Map(), balanceDown: false, replays: new Map() })

export const paymentData: PaymentData = empty()

export function resetPayments() {
  Object.assign(paymentData, empty())
}

const id = (prefix: string, n: number) => `${prefix}-0000-4000-8000-${String(n).padStart(12, '0')}`

export const PAY_STUDENT = 'a1f0c2d4-0001-4000-8000-000000000001'
export const PAY_OTHER_STUDENT = 'a1f0c2d4-0005-4000-8000-000000000005'
export const INVOICE_OPEN = id('f8000000', 1)
export const INVOICE_PAID = id('f8000000', 2)
export const INVOICE_OTHER = id('f8000000', 3)
export const CLAIM_PENDING = id('f9000000', 1)
export const CLAIM_REJECTED = id('f9000000', 2)
export const POSTING_PAID = id('fa000000', 1)
export const ACCOUNT_VERSION = id('fb000000', 1)
// A 1x1 PNG.
export const QR_PNG = 'iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNk+M9QDwADhgGAWjR9awAAAABJRU5ErkJggg=='

export function mockPaymentInvoice(seed: Partial<MockPaymentInvoice> = {}): MockPaymentInvoice {
  return {
    id: crypto.randomUUID(),
    studentAccountId: PAY_STUDENT,
    invoiceReference: 'HD-2026-12-0001',
    issuedAt: '2026-12-01T02:00:00Z',
    dueDate: '2026-12-15',
    settlement: 'UNPAID',
    originalVnd: '450000',
    adjustedVnd: '438700',
    netConfirmedVnd: '0',
    outstandingVnd: '438700',
    creditVnd: '0',
    overdue: true,
    lines: [{ id: id('fc000000', 1), label: 'Tiền phòng tháng 12/2026', amountVnd: '450000' }],
    adjustments: [{ id: id('fd000000', 1), postedAt: '2026-12-03T02:00:00Z', deltaVnd: '-11300', reason: 'Giảm theo ngày ở thực tế' }],
    postings: [],
    ...seed,
  }
}

export function mockClaim(seed: Partial<MockClaim> = {}): MockClaim {
  return {
    id: crypto.randomUUID(),
    invoiceId: INVOICE_OPEN,
    studentAccountId: PAY_STUDENT,
    priorClaimId: null,
    status: 'PENDING',
    submittedAt: '2026-12-10T03:00:00Z',
    reportedDate: '2026-12-10',
    reportedAmountVnd: '438700',
    reportedReference: 'FT26344000001',
    decisionAt: null,
    permittedReason: null,
    evidenceType: 'application/pdf',
    ...seed,
  }
}

// A record without the fields that only the mock store keeps.
export function without<T extends object, K extends keyof T>(record: T, ...keys: K[]): Omit<T, K> {
  const copy = { ...record }
  for (const key of keys) delete copy[key]
  return copy
}

export const claimView = (claim: MockClaim): PaymentClaim => without(claim, 'studentAccountId', 'evidenceType')

export function currentVersion(now = Date.now()) {
  return paymentData.accounts.find((v) => Date.parse(v.effectiveFrom) <= now && (!v.effectiveUntil || Date.parse(v.effectiveUntil) > now))
}

export function transferOf(invoice: MockPaymentInvoice): TransferInstructions {
  if (invoice.outstandingVnd === '0') return { state: 'SETTLED' }
  const version = currentVersion()
  if (!version) return { state: 'DESTINATION_UNAVAILABLE' }
  const { bank, beneficiary, accountNumber } = version
  const fields = { bank, beneficiary, accountNumber, invoiceReference: invoice.invoiceReference, suggestedVnd: invoice.outstandingVnd, currency: 'VND' as const }
  return paymentData.qr.has(version.id) ? { state: 'AVAILABLE', fields, qrPngBase64: QR_PNG } : { state: 'TEXT_ONLY', fields }
}

// The data the payment tests start from; other tests see an empty set.
export function addPaymentsDemo() {
  resetPayments()
  paymentData.invoices = [
    mockPaymentInvoice({ id: INVOICE_OPEN }),
    mockPaymentInvoice({
      id: INVOICE_PAID,
      invoiceReference: 'HD-2026-11-0007',
      issuedAt: '2026-11-01T02:00:00Z',
      dueDate: '2026-11-15',
      settlement: 'PAID',
      netConfirmedVnd: '440000',
      outstandingVnd: '0',
      creditVnd: '1300',
      overdue: false,
      postings: [{ id: POSTING_PAID, postedAt: '2026-11-12T03:00:00Z', kind: 'CONFIRM', deltaVnd: '440000', priorPostingId: null }],
    }),
    mockPaymentInvoice({ id: INVOICE_OTHER, studentAccountId: PAY_OTHER_STUDENT, invoiceReference: 'HD-2026-12-0002' }),
  ]
  paymentData.claims = [
    mockClaim({ id: CLAIM_PENDING }),
    mockClaim({ id: CLAIM_REJECTED, status: 'REJECTED', submittedAt: '2026-12-08T03:00:00Z', reportedDate: '2026-12-08', reportedReference: 'FT26342000009', decisionAt: '2026-12-09T03:00:00Z', permittedReason: 'Chưa thấy giao dịch trên sao kê' }),
  ]
  paymentData.accounts = [
    { id: ACCOUNT_VERSION, accountId: id('fb100000', 1), bank: 'MB Bank', beneficiary: 'KY TUC XA THU NGHIEM', accountNumber: '0000123456789', effectiveFrom: '2026-01-01T00:00:00Z', effectiveUntil: null, reason: 'Tài khoản thử nghiệm' },
  ]
  paymentData.qr = new Set([ACCOUNT_VERSION])
  // The same invoices as GET /api/finance/invoices/{id} gives them to Finance.
  financeData.invoices.push(
    ...paymentData.invoices.map((i) => mockInvoice(i.studentAccountId, `${i.issuedAt.slice(0, 7)}-01`, { id: i.id, reference: i.invoiceReference, outstandingVnd: i.outstandingVnd })),
  )
}
