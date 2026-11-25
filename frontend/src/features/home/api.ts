import { useQuery } from '@tanstack/react-query'
import { request } from '../../api/client'
import type { OccupancySnapshot, Page, StudentHome } from '../../api/types'

export function useStudentHome() {
  return useQuery({ queryKey: ['me', 'home'], queryFn: () => request<StudentHome>('/api/me/home') })
}

// Counts read `totalElements` of a one-item page (AC-S1-F06-004-06, 004-07).
// Each query runs only for the role that may call it, so no call ends in 403.
export function usePendingProfileCount(enabled: boolean) {
  return useQuery({
    queryKey: ['student-profiles', 'pending', 'count'],
    queryFn: () => request<Page<unknown>>('/api/student-profiles', { query: { status: 'PENDING', size: 1 } }),
    select: (page) => page.totalElements,
    enabled,
  })
}

export function useOpenCorrectionCount(enabled: boolean) {
  return useQuery({
    queryKey: ['correction-requests', 'open', 'count'],
    queryFn: () => request<Page<unknown>>('/api/admin/correction-requests', { query: { status: 'OPEN', size: 1 } }),
    select: (page) => page.totalElements,
    enabled,
  })
}

// readOccupancy (occupancy-api.yaml, AGREED 2026-11-25). Building totals only (AC-S1-F06-004-08).
export function useOccupancy() {
  return useQuery({ queryKey: ['occupancy'], queryFn: () => request<OccupancySnapshot>('/api/occupancy') })
}
