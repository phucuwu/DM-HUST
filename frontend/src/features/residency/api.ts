import { useQuery } from '@tanstack/react-query'
import { request } from '../../api/client'
import type { AssignmentDetail, AssignmentStatus, CancellationRequestStatus, CandidatePage, Clearance, ClearanceReviewItem, ClearanceStatus, OverstayConflict, OwnCancellationRequest, OwnRoomAssignment, Page, ResidencyEvent, Room, RoomAssignment, RoomStatus, StaffCancellationRequest } from '../../api/types'

// Routes S-1 to S-4 and T-1 to T-19 of specs/014-s2-allocation-residency/contracts (FROZEN).

export const residencyKeys = {
  mine: ['residency', 'mine'] as const,
  // Everything staff read changes together after a command (plan.md, decision 6).
  staff: ['residency', 'staff'] as const,
}

// Student

export function useMyAssignments(page: number) {
  return useQuery({
    queryKey: [...residencyKeys.mine, 'list', page],
    queryFn: () => request<Page<OwnRoomAssignment>>('/api/me/room-assignments', { query: { page, size: 20 } }),
  })
}

export function useMyAssignment(id: string) {
  return useQuery({
    queryKey: [...residencyKeys.mine, 'one', id],
    queryFn: () => request<OwnRoomAssignment>(`/api/me/room-assignments/${id}`),
  })
}

export const askToCancel = (assignmentId: string, reason: string) =>
  request<OwnCancellationRequest>(`/api/me/room-assignments/${assignmentId}/cancellation-requests`, { method: 'POST', body: { reason } })

export const withdrawRequest = (requestId: string) =>
  request<OwnCancellationRequest>(`/api/me/cancellation-requests/${requestId}/withdraw`, { method: 'POST' })

// Allocation

const byFloorAndNumber = (a: Room, b: Room) =>
  a.floor.localeCompare(b.floor, undefined, { numeric: true }) || a.roomNumber.localeCompare(b.roomNumber, undefined, { numeric: true })

// All rooms of a building, read in pages of 100.
export function useBuildingRooms(buildingId: string, status?: RoomStatus) {
  return useQuery({
    queryKey: [...residencyKeys.staff, 'rooms', buildingId, status],
    queryFn: async () => {
      const rooms: Room[] = []
      for (let page = 0, total = 1; page < total; page++) {
        const part = await request<Page<Room>>('/api/rooms', { query: { buildingId, status, page, size: 100 } })
        rooms.push(...part.items)
        total = part.totalPages
      }
      return rooms.sort(byFloorAndNumber)
    },
    enabled: buildingId !== '',
  })
}

export function useCandidates(roomId: string, page: number) {
  return useQuery({
    queryKey: [...residencyKeys.staff, 'candidates', roomId, page],
    queryFn: () => request<CandidatePage>('/api/allocation-candidates', { query: { roomId, page, size: 20 } }),
    enabled: roomId !== '',
  })
}

export const allocateRoom = (body: { roomId: string; applicationId: string; applicationRevision: number }) =>
  request<RoomAssignment>('/api/room-assignments', { method: 'POST', body })

// Assignments

export interface AssignmentFilter {
  buildingId?: string
  roomId?: string
  status?: AssignmentStatus
  studentAccountId?: string
  sort?: string
}

export function useAssignments(filter: AssignmentFilter, page: number, size = 20) {
  return useQuery({
    queryKey: [...residencyKeys.staff, 'list', filter, page, size],
    queryFn: () => request<Page<RoomAssignment>>('/api/room-assignments', { query: { ...filter, page, size } }),
  })
}

export function useAssignment(id: string) {
  return useQuery({
    queryKey: [...residencyKeys.staff, 'one', id],
    queryFn: () => request<AssignmentDetail>(`/api/room-assignments/${id}`),
  })
}

export const checkIn = (id: string, body: { effectiveAt?: string }) =>
  request<{ assignment: RoomAssignment; alreadyCompleted: boolean }>(`/api/room-assignments/${id}/check-in`, { method: 'POST', body })

export const checkOut = (id: string, body: { effectiveAt?: string; reason?: string }) =>
  request<{ assignment: RoomAssignment; clearance: Pick<Clearance, 'id' | 'stayId' | 'status' | 'openedAt'> }>(`/api/room-assignments/${id}/checkout`, { method: 'POST', body })

export const cancelAssignment = (id: string, body: { reason: string; effectiveAt?: string }) =>
  request<RoomAssignment>(`/api/room-assignments/${id}/cancel`, { method: 'POST', body })

export const transferResident = (id: string, body: { targetRoomId: string; effectiveAt?: string; reason: string; revisedExpectedEndDate?: string }) =>
  request<{ closed: RoomAssignment; created: RoomAssignment }>(`/api/room-assignments/${id}/transfer`, { method: 'POST', body })

export const correctEvent = (eventId: string, body: { correctedEffectiveAt: string; reason: string }) =>
  request<ResidencyEvent>(`/api/residency-events/${eventId}/corrections`, { method: 'POST', body })

export const reverseEvent = (eventId: string, body: { reason: string }) =>
  request<ResidencyEvent>(`/api/residency-events/${eventId}/reversal`, { method: 'POST', body })

// Cancellation requests

export function useCancellationRequests(status: CancellationRequestStatus | undefined, page: number) {
  return useQuery({
    queryKey: [...residencyKeys.staff, 'requests', status, page],
    queryFn: () => request<Page<StaffCancellationRequest>>('/api/cancellation-requests', { query: { status, page, size: 20 } }),
  })
}

export const decideRequest = (requestId: string, decision: 'approve' | 'reject', reason: string | null) =>
  request<StaffCancellationRequest>(`/api/cancellation-requests/${requestId}/${decision}`, { method: 'POST', body: reason ? { reason } : {} })

// Work lists and clearances

export function useReviewList(path: 'no-show-review' | 'enrollment-review', page: number) {
  return useQuery({
    queryKey: [...residencyKeys.staff, path, page],
    queryFn: () => request<Page<RoomAssignment>>(`/api/${path}`, { query: { page, size: 20 } }),
  })
}

export function useOverstays(page: number) {
  return useQuery({
    queryKey: [...residencyKeys.staff, 'overstays', page],
    queryFn: () => request<Page<OverstayConflict>>('/api/overstay-conflicts', { query: { page, size: 20 } }),
  })
}

export function useClearances(status: ClearanceStatus | undefined, page: number) {
  return useQuery({
    queryKey: [...residencyKeys.staff, 'clearances', status, page],
    queryFn: () => request<Page<Clearance>>('/api/clearances', { query: { status, page, size: 20 } }),
  })
}

export function useReviewItems(page: number) {
  return useQuery({
    queryKey: [...residencyKeys.staff, 'review-items', page],
    queryFn: () => request<Page<ClearanceReviewItem>>('/api/clearance-review-items', { query: { page, size: 20 } }),
  })
}

export const resolveReviewItem = (id: string, note: string | null) =>
  request<ClearanceReviewItem>(`/api/clearance-review-items/${id}/resolve`, { method: 'POST', body: note ? { note } : {} })
