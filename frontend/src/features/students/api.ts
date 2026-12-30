import { useQuery } from '@tanstack/react-query'
import { request } from '../../api/client'
import type { AccountStateChange, Page, ProfileCorrection, StudentProfileView, TemporaryPassword } from '../../api/types'

export interface SearchParams {
  studentId?: string
  name?: string
  email?: string
  enrollmentStatus?: string
  gender?: string
  profileStatus?: string
  accountStatus?: string
  sort?: string
  page: number
}

export function useStudentSearch(params: SearchParams) {
  return useQuery({
    queryKey: ['students', params],
    queryFn: () =>
      request<Page<StudentProfileView>>('/api/students', {
        query: { ...params, size: 20 },
      }),
  })
}

export const studentKey = (accountId: string) => ['students', 'one', accountId] as const

export function useStudent(accountId: string) {
  return useQuery({
    queryKey: studentKey(accountId),
    queryFn: () => request<StudentProfileView>(`/api/students/${accountId}`),
  })
}

export function correctStudent(accountId: string, body: ProfileCorrection) {
  return request<StudentProfileView>(`/api/students/${accountId}`, { method: 'PATCH', body })
}

export function setAccountActive(accountId: string, active: boolean, reason: string) {
  return request<AccountStateChange>(`/api/accounts/${accountId}/${active ? 'reactivate' : 'deactivate'}`, {
    method: 'POST',
    body: { reason },
  })
}

export function resetPassword(accountId: string, reason: string) {
  return request<TemporaryPassword>(`/api/accounts/${accountId}/password-reset`, { method: 'POST', body: { reason } })
}
