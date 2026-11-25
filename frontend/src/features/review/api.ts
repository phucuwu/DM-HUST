import { useQuery } from '@tanstack/react-query'
import { request } from '../../api/client'
import type { CorrectionRequest, Page, StudentProfile } from '../../api/types'

export const reviewKey = ['student-profiles', 'pending'] as const
export const correctionQueueKey = ['correction-requests', 'open'] as const

export function useReviewQueue(page: number) {
  return useQuery({
    queryKey: [...reviewKey, page],
    queryFn: () => request<Page<StudentProfile>>('/api/student-profiles', { query: { status: 'PENDING', page, size: 20 } }),
  })
}

export function approveProfile(accountId: string, version: number) {
  return request<StudentProfile>(`/api/student-profiles/${accountId}/approve`, { method: 'POST', body: { version } })
}

export function rejectProfile(accountId: string, version: number, reason: string) {
  return request<StudentProfile>(`/api/student-profiles/${accountId}/reject`, { method: 'POST', body: { version, reason } })
}

export function useCorrectionQueue(page: number) {
  return useQuery({
    queryKey: [...correctionQueueKey, page],
    queryFn: () => request<Page<CorrectionRequest>>('/api/admin/correction-requests', { query: { status: 'OPEN', page, size: 20 } }),
  })
}

export function approveCorrection(requestId: string) {
  return request<CorrectionRequest>(`/api/admin/correction-requests/${requestId}/approve`, { method: 'POST' })
}

export function rejectCorrection(requestId: string, reason: string) {
  return request<CorrectionRequest>(`/api/admin/correction-requests/${requestId}/reject`, { method: 'POST', body: { reason } })
}
