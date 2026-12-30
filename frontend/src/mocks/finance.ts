// Finance data behind the mock API (S2-F27). Rebuilt by resetFinance().

export interface FinanceData {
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
}

resetFinance()
