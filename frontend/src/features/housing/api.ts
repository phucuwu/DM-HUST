import { useQuery } from '@tanstack/react-query'
import { request } from '../../api/client'
import type { Building, CapacityHistoryEntry, OccupancySnapshot, Page, RentHistoryEntry, Room, RoomHistory, RentChanges, RoomStatus, RoomType, RoomTypeChanges } from '../../api/types'

// Directory reads and housing mutations (housing-api.md, AGREED; S1-F09).

export interface ListQuery {
  page: number
  status?: string
}

export const housingKeys = {
  buildings: ['housing', 'buildings'] as const,
  roomTypes: ['housing', 'room-types'] as const,
  rooms: ['housing', 'rooms'] as const,
}

export function useBuildings(q: ListQuery & { size?: number }) {
  return useQuery({
    queryKey: [...housingKeys.buildings, q],
    queryFn: () => request<Page<Building>>('/api/buildings', { query: { page: q.page, size: q.size ?? 20, status: q.status } }),
  })
}

export function useBuilding(id: string) {
  return useQuery({ queryKey: [...housingKeys.buildings, 'one', id], queryFn: () => request<Building>(`/api/buildings/${id}`) })
}

export function useRoomTypes(q: ListQuery & { size?: number }, enabled = true) {
  return useQuery({
    queryKey: [...housingKeys.roomTypes, q],
    queryFn: () => request<Page<RoomType>>('/api/room-types', { query: { page: q.page, size: q.size ?? 20, status: q.status } }),
    enabled,
  })
}

export function useRoomType(id: string) {
  return useQuery({ queryKey: [...housingKeys.roomTypes, 'one', id], queryFn: () => request<RoomType>(`/api/room-types/${id}`) })
}

export function useRooms(q: ListQuery & { buildingId?: string; floor?: string }) {
  return useQuery({
    queryKey: [...housingKeys.rooms, q],
    queryFn: ({ signal }) =>
      request<Page<Room>>('/api/rooms', {
        signal,
        query: { page: q.page, size: 20, status: q.status, buildingId: q.buildingId, floor: q.floor },
      }),
  })
}

export const roomKey = (id: string) => [...housingKeys.rooms, 'one', id] as const

export function useRoom(id: string) {
  return useQuery({ queryKey: roomKey(id), queryFn: () => request<Room>(`/api/rooms/${id}`) })
}

export function useOccupancyReport(building?: string, roomStatus?: string) {
  return useQuery({
    queryKey: ['occupancy', building ?? '', roomStatus ?? ''],
    queryFn: () => request<OccupancySnapshot>('/api/occupancy', { query: { building, roomStatus } }),
  })
}

export const createBuilding = (body: { code: string; address: string; floorCount: number }) =>
  request<Building>('/api/buildings', { method: 'POST', body })
export const updateBuilding = (id: string, body: { version: number; code?: string; address?: string; floorCount?: number }) =>
  request<Building>(`/api/buildings/${id}`, { method: 'PATCH', body })
export const setBuildingActive = (id: string, active: boolean) =>
  request<Building>(`/api/buildings/${id}/${active ? 'reactivate' : 'deactivate'}`, { method: 'POST' })
export const deleteBuilding = (id: string) => request<void>(`/api/buildings/${id}`, { method: 'DELETE' })

export const createRoomType = (body: { name: string; description: string | null; bedCapacity: number; monthlyRent: number }) =>
  request<RoomType>('/api/room-types', { method: 'POST', body })
export const updateRoomType = (id: string, body: { version: number; name?: string; description?: string | null }) =>
  request<RoomType>(`/api/room-types/${id}`, { method: 'PATCH', body })
export const reviseCapacity = (id: string, bedCapacity: number) =>
  request<RoomType>(`/api/room-types/${id}/capacity-versions`, { method: 'POST', body: { bedCapacity } })
export const setRoomTypeActive = (id: string, active: boolean) =>
  request<RoomType>(`/api/room-types/${id}/${active ? 'reactivate' : 'deactivate'}`, { method: 'POST' })

export const createRoom = (body: { buildingId: string; floor: string; roomNumber: string; roomTypeId: string }) =>
  request<Room>('/api/rooms', { method: 'POST', body })
export const renameRoom = (id: string, version: number, roomNumber: string) =>
  request<Room>(`/api/rooms/${id}`, { method: 'PATCH', body: { version, roomNumber } })
export const changeRoomStatus = (id: string, status: RoomStatus) =>
  request<Room>(`/api/rooms/${id}/status`, { method: 'POST', body: { status } })

// Scheduled rent and room-type changes (scheduled-changes.md). Both writes answer the new view.
export const rentChangesKey = (id: string) => ['housing', 'rent-changes', id] as const
export const typeChangesKey = (id: string) => ['housing', 'type-changes', id] as const

export function useRentChanges(id: string) {
  return useQuery({ queryKey: rentChangesKey(id), queryFn: () => request<RentChanges>(`/api/room-types/${id}/rent-changes`) })
}

export function useTypeChanges(id: string) {
  return useQuery({ queryKey: typeChangesKey(id), queryFn: () => request<RoomTypeChanges>(`/api/rooms/${id}/type-changes`) })
}

export const scheduleRent = (id: string, monthlyRent: number, effectiveFrom: string) =>
  request<RentChanges>(`/api/room-types/${id}/rent-changes`, { method: 'POST', body: { monthlyRent, effectiveFrom } })
export const scheduleType = (id: string, roomTypeId: string, effectiveFrom: string) =>
  request<RoomTypeChanges>(`/api/rooms/${id}/type-changes`, { method: 'POST', body: { roomTypeId, effectiveFrom } })

// Room history (S1-F10). `building` is sent only when chosen: a blank value gives 400.
// `gcTime: 0` drops the entries as soon as the page is left (spec edge case: no copy kept).
export function useRoomHistory(kind: 'rent' | 'capacity', building?: string) {
  return useQuery({
    queryKey: ['room-history', kind, building ?? ''],
    gcTime: 0,
    queryFn: ({ signal }) =>
      request<RoomHistory<RentHistoryEntry | CapacityHistoryEntry>>(`/api/occupancy/${kind}-history`, { signal, query: { building } }),
  })
}
