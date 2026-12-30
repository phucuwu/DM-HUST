import { useState } from 'react'
import { useSearchParams } from 'react-router'
import { ErrorCode } from '../../api/errors'
import type { BlockingCategory, OwnRoomAssignment, ResidencyEvent, RoomLabel } from '../../api/types'
import { formatDate, fromLocalInput, toLocalInput } from '../../shared/format'
import { messageFor, pages, residency } from '../../shared/messages'

export const assignmentTone = {
  ALLOCATED: 'warning',
  CHECKED_IN: 'success',
  CHECKED_OUT: 'muted',
  CANCELLED: 'danger',
  REVERSED: 'muted',
} as const

export const requestTone = { PENDING: 'warning', WITHDRAWN: 'muted', APPROVED: 'success', REJECTED: 'danger' } as const

export const clearanceTone = { PENDING: 'warning', FINAL: 'success', VOID: 'muted' } as const

// Reasons and notes of this feature (contract); other pages keep 500.
export const REASON_MAX = 1000

// Client-side: a command was sent and no answer came back, so it may have been recorded.
export const LOST = 'ANSWER_LOST'

export function refusalText(code: string): string {
  if (code === LOST) return residency.lost
  return code === ErrorCode.NOT_FOUND ? residency.gone : messageFor(code)
}

export const roomText = (r: RoomLabel) => residency.room(r.buildingCode, r.floor, r.roomNumber)

export const stayDates = (a: { startDate: string; expectedEndDate: string | null }) =>
  residency.dates(formatDate(a.startDate), a.expectedEndDate ? formatDate(a.expectedEndDate) : residency.noEndDate)

export const blockingText = (categories: BlockingCategory[] | null) =>
  categories === null ? residency.clearances.noResult : categories.map((c) => residency.blocking[c]).join(', ') || residency.clearances.nothingBlocks

const TIMED: ResidencyEvent['type'][] = ['CHECKED_IN', 'TRANSFERRED_OUT', 'TRANSFERRED_IN', 'CONTINUED_OUT', 'CONTINUED_IN', 'CHECKED_OUT']
export const movesTwoRooms = (e: ResidencyEvent) => /^(TRANSFERRED|CONTINUED)_/.test(e.type)
export const isReversed = (e: ResidencyEvent, all: ResidencyEvent[]) => all.some((x) => x.type === 'REVERSED' && x.targetEventId === e.id)
export const canCorrect = (e: ResidencyEvent, all: ResidencyEvent[]) => TIMED.includes(e.type) && !isReversed(e, all)
export const canReverse = (e: ResidencyEvent, all: ResidencyEvent[]) => canCorrect(e, all) || (e.type === 'CANCELLED' && !isReversed(e, all))

// The room shown first: where the student lives, otherwise the next one (plan.md, decision 10).
export function currentOf(items: OwnRoomAssignment[]): OwnRoomAssignment | undefined {
  const upcoming = items.filter((a) => a.status === 'ALLOCATED' && a.upcoming).sort((a, b) => a.startDate.localeCompare(b.startDate))
  return items.find((a) => a.status === 'CHECKED_IN') ?? upcoming[0]
}

// The page number in the address, next to the filters.
export function usePageParam(): [number, (page: number) => void] {
  const [params, setParams] = useSearchParams()
  const asked = Number(params.get('page'))
  const setPage = (page: number) => {
    const next = new URLSearchParams(params)
    if (page > 0) next.set('page', String(page))
    else next.delete('page')
    setParams(next)
  }
  return [Number.isSafeInteger(asked) && asked > 0 ? asked : 0, setPage]
}

export interface EffectiveTime {
  other: boolean
  local: string
  error: string | null
  set: (other: boolean, local?: string) => void
  // False, with an error at the field, when another time is chosen but not entered.
  check: () => boolean
  // Undefined means now, which the backend takes when nothing is sent.
  value: () => string | undefined
}

export function useEffectiveTime(): EffectiveTime {
  const [other, setOther] = useState(false)
  const [local, setLocal] = useState('')
  const [error, setError] = useState<string | null>(null)
  return {
    other,
    local,
    error,
    set: (isOther, value) => {
      setError(null)
      setOther(isOther)
      setLocal(value ?? toLocalInput(new Date().toISOString()))
    },
    check: () => {
      const complete = !other || local !== ''
      setError(complete ? null : pages.common.required)
      return complete
    },
    value: () => (other ? fromLocalInput(local) : undefined),
  }
}
