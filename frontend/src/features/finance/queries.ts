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

export function useMeter(meterId: string) {
  return useQuery({ queryKey: [...financeKeys.all, 'meter', meterId], queryFn: () => finance<Meter>(`/meters/${meterId}`) })
}

// Few enough to leave most of the backend's database connections to other users.
const METER_READERS = 3

// A meter is only ever added: no route changes or removes one. So a list that has as many different
// meters as the backend counts is complete, and `known` needs one page to check instead of all.
async function readAllMeters(signal: AbortSignal, known: Meter[] = []): Promise<Meter[]> {
  const read = (page: number) => finance<Page<Meter>>('/meters', { query: { page, size: 100 }, signal })
  const first = await read(0)
  if (known.length > 0 && new Set(known.map((m) => m.id)).size === first.totalElements) return known
  const pages = [first]
  let next = 1
  let steady = true
  const reader = async () => {
    while (steady && next < first.totalPages) {
      const page = next++
      pages[page] = await read(page)
      if (pages[page].totalElements !== first.totalElements) steady = false
    }
  }
  try {
    await Promise.all(Array.from({ length: METER_READERS }, reader))
  } catch (cause) {
    // One failed page fails the read; the other readers take no further page.
    next = first.totalPages
    throw cause
  }
  if (steady) return pages.flatMap((p) => p.items)

  // A meter was added meanwhile and moved others to a later page. Pages read out of order could
  // miss one of those, so read again in order.
  const meters: Meter[] = []
  for (let page = 0, total = 1; page < total; page++) {
    const part = await read(page)
    meters.push(...part.items)
    total = part.totalPages
  }
  return meters
}

// All meters, for choosing one and for showing identifiers.
export function useAllMeters() {
  return useQuery({
    queryKey: [...financeKeys.all, 'allMeters'],
    queryFn: ({ signal, client, queryKey }) => readAllMeters(signal, client.getQueryData<Meter[]>(queryKey)),
  })
}
