import type { ImportRow, Meter, MeterAssignment, Reading, Tariff } from '../api/types'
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

export interface FinanceData {
  imports: MockImport[]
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
  financeData.readings = []
}

resetFinance()
