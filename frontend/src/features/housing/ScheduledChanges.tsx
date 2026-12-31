import { useQueryClient } from '@tanstack/react-query'
import { useState, type FormEvent, type ReactNode } from 'react'
import { ErrorCode, isApiError } from '../../api/errors'
import type { Room, RoomType, ScheduleStatus } from '../../api/types'
import { formatDate } from '../../shared/format'
import { housing, housingErrorText, pages } from '../../shared/messages'
import { ConfirmDialog } from '../../shared/ui/Dialog'
import { SelectField, StatusBadge } from '../../shared/ui/fields'
import { Notice, TextInput } from '../../shared/ui/form'
import { rentChangesKey, scheduleRent, scheduleType, typeChangesKey, useRentChanges, useRoomTypes, useTypeChanges } from './api'
import { actionError, isWhole, primary, rent } from './helpers'
import { DetailState } from './shared'

const TONE = { PAST: 'muted', CURRENT: 'success', PENDING: 'warning' } as const

interface Entry {
  value: string
  effectiveFrom: string
  status: ScheduleStatus
}

interface PanelProps {
  title: string
  entries: Entry[]
  next: { effectiveFrom: string | null; billedMonth: string | null }
  // Why no change can be scheduled at all, beside a pending one.
  blocked?: string
  confirmTitle: string
  // The chosen value as text, or null after the field shows its own error.
  chosen: () => string | null
  save: (effectiveFrom: string) => Promise<void>
  onDone: () => void
  children: ReactNode
}

// The dates of a value and the form that schedules the next one. A change is final, so the manager
// confirms the value and the date that the server gave; a refused date is read again.
function SchedulePanel({ title, entries, next, blocked, confirmTitle, chosen, save, onDone, children }: PanelProps) {
  const [confirming, setConfirming] = useState<string | null>(null)
  const [busy, setBusy] = useState(false)
  const [problem, setProblem] = useState<string | null>(null)
  const text = housing.schedule
  const from = next.effectiveFrom

  const submit = (event: FormEvent) => {
    event.preventDefault()
    setProblem(null)
    setConfirming(chosen())
  }

  const run = async () => {
    if (busy || !from) return
    setBusy(true)
    try {
      await save(from)
      onDone()
    } catch (cause) {
      const err = actionError(cause)
      // Allocation uses the same code for dates without a free place.
      const full = isApiError(cause) && cause.code === ErrorCode.ROOM_CAPACITY_EXCEEDED
      setProblem(full ? text.tooFewBeds : (err.notice ?? Object.values(err.fields)[0] ?? pages.common.loadFailed))
    } finally {
      setBusy(false)
      setConfirming(null)
    }
  }

  return (
    <section aria-label={title} className="grid gap-4 rounded-xl border border-border-strong bg-surface p-5">
      <div>
        <h2 className="text-sm font-medium">{text.history}</h2>
        <ul className="mt-2 divide-y divide-border-strong">
          {entries.map((e) => (
            <li key={e.effectiveFrom} className="flex flex-wrap items-center gap-x-4 gap-y-1 py-2 text-sm">
              <span className="flex-1 text-muted sm:w-24 sm:flex-none">{formatDate(e.effectiveFrom)}</span>
              <span className="order-last w-full break-words sm:order-none sm:w-auto sm:min-w-0 sm:flex-1">{e.value}</span>
              <StatusBadge tone={TONE[e.status]}>{text.status[e.status]}</StatusBadge>
            </li>
          ))}
        </ul>
      </div>
      {problem && <Notice tone="danger">{problem}</Notice>}
      {!from || blocked ? (
        <p className="text-sm text-muted">{from ? blocked : text.pending}</p>
      ) : (
        <form noValidate onSubmit={submit} className="grid gap-3">
          {children}
          <p className="text-sm">
            {text.startsOn(formatDate(from))} {next.billedMonth && text.billed(next.billedMonth)}
          </p>
          <p className="text-xs text-muted">{text.final}</p>
          <button type="submit" className={`${primary} w-fit`}>
            {text.submit}
          </button>
        </form>
      )}
      {confirming && from && (
        <ConfirmDialog
          title={confirmTitle}
          detail={text.confirmDetail(entries.find((e) => e.status === 'CURRENT')?.value ?? '', confirming, formatDate(from))}
          confirmLabel={text.submit}
          busy={busy}
          onConfirm={() => void run()}
          onClose={() => !busy && setConfirming(null)}
        />
      )}
    </section>
  )
}

