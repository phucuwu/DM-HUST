import { useQueries, useQuery } from '@tanstack/react-query'
import { request } from '../../api/client'
import type { Meter, Page, Room, StudentProfileView } from '../../api/types'
import { finance as t } from '../../shared/messages'
import { studentKey } from '../students/api'
import { finance, financeKeys } from './api'

// Finance answers carry ids; these read the words for them.

export function useRoomText(roomId: string): string {
  const room = useQuery({ queryKey: ['rooms', 'one', roomId], queryFn: () => request<Room>(`/api/rooms/${roomId}`) })
  return room.data ? t.room(room.data.buildingCode, room.data.roomNumber) : '…'
}

export function useStudents(ids: string[]) {
  const results = useQueries({
    queries: ids.map((id) => ({ queryKey: studentKey(id), queryFn: () => request<StudentProfileView>(`/api/students/${id}`) })),
  })
  return new Map(ids.map((id, i) => [id, results[i].data]))
}

// A number is a student number, anything else a name.
export function useStudentLookup(search: string, page: number, size: number, enabled = true) {
  const query = /^\d+$/.test(search) ? { studentId: search } : { name: search || undefined }
  return useQuery({
    queryKey: ['students', 'lookup', search, page, size],
    queryFn: () => request<Page<StudentProfileView>>('/api/students', { query: { ...query, page, size } }),
    enabled,
  })
}

// All meters, for choosing one and for showing identifiers.
export function useAllMeters() {
  return useQuery({
    queryKey: [...financeKeys.all, 'allMeters'],
    queryFn: async () => {
      const meters: Meter[] = []
      for (let page = 0, total = 1; page < total; page++) {
        const part = await finance<Page<Meter>>('/meters', { query: { page, size: 100 } })
        meters.push(...part.items)
        total = part.totalPages
      }
      return meters
    },
  })
}
