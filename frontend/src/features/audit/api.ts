import { useInfiniteQuery } from '@tanstack/react-query'
import { request } from '../../api/client'
import type { AuditDomain, AuditHistory } from '../../api/types'

export type AuditFilters = {
  domain: AuditDomain
  recordType?: string
  recordRef?: string
  eventType?: string
  actorId?: string
  from?: string
  to?: string
}

// `run` counts the searches, so that searching again starts from the first page.
export function useAuditHistory(filters: AuditFilters, run: number) {
  return useInfiniteQuery({
    queryKey: ['audit-history', filters, run],
    queryFn: ({ pageParam }) => request<AuditHistory>('/api/audit-history', { query: { ...filters, cursor: pageParam } }),
    initialPageParam: undefined as string | undefined,
    getNextPageParam: (last) => last.nextCursor ?? undefined,
  })
}
