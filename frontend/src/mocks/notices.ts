import { NOTICE_KINDS, type AuditGap, type AuditHistoryItem, type DebtReportFlag, type DebtReportRow, type DeliveryStatus, type NoticeFailure, type NoticeKind, type NoticeTeam, type StudentNotice } from '../api/types'
import { APP_REJECTED } from './applications'
import { INVOICE_OPEN } from './payments'

// Notices, failed emails, debt report and audit history of the mock backend (S2-F26). Mock only.

export type MockNotice = StudentNotice & { owner: string }
export type MockFailure = NoticeFailure & { team: NoticeTeam; status: DeliveryStatus }
export type MockAuditItem = AuditHistoryItem & { domain: 'ACCOMMODATION' | 'FINANCE' }

interface NoticeData {
  notices: MockNotice[]
  businessEmails: boolean
  failures: MockFailure[]
  rows: DebtReportRow[]
  flags: DebtReportFlag[]
  // Changes whenever the figures change, so an export of an older view is refused.
  revision: number
  audit: MockAuditItem[]
  gaps: AuditGap[]
  auditPageSize: number
}

const empty = (): NoticeData => ({ notices: [], businessEmails: true, failures: [], rows: [], flags: [], revision: 1, audit: [], gaps: [], auditPageSize: 20 })

export const noticeData: NoticeData = empty()

const id = (prefix: string, n: number) => `${prefix}-0000-4000-8000-${String(n).padStart(12, '0')}`
const AN = 'a1f0c2d4-0001-4000-8000-000000000001'
const CHAU = 'a1f0c2d4-0005-4000-8000-000000000005'
const STAFF = 'b2e1d3c5-0002-4000-8000-000000000102'

export const NOTICE_APPROVED = id('c1000001', 1)
export const NOTICE_ROOM = id('c1000002', 2)
export const NOTICE_INVOICE = id('c1000003', 3)
export const NOTICE_APPEAL = id('c1000004', 4)
export const NOTICE_OF_OTHER = id('c1000099', 99)
export const FAILURE_APPLICATION = id('c2000001', 1)
export const FAILURE_INVOICE = id('c2000002', 2)
export const STUDENT_AN = AN
export const STUDENT_CHAU = CHAU
export const AUDIT_ADJUSTED = id('c3000002', 2)

const recordTypeOf: Record<NoticeKind, string> = {
  APPLICATION_APPROVED: 'APPLICATION',
  APPLICATION_REJECTED: 'APPLICATION',
  APPEAL_DECIDED: 'APPEAL',
  ROOM_ALLOCATED: 'ROOM_ASSIGNMENT',
  ROOM_TRANSFERRED: 'RESIDENCY_EVENT',
  ASSIGNMENT_CANCELLED: 'ROOM_ASSIGNMENT',
  CANCELLATION_REQUEST_DECIDED: 'CANCELLATION_REQUEST',
  INVOICE_ISSUED: 'INVOICE',
  CHARGE_ADJUSTED: 'ADJUSTMENT',
  PAYMENT_CLAIM_CONFIRMED: 'PAYMENT_ACTION',
  PAYMENT_CLAIM_REJECTED: 'PAYMENT_ACTION',
  PAYMENT_POSTING_CORRECTED: 'PAYMENT_ACTION',
  REMINDER_BEFORE_DUE: 'INVOICE',
  REMINDER_FIRST_OVERDUE: 'INVOICE',
}

const hoursAgo = (h: number) => new Date(Date.now() - h * 3_600_000).toISOString()

function notice(noticeId: string, kind: NoticeKind, recordRef: string, hours: number, read = false, owner = AN): MockNotice {
  return { id: noticeId, kind, recordType: recordTypeOf[kind], recordRef, createdAt: hoursAgo(hours), read, owner }
}

function row(invoiceRef: string, studentAccountId: string, studentId: string | null, studentName: string | null, billingMonth: string, outstanding: number, credit = 0): DebtReportRow {
  const adjusted = 350_000
  return {
    invoiceRef,
    studentAccountId,
    studentId,
    studentName,
    billingMonth,
    dueDate: `${billingMonth}-15`,
    originalCharges: 400_000,
    netAdjustments: -50_000,
    adjustedCharges: adjusted,
    netConfirmedReceipts: adjusted - outstanding + credit,
    outstanding,
    credit,
  }
}

