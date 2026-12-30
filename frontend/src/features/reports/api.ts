import { useQuery } from '@tanstack/react-query'
import { request, requestFile } from '../../api/client'
import type { DebtReport, DebtStatus } from '../../api/types'

export const reportKeys = { all: ['debt-report'] as const }

// The filters as the route names them; one left out is not used.
export type ReportFilters = {
  reference?: string
  billingMonth?: string
  status?: DebtStatus
  studentId?: string
}

export function useDebtReport(filters: ReportFilters, page: number) {
  return useQuery({
    queryKey: [...reportKeys.all, filters, page],
    queryFn: () => request<DebtReport>('/api/finance/debt-report', { query: { ...filters, page, size: 20 } }),
  })
}

// The export of a viewed report: its reference, its filters and its fingerprint.
export function debtReportCsv(filters: ReportFilters, report: DebtReport) {
  const query = new URLSearchParams({ reference: report.reference })
  for (const key of ['billingMonth', 'status', 'studentId'] as const) {
    if (filters[key]) query.set(key, filters[key])
  }
  query.set('fingerprint', report.resultFingerprint)
  return requestFile(`/api/finance/debt-report.csv?${query}`)
}
