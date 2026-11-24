import { useQuery } from '@tanstack/react-query'
import { request } from '../../api/client'
import { isApiError } from '../../api/errors'
import type { CorrectionRequest, HistoryEntry, Page, StudentProfile, StudentProfileInput } from '../../api/types'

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

export function useOwnRequests() {
  return useQuery({
    queryKey: ownRequestsKey,
    queryFn: () => request<Page<CorrectionRequest>>('/api/me/student-profile/correction-requests', { query: { size: 100 } }),
  })
}

export function submitCorrectionRequest(changes: CorrectionRequest['changes'], reason: string) {
  return request<CorrectionRequest>('/api/me/student-profile/correction-requests', {
    method: 'POST',
    body: { changes, reason },
  })
}
