import type { BalanceReference, BillingBatch, ChargeLine, ImportRow, Invoice, InvoiceAdjustment, Meter, MeterAssignment, MonthResultRevision, Reading, Tariff } from '../api/types'
import { ROOM_B5_305 } from './housing'

// Finance data behind the mock API (S2-F27). Rebuilt by resetFinance().

const id = (prefix: string, n: number) => `${prefix}-0000-4000-8000-${String(n).padStart(12, '0')}`

export const METER_E = id('f1000001', 1)
export const METER_W = id('f1000002', 2)
export const METER_SPARE = id('f1000003', 3)
export const ASSIGNMENT_E = id('f2000001', 1)
export const ASSIGNMENT_W = id('f2000002', 2)
export const ASSIGNMENT_E_REVISION = id('f2100001', 1)
export const TARIFF_NOW = id('f3000001', 1)
export const TARIFF_FUTURE = id('f3000002', 2)
export const TARIFF_CANCELLED = id('f3000003', 3)

export interface MockEvidence {
  id: string
  kind: string
  mediaType: string
  content: string
  createdAt: string
}

export interface MockImport {
  id: string
  revision: number
  accepted: boolean
  rows: ImportRow[]
  values: { meterId: string; observedAt: string; registerValue: string; unit: string }[]
}

export type MockInvoice = Omit<Invoice, 'financialReference'>

export interface MockResult extends MonthResultRevision {
  studentAccountId: string
  billingMonth: string
  invoiceId: string | null
}

export interface FinanceData {
  references: BalanceReference[]
  adjustments: InvoiceAdjustment[]
  batches: BillingBatch[]
  invoices: MockInvoice[]
  // Students the next preparation cannot complete, or has nothing to charge.
  incomplete: string[]
  noCharge: string[]
  imports: MockImport[]
  // Every revision of every month result, oldest first.
  results: MockResult[]
  // The only difference the server accepts for an invoice, by source correction.
  deltas: Map<string, string>
  // Every revision of every reading, oldest first.
  readings: Reading[]
  meters: Meter[]
  assignments: MeterAssignment[]
  // Every revision of every tariff, oldest first.
  tariffs: Tariff[]
  evidence: MockEvidence[]
  // The time the mock takes as now; tests set it to treat a month as ended.
  clock: string | null
  // First answer of each command, by route and requestId.
  replays: Map<string, { body: string; data: unknown }>
}

export const financeData = {} as FinanceData

export const mockNow = () => (financeData.clock ? new Date(financeData.clock) : new Date())

// Fixed amounts: the mock never calculates money.
export function mockLines(billingMonth: string): ChargeLine[] {
  const [year, month] = billingMonth.split('-').map(Number)
  const periodStart = new Date(Date.UTC(year, month - 1, 1) - 7 * 3_600_000).toISOString()
  const periodEnd = new Date(Date.UTC(year, month, 1) - 7 * 3_600_000).toISOString()
  const shared = { periodStart, periodEnd, residentBillableNights: 30, actualMonthDays: 30, roundingAdjustmentVnd: '0', roundingRuleVersion: 'S2-F15-VND-HALFUP-LR-UUID-BYTE-V1' }
  return [
    {
      id: crypto.randomUUID(),
      roomId: ROOM_B5_305,
      serviceMonth: billingMonth,
      kind: 'RENT',
      amountVnd: '350000',
      calculation: { ...shared, unit: 'resident-night', quantity: '30', unitRateVnd: '350000', roomBillableNights: null, roomConsumption: null, roundedRoomChargeVnd: null, exactAmountVnd: { numerator: '350000', denominator: '1' } },
    },
    {
      id: crypto.randomUUID(),
      roomId: ROOM_B5_305,
      serviceMonth: billingMonth,
      kind: 'ELECTRICITY',
      amountVnd: '88700',
      calculation: { ...shared, unit: 'kWh', quantity: '118.25', unitRateVnd: '3000.5', roomBillableNights: 120, roomConsumption: '118.25', roundedRoomChargeVnd: '354809', exactAmountVnd: { numerator: '354809', denominator: '4' } },
    },
  ]
}

export function mockInvoice(studentAccountId: string, billingMonth: string, seed: Partial<MockInvoice> = {}): MockInvoice {
  return {
    id: crypto.randomUUID(),
    studentAccountId,
    billingMonth,
    reference: `HD-${billingMonth.slice(0, 7)}-${String(financeData.invoices.length + 1).padStart(4, '0')}`,
    issuedAt: mockNow().toISOString(),
    dueDate: '2026-12-25',
    originalTotalVnd: '438700',
    netAdjustmentsVnd: '0',
    netReceiptsVnd: '0',
    outstandingVnd: '438700',
    creditVnd: '0',
    complete: true,
    revision: '1',
    lines: mockLines(billingMonth),
    knownAmounts: { netAdjustmentsVnd: '0', netReceiptsVnd: '0', outstandingVnd: '438700', creditVnd: '0' },
    completenessReasons: [],
    ...seed,
  }
}

export function resetFinance() {
  financeData.clock = null
  financeData.replays = new Map()
  financeData.meters = [
    { id: METER_E, utility: 'ELECTRICITY', unit: 'kWh', identifier: 'DIEN-B5-305', revision: '1', registerLimit: '99999' },
    { id: METER_W, utility: 'WATER', unit: 'm3', identifier: 'NUOC-B5-305', revision: '1', registerLimit: null },
    { id: METER_SPARE, utility: 'ELECTRICITY', unit: 'kWh', identifier: 'DIEN-DU-PHONG', revision: '0', registerLimit: null },
  ]
  const assignment = (aid: string, meterId: string, revision: string): MeterAssignment => ({ id: aid, meterId, roomId: ROOM_B5_305, effectiveFrom: '2025-12-31T17:00:00Z', effectiveTo: null, revision })
  financeData.assignments = [assignment(ASSIGNMENT_E, METER_E, ASSIGNMENT_E_REVISION), assignment(ASSIGNMENT_W, METER_W, id('f2100002', 2))]
  const tariff = (tid: string, meterAssignmentId: string, effectiveMonth: string, unitPrice: string | null, utility: Tariff['utility'] = 'ELECTRICITY'): Tariff => ({ id: tid, utility, meterAssignmentId, effectiveMonth, unitPrice, revision: '1', cancelled: unitPrice === null })
  financeData.tariffs = [
    tariff(TARIFF_NOW, ASSIGNMENT_E, '2026-12-01', '3000'),
    tariff(TARIFF_FUTURE, ASSIGNMENT_E, '2099-01-01', '3200.5'),
    tariff(TARIFF_CANCELLED, ASSIGNMENT_E, '2098-01-01', null),
    tariff(id('f3000004', 4), ASSIGNMENT_W, '2026-12-01', '15000', 'WATER'),
  ]
  financeData.evidence = []
  financeData.imports = []
  financeData.results = []
  financeData.deltas = new Map()
  financeData.batches = []
  financeData.invoices = []
  financeData.adjustments = []
  financeData.references = []
  financeData.incomplete = []
  financeData.noCharge = []
  financeData.readings = []
}

resetFinance()
