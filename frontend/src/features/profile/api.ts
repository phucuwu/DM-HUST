import { meQueryKey } from '../auth/api'
import { useQuery, type QueryClient } from '@tanstack/react-query'
import { request } from '../../api/client'
import { isApiError } from '../../api/errors'
import type { CorrectionRequest, HistoryEntry, Me, Page, StudentProfile, StudentProfileInput } from '../../api/types'

export const ownProfileKey = ['me', 'student-profile'] as const

// 404 means the profile was never submitted.
export function useOwnProfile() {
  return useQuery({
    queryKey: ownProfileKey,
    queryFn: async () => {
      try {
        return await request<StudentProfile>('/api/me/student-profile')
      } catch (error) {
        if (isApiError(error) && error.status === 404) return null
        throw error
      }
    },
  })
}

export function submitOwnProfile(input: StudentProfileInput) {
  return request<StudentProfile>('/api/me/student-profile', { method: 'PUT', body: input })
}

export function useOwnHistory(page: number) {
  return useQuery({
    queryKey: ['me', 'history', page],
    queryFn: () => request<Page<HistoryEntry>>('/api/me/student-profile/history', { query: { page, size: 20 } }),
  })
}

export const ownRequestsKey = ['me', 'correction-requests'] as const

const requestLimit = 100

export function useOwnRequests() {
  return useQuery({
    queryKey: ownRequestsKey,
    queryFn: () => request<Page<CorrectionRequest>>('/api/me/student-profile/correction-requests', { query: { size: requestLimit } }),
  })
}

export function submitCorrectionRequest(changes: CorrectionRequest['changes'], reason: string) {
  return request<CorrectionRequest>('/api/me/student-profile/correction-requests', {
    method: 'POST',
    body: { changes, reason },
  })
}

type RequestsPage = Page<CorrectionRequest>

// Java Instant can include fractions smaller than Date.parse's millisecond precision.
function fraction(instant: string) {
  return Number(instant.match(/\.\d+/)?.[0] ?? 0)
}

export function addCorrection(page: RequestsPage, created: CorrectionRequest): RequestsPage {
  // A concurrent read may already include this request, even a later decision.
  if (page.items.some((item) => item.requestId === created.requestId)) return page

  const items = [created, ...page.items].sort((a, b) =>
    Date.parse(b.submittedAt) - Date.parse(a.submittedAt) ||
    fraction(b.submittedAt) - fraction(a.submittedAt) ||
    a.requestId.localeCompare(b.requestId),
  )
  const totalElements = page.totalElements + 1
  return { ...page, items: items.slice(0, page.size), totalElements, totalPages: Math.ceil(totalElements / page.size) }
}

export function correctionSubmission(client: QueryClient) {
  const filters = { queryKey: ownRequestsKey, exact: true }
  const query = client.getQueryCache().find(filters)
  const account = () => client.getQueryData<Me>(meQueryKey)?.accountId
  const id = account()
  // Logout clears the cache. A new login can reuse both the account ID and the key.
  const current = () => id && account() === id && query && client.getQueryCache().find(filters) === query

  return {
    async accept(created: CorrectionRequest) {
      if (!current()) return
      await client.cancelQueries(filters)
      if (!current()) return
      client.setQueryData<RequestsPage>(ownRequestsKey, (page) =>
        page?.page === 0 && page.size === requestLimit ? addCorrection(page, created) : undefined,
      )
    },
    async conflict() {
      if (current()) await client.invalidateQueries(filters)
    },
  }
}