const item = (n: number, fields: Partial<MockAuditItem> & Pick<MockAuditItem, 'domain' | 'eventType' | 'recordType' | 'recordRef'>): MockAuditItem => ({
  id: id('c3000001', n),
  actorId: STAFF,
  actorRole: fields.domain === 'FINANCE' ? 'FINANCE_STAFF' : 'ACCOMMODATION_STAFF',
  recordedAt: hoursAgo(n),
  effectiveAt: hoursAgo(n + 1),
  changes: { before: null, after: null },
  reason: null,
  correctsId: null,
  correctedBy: [],
  ...fields,
})

// The data the tests and the local app start from; other tests see an empty set.
export function addNoticesDemo() {
  Object.assign(noticeData, empty())
  noticeData.notices = [
    notice(NOTICE_APPROVED, 'APPLICATION_APPROVED', APP_REJECTED, 1),
    notice(NOTICE_ROOM, 'ROOM_ALLOCATED', id('c4000001', 1), 2),
    notice(NOTICE_INVOICE, 'INVOICE_ISSUED', INVOICE_OPEN, 3),
    notice(NOTICE_APPEAL, 'APPEAL_DECIDED', id('c4000002', 2), 4, true),
    ...NOTICE_KINDS.map((kind, i) => notice(id('c1000010', 10 + i), kind, `REF-${i + 1}`, 24 + i, true)),
    notice(NOTICE_OF_OTHER, 'INVOICE_ISSUED', 'INV-OTHER', 1, false, CHAU),
  ]
  noticeData.failures = [
    { id: FAILURE_APPLICATION, team: 'ACCOMMODATION', status: 'FAILED', kind: 'APPLICATION_APPROVED', recordType: 'APPLICATION', recordRef: APP_REJECTED, attempts: 3, lastErrorClass: 'CONNECT', failedAt: hoursAgo(5) },
    { id: FAILURE_INVOICE, team: 'FINANCE', status: 'FAILED', kind: 'INVOICE_ISSUED', recordType: 'INVOICE', recordRef: 'INV-2026-12-0001', attempts: 3, lastErrorClass: 'TIMEOUT', failedAt: hoursAgo(6) },
  ]
  noticeData.rows = [
    row('INV-2026-11-0001', AN, '20213001', 'Nguyễn Văn An', '2026-11', 350_000),
    row('INV-2026-12-0001', CHAU, '20214502', 'Lê Minh Châu', '2026-12', 150_000),
    row('INV-2026-12-0002', id('c5000001', 1), null, null, '2026-12', 200_000),
    row('INV-2026-12-0003', AN, '20213001', 'Nguyễn Văn An', '2026-12', 0),
  ]
  noticeData.audit = [
    { ...item(2, { domain: 'FINANCE', eventType: 'CHARGE_ADJUSTED', recordType: 'ADJUSTMENT', recordRef: 'ADJ-1', reason: 'Tính sai tiền phòng', changes: { before: { amount: 400000 }, after: { amount: 350000 } }, correctsId: id('c3000001', 3) }), id: AUDIT_ADJUSTED },
    item(3, { domain: 'FINANCE', eventType: 'INVOICE_ISSUED', recordType: 'INVOICE', recordRef: 'INV-2026-12-0001', changes: { before: null, after: { total: 400000 } }, correctedBy: [AUDIT_ADJUSTED] }),
    item(4, { domain: 'ACCOMMODATION', eventType: 'APPLICATION_APPROVED', recordType: 'APPLICATION', recordRef: APP_REJECTED }),
  ]
  noticeData.gaps = [
    { domain: 'FINANCE', outcomeKind: 'PAYMENT_CLAIM_CONFIRMED', expectedEventTypes: ['PAYMENT_POSTED'], recordType: 'PAYMENT_ACTION', recordRef: 'PAY-1', outcomeRecordedAt: '2026-12-20T09:00:00+07:00' },
  ]
}

export function resetNotices() {
  Object.assign(noticeData, empty())
}
