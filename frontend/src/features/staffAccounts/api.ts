import { useQuery } from '@tanstack/react-query'
import { request } from '../../api/client'
import type { CreatedStaffAccount, Page, StaffAccount, StaffRole, StaffRolesChange } from '../../api/types'
import { ROLES } from '../../api/types'
import { roleLabel } from '../../shared/messages'

export const staffKey = ['staff-accounts'] as const

export interface StaffFilters {
  fullName: string
  email: string
  role: string
  status: string
}

export function useStaffAccounts(filters: StaffFilters, page: number) {
  return useQuery({
    queryKey: [...staffKey, filters, page],
    queryFn: () =>
      request<Page<StaffAccount>>('/api/staff-accounts', {
        query: {
          fullName: filters.fullName || undefined,
          email: filters.email || undefined,
          role: filters.role || undefined,
          status: filters.status || undefined,
          page,
          size: 20,
        },
      }),
  })
}

export const createStaffAccount = (body: { fullName: string; email: string; roles: StaffRole[] }) =>
  request<CreatedStaffAccount>('/api/staff-accounts', { method: 'POST', body })

export const changeStaffRoles = (accountId: string, roles: StaffRole[], reason: string) =>
  request<StaffRolesChange>(`/api/staff-accounts/${accountId}/roles`, { method: 'PUT', body: { roles, reason } })

export const STAFF_ROLE_CODES = ROLES.filter((role): role is StaffRole => role !== 'STUDENT')

export const staffRoleOptions = () => Object.fromEntries(STAFF_ROLE_CODES.map((role) => [role, roleLabel[role]]))

export const rolesText = (roles: StaffRole[]) => roles.map((role) => roleLabel[role]).join(', ')
