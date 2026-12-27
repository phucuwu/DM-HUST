import { useQuery } from '@tanstack/react-query'
import { request } from '../../api/client'
import type { ApplicationInput, Intake, IntakeDraft, OwnApplication, Page, PublishedIntake } from '../../api/types'

// Student routes of specs/013-s2-applications/contracts/http-api.md (AGREED).

export const applicationKeys = {
  intakes: ['applications', 'published-intakes'] as const,
  mine: ['applications', 'mine'] as const,
  staffIntakes: ['applications', 'staff-intakes'] as const,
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

export const editApplication = (id: string, body: ApplicationInput & { revision: number }) =>
  request<OwnApplication>(`/api/me/applications/${id}`, { method: 'PATCH', body })

export const withdrawApplication = (id: string, body: { revision: number; reason: string | null }) =>
  request<OwnApplication>(`/api/me/applications/${id}/withdraw`, { method: 'POST', body })

export const fileAppeal = (id: string, body: { reason: string }) =>
  request<OwnApplication>(`/api/me/applications/${id}/appeals`, { method: 'POST', body })

// Staff routes

export function useIntakes(page: number) {
  return useQuery({
    queryKey: [...applicationKeys.staffIntakes, 'list', page],
    queryFn: () => request<Page<Intake>>('/api/intakes', { query: { page, size: 20 } }),
  })
}

export function useIntake(id: string) {
  return useQuery({
    queryKey: [...applicationKeys.staffIntakes, 'one', id],
    queryFn: () => request<Intake>(`/api/intakes/${id}`),
  })
}

export const createIntake = (body: IntakeDraft) => request<Intake>('/api/intakes', { method: 'POST', body })

export const editIntake = (id: string, body: IntakeDraft & { version: number }) =>
  request<Intake>(`/api/intakes/${id}`, { method: 'PATCH', body })

export const publishIntake = (id: string, version: number) =>
  request<Intake>(`/api/intakes/${id}/publish`, { method: 'POST', body: { version } })

export const cancelIntake = (id: string, version: number) =>
  request<Intake>(`/api/intakes/${id}/cancel`, { method: 'POST', body: { version } })
