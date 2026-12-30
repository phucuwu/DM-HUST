import { useQuery } from '@tanstack/react-query'
import { request } from '../../api/client'
import type { Building, Page, StaffBuildingAccess, StaffBuildingChange } from '../../api/types'
import { housingKeys } from '../housing/api'

export const accessKey = ['staff-building-access'] as const

export interface AccessFilters {
  fullName: string
  email: string
  status: string
  building: string
}

export function useBuildingAccess(filters: AccessFilters, page: number) {
  return useQuery({
    queryKey: [...accessKey, filters, page],
    queryFn: () =>
      request<Page<StaffBuildingAccess>>('/api/staff-building-access', {
        query: {
          fullName: filters.fullName || undefined,
          email: filters.email || undefined,
          status: filters.status || undefined,
          building: filters.building || undefined,
          page,
          size: 20,
        },
      }),
  })
}

// Every building, for the filter and the dialog.
export function useAllBuildings() {
  return useQuery({
    queryKey: [...housingKeys.buildings, 'all'],
    queryFn: async () => {
      const all: Building[] = []
      for (let page = 0; ; page += 1) {
        const found = await request<Page<Building>>('/api/buildings', { query: { page, size: 100 } })
        all.push(...found.items)
        if (page + 1 >= found.totalPages) return all.sort((a, b) => a.code.localeCompare(b.code))
      }
    },
  })
}

export const changeBuildings = (accountId: string, body: { add: string[]; remove: string[]; reason: string }) =>
  request<StaffBuildingChange>(`/api/staff-building-access/${accountId}`, { method: 'PUT', body })
