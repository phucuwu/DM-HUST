import { useQuery } from '@tanstack/react-query'
import { request } from '../../api/client'
import type { ApplicationInput, OwnApplication, Page, PublishedIntake } from '../../api/types'

// Student routes of specs/013-s2-applications/contracts/http-api.md (AGREED).

export const applicationKeys = {
  intakes: ['applications', 'published-intakes'] as const,
  mine: ['applications', 'mine'] as const,
}

export function usePublishedIntakes(page: number) {
  return useQuery({
    queryKey: [...applicationKeys.intakes, page],
    queryFn: () => request<Page<PublishedIntake>>('/api/me/intakes', { query: { page, size: 20 } }),
  })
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

export const submitApplication = (body: ApplicationInput & { intakeId: string; declarationAccepted: boolean }) =>
  request<OwnApplication>('/api/me/applications', { method: 'POST', body })
