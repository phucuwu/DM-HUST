import { useQuery } from '@tanstack/react-query'
import { request } from '../../api/client'
import type { OwnApplication, Page } from '../../api/types'

// Student routes of specs/013-s2-applications/contracts/http-api.md (AGREED).

export const applicationKeys = {
  mine: ['applications', 'mine'] as const,
}

export function useMyApplications(page: number, size = 20) {
  return useQuery({
    queryKey: [...applicationKeys.mine, 'list', page, size],
    queryFn: () => request<Page<OwnApplication>>('/api/me/applications', { query: { page, size } }),
  })
}

export function useMyApplication(id: string) {
  return useQuery({
    queryKey: [...applicationKeys.mine, 'one', id],
    queryFn: () => request<OwnApplication>(`/api/me/applications/${id}`),
  })
}
