import { useQuery } from '@tanstack/react-query'
import { request, requestFile } from '../../api/client'
import type { Appeal, AppealFile, AppealStatus, ApplicationInput, ApplicationStatus, ApplicationSummary, EvidenceFile, EvidenceRef, Intake, IntakeDraft, OwnApplication, Page, PublishedIntake, StaffApplication } from '../../api/types'

// Student routes of specs/013-s2-applications/contracts/http-api.md (AGREED).

export const applicationKeys = {
  intakes: ['applications', 'published-intakes'] as const,
  mine: ['applications', 'mine'] as const,
  documents: ['applications', 'documents'] as const,
  staffIntakes: ['applications', 'staff-intakes'] as const,
  review: ['applications', 'review'] as const,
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

// With files the same route takes a multipart form (http-api.md, "Appeal files (S8)").
export function fileAppeal(id: string, reason: string, files: File[]) {
  let body: FormData | { reason: string } = { reason }
  if (files.length) {
    body = new FormData()
    body.set('reason', reason)
    for (const file of files) body.append('files', file)
  }
  return request<OwnApplication>(`/api/me/applications/${id}/appeals`, { method: 'POST', body })
}

// The student's own profile files (specs/012-s2-account-administration/contracts/http-api.md, N-12).
export function useDocuments() {
  return useQuery({
    queryKey: applicationKeys.documents,
    queryFn: () => request<EvidenceFile[]>('/api/me/profile/evidence-files'),
  })
}

export function uploadDocument(slot: string, file: File) {
  const body = new FormData()
  body.set('slot', slot)
  body.set('file', file)
  return request<EvidenceFile>('/api/me/profile/evidence-files', { method: 'POST', body })
}

export const removeDocument = (slot: string) => request<void>(`/api/me/profile/evidence-files/${slot}/remove`, { method: 'POST' })

export const downloadDocument = (fileId: string) => requestFile(`/api/me/profile/evidence-files/${fileId}/content`)

// Staff routes

export function useIntakes(page: number, size = 20) {
  return useQuery({
    queryKey: [...applicationKeys.staffIntakes, 'list', page, size],
    queryFn: () => request<Page<Intake>>('/api/intakes', { query: { page, size } }),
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

export function useApplications(filter: { intakeId?: string; status?: ApplicationStatus }, page: number) {
  return useQuery({
    queryKey: [...applicationKeys.review, 'list', filter, page],
    queryFn: () => request<Page<ApplicationSummary>>('/api/applications', { query: { ...filter, page, size: 20 } }),
  })
}

export function useStaffApplication(id: string) {
  return useQuery({
    queryKey: [...applicationKeys.review, 'one', id],
    queryFn: () => request<StaffApplication>(`/api/applications/${id}`),
  })
}

// The student's files the next decision may use. Always read again: a file may be replaced meanwhile.
export function useApplicationEvidence(id: string, enabled: boolean) {
  return useQuery({
    queryKey: [...applicationKeys.review, 'evidence', id],
    queryFn: () => request<EvidenceFile[]>(`/api/applications/${id}/evidence`),
    enabled,
    staleTime: 0,
  })
}

export const downloadEvidence = (id: string, fileId: string) => requestFile(`/api/applications/${id}/evidence/${fileId}`)

export interface Points {
  disabilityPoint: number
  hardshipPoint: number
}

export interface Decision extends Points {
  evidenceRefs: EvidenceRef[]
}

export const approveApplication = (id: string, body: Decision & { revision: number }) =>
  request<StaffApplication>(`/api/applications/${id}/approve`, { method: 'POST', body })

export const rejectApplication = (id: string, body: { revision: number; reason: string }) =>
  request<StaffApplication>(`/api/applications/${id}/reject`, { method: 'POST', body })

export function useAppeals(status: AppealStatus | undefined, page: number) {
  return useQuery({
    queryKey: [...applicationKeys.review, 'appeals', status, page],
    queryFn: () => request<Page<Appeal>>('/api/appeals', { query: { status, page, size: 20 } }),
  })
}

export function useAppealFiles(id: string) {
  return useQuery({
    queryKey: [...applicationKeys.review, 'appeal-files', id],
    queryFn: () => request<AppealFile[]>(`/api/appeals/${id}/files`),
  })
}

export const downloadAppealFile = (id: string, fileId: string) => requestFile(`/api/appeals/${id}/files/${fileId}`)

export const upholdAppeal = (id: string, body: Decision & { decisionNote: string | null }) =>
  request<Appeal>(`/api/appeals/${id}/uphold`, { method: 'POST', body })

export const dismissAppeal = (id: string, body: { decisionNote: string }) =>
  request<Appeal>(`/api/appeals/${id}/dismiss`, { method: 'POST', body })