// AC-S1-F09-003-05.
export function RentChangePanel({ roomType, onDone }: { roomType: RoomType; onDone: (message: string) => void }) {
  const client = useQueryClient()
  const changes = useRentChanges(roomType.id)
  const [value, setValue] = useState('')
  const [error, setError] = useState<string | null>(null)
  const queryKey = rentChangesKey(roomType.id)

  return (
    <DetailState query={changes}>
      {() => {
        const data = changes.data!
        const current = data.entries.find((e) => e.status === 'CURRENT')?.monthlyRent
        return (
          <SchedulePanel
            title={housing.schedule.rent}
            entries={data.entries.map((e) => ({ ...e, value: rent(e.monthlyRent)! }))}
            next={{ effectiveFrom: data.nextEffectiveFrom, billedMonth: data.latestBilledMonth }}
            blocked={roomType.status === 'INACTIVE' ? housingErrorText.ROOM_TYPE_INACTIVE : undefined}
            confirmTitle={housing.schedule.confirmRent}
            chosen={() => {
              const problem = !isWhole(value) ? housing.positiveWhole : Number(value) === current ? housing.noChange : null
              setError(problem)
              return problem ? null : rent(Number(value))
            }}
            save={async (effectiveFrom) => {
              try {
                client.setQueryData(queryKey, await scheduleRent(roomType.id, Number(value), effectiveFrom))
              } catch (cause) {
                await client.invalidateQueries({ queryKey })
                throw cause
              }
            }}
            onDone={() => onDone(housing.schedule.done)}
          >
            <TextInput label={housing.schedule.newRent} inputMode="numeric" value={value} error={error} onChange={(e) => setValue(e.target.value)} />
          </SchedulePanel>
        )
      }}
    </DetailState>
  )
}

// AC-S1-F09-004-05.
export function TypeChangePanel({ room, onDone }: { room: Room; onDone: (message: string) => void }) {
  const client = useQueryClient()
  const changes = useTypeChanges(room.id)
  const types = useRoomTypes({ page: 0, size: 100, status: 'ACTIVE' })
  const [value, setValue] = useState('')
  const [error, setError] = useState<string | null>(null)
  const queryKey = typeChangesKey(room.id)
  const label = (name: string, beds: number) => `${name} (${housing.schedule.beds(beds)})`

  return (
    <DetailState query={changes}>
      {() => {
        const data = changes.data!
        const offered = (types.data?.items ?? []).filter((t) => t.id !== room.roomTypeId)
        const target = offered.find((t) => t.id === value)
        return (
          <SchedulePanel
            title={housing.schedule.type}
            entries={data.entries.map((e) => ({ ...e, value: label(e.roomTypeName, e.bedCapacity) }))}
            next={{ effectiveFrom: data.nextEffectiveFrom, billedMonth: data.latestBilledMonth }}
            confirmTitle={housing.schedule.confirmType}
            chosen={() => {
              const problem = !target
                ? pages.common.required
                : (data.reservedBeds ?? 0) > target.bedCapacity
                  ? housing.schedule.tooFewBeds
                  : null
              setError(problem)
              return problem ? null : label(target!.name, target!.bedCapacity)
            }}
            save={async (effectiveFrom) => {
              try {
                client.setQueryData(queryKey, await scheduleType(room.id, value, effectiveFrom))
              } catch (cause) {
                await client.invalidateQueries({ queryKey })
                throw cause
              }
            }}
            onDone={() => onDone(housing.schedule.done)}
          >
            <SelectField
              label={housing.schedule.newType}
              options={Object.fromEntries(
                offered.map((t) => [t.id, [label(t.name, t.bedCapacity), rent(t.monthlyRent)].filter(Boolean).join(' · ')]),
              )}
              value={value}
              error={error}
              onChange={(e) => setValue(e.target.value)}
            />
            {data.reservedBeds !== null && <p className="text-sm">{housing.schedule.reserved(data.reservedBeds)}</p>}
          </SchedulePanel>
        )
      }}
    </DetailState>
  )
}
