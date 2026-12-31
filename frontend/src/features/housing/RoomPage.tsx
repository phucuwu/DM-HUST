import { DoorOpen } from 'lucide-react'
import { useQueryClient } from '@tanstack/react-query'
import { useState, type FormEvent } from 'react'
import { useParams } from 'react-router'
import type { Room, RoomStatus } from '../../api/types'
import { housing, pages, roomStatusLabel } from '../../shared/messages'
import { Field } from '../../shared/ui/Field'
import { SelectField, StatusBadge } from '../../shared/ui/fields'
import { Notice, TextInput } from '../../shared/ui/form'
import { HOUSING_WRITER, paths } from '../auth/permissions'
import { meQueryKey, PASSWORD_GATE, type MeResult } from '../auth/api'
import { useCurrentUser } from '../auth/useAuth'
import { changeRoomStatus, housingKeys, renameRoom, roomKey, useRoom } from './api'
import { actionError, button, primary, rent, roomTone } from './helpers'
import { TypeChangePanel } from './ScheduledChanges'
import { BackLink, DetailState } from './shared'
import { PageTitle } from '../../shared/ui/PageTitle'

type Done = (tone: 'success' | 'danger', message: string) => void

function useRoomSave(room: Room, onDone: Done) {
  const client = useQueryClient()
  const user = useCurrentUser()

  return async (write: Promise<Room>, message: string) => {
    const queryKey = roomKey(room.id)
    const detail = client.getQueryCache().find({ queryKey })
    const session = client.getQueryCache().find({ queryKey: meQueryKey })
    // Sign-out clears the query cache, even when the same account signs back in.
    const current = () => {
      const me = client.getQueryData<MeResult>(meQueryKey)
      return me && me !== PASSWORD_GATE && me.accountId === user.accountId &&
        client.getQueryCache().find({ queryKey: meQueryKey }) === session
    }
    let saved: Room
    try {
      saved = await write
    } catch (cause) {
      if (!current()) return
      const err = actionError(cause)
      if (err.conflict) {
        await client.invalidateQueries({ queryKey: housingKeys.rooms })
        if (current()) onDone('danger', err.notice!)
        return
      }
      throw cause
    }
    if (!current()) return

    const cached = client.getQueryData<Room>(queryKey)
    if (
      cached && cached.id === room.id && saved.id === room.id &&
      detail === client.getQueryCache().find({ queryKey }) &&
      cached.version <= saved.version
    ) {
      // Only the read endpoint filters rent by permission.
      const visible = { ...saved }
      if (cached.monthlyRent === undefined || room.monthlyRent === undefined) delete visible.monthlyRent
      // A GET started before the write can still return the previous version.
      void client.cancelQueries({ queryKey, exact: true })
      client.setQueryData(queryKey, visible)
    }
    void client.invalidateQueries({
      queryKey: housingKeys.rooms,
      predicate: (query) => query.queryKey[2] !== 'one',
    })
    onDone('success', message)
  }
}

// Only the room number changes (AC-S1-F09-004-02).
function RenameForm({ room, onDone }: { room: Room; onDone: Done }) {
  const save = useRoomSave(room, onDone)
  const [value, setValue] = useState(room.roomNumber)
  const [error, setError] = useState<string | null>(null)
  const [busy, setBusy] = useState(false)

  const submit = async (event: FormEvent) => {
    event.preventDefault()
    if (busy) return
    const number = value.trim()
    if (!number) return setError(pages.common.required)
    if (number.length > 20) return setError(pages.common.tooLong(20))
    if (number === room.roomNumber) return onDone('success', housing.noChange)
    setBusy(true)
    try {
      await save(renameRoom(room.id, room.version, number), housing.saved)
    } catch (cause) {
      const err = actionError(cause)
      if (err.fields.roomNumber) setError(err.fields.roomNumber)
      else onDone('danger', err.notice ?? pages.common.loadFailed)
    } finally {
      setBusy(false)
    }
  }

  return (
    <form noValidate onSubmit={(e) => void submit(e)} className="grid gap-3 rounded-xl border border-border-strong bg-surface p-5">
      <TextInput label={housing.field.roomNumber} value={value} error={error} onChange={(e) => setValue(e.target.value)} />
      <button type="submit" disabled={busy} className={`${primary} w-fit`}>
        {busy ? housing.saving : housing.save}
      </button>
    </form>
  )
}

// Sprint 1 offers only UnderMaintenance and Inactive (AC-S1-F09-004-03, AR-2).
const OFFERED: RoomStatus[] = ['UNDER_MAINTENANCE', 'INACTIVE']

function StatusForm({ room, onDone }: { room: Room; onDone: Done }) {
  const save = useRoomSave(room, onDone)
  const options = Object.fromEntries(OFFERED.filter((s) => s !== room.status).map((s) => [s, roomStatusLabel[s]]))
  const [value, setValue] = useState('')
  const [error, setError] = useState<string | null>(null)
  const [busy, setBusy] = useState(false)

  const submit = async (event: FormEvent) => {
    event.preventDefault()
    if (busy) return
    if (!value) return setError(pages.common.required)
    setBusy(true)
    try {
      await save(changeRoomStatus(room.id, value as RoomStatus), housing.statusChanged)
    } catch (cause) {
      onDone('danger', actionError(cause).notice ?? pages.common.loadFailed)
    } finally {
      setBusy(false)
    }
  }

  return (
    <form noValidate onSubmit={(e) => void submit(e)} className="grid gap-3 rounded-xl border border-border-strong bg-surface p-5">
      <SelectField label={housing.newStatus} options={options} value={value} error={error} onChange={(e) => setValue(e.target.value)} />
      <p className="text-xs text-muted">{housing.availableNote}</p>
      <button type="submit" disabled={busy} className={`${primary} w-fit`}>
        {busy ? housing.saving : housing.changeStatus}
      </button>
    </form>
  )
}

// AC-S1-F09-001-01, 001-02, 004-02 to 004-05. There is no delete action for rooms.
export function RoomPage() {
  const { roomId = '' } = useParams()
  const user = useCurrentUser()
  return <RoomDetail key={user.accountId + roomId} roomId={roomId} />
}

function RoomDetail({ roomId }: { roomId: string }) {
  const user = useCurrentUser()
  const room = useRoom(roomId)
  const canWrite = user.roles.includes(HOUSING_WRITER)
  const [mode, setMode] = useState<'view' | 'rename' | 'status' | 'type'>('view')
  const [notice, setNotice] = useState<{ tone: 'success' | 'danger'; text: string } | null>(null)
  const done: Done = (tone, message) => {
    setMode('view')
    setNotice({ tone, text: message })
  }

  return (
    <section className="max-w-3xl">
      <BackLink to={paths.rooms} />
      <DetailState query={room}>
        {() => {
          const r = room.data!
          return (
            <>
              <div className="mt-3 flex flex-wrap items-center gap-3">
                <PageTitle icon={DoorOpen} kind="rooms">
                  {housing.field.roomNumber} {r.roomNumber} · {r.buildingCode}
                </PageTitle>
                <StatusBadge tone={roomTone[r.status]}>{roomStatusLabel[r.status]}</StatusBadge>
              </div>
              <div className="mt-5 grid gap-4">
                {notice && <Notice tone={notice.tone}>{notice.text}</Notice>}
                <dl className="grid grid-cols-1 gap-x-4 gap-y-3 rounded-xl border border-border-strong bg-surface p-5 sm:grid-cols-2">
                  <Field label={housing.field.building} value={r.buildingCode} />
                  <Field label={housing.field.floor} value={r.floor} />
                  <Field label={housing.field.roomType} value={r.roomTypeName} />
                  <Field label={housing.field.bedCapacity} value={r.bedCapacity} />
                  {r.monthlyRent !== undefined && <Field label={housing.field.monthlyRent} value={rent(r.monthlyRent)} />}
                </dl>
                {mode === 'rename' && <RenameForm key={r.version} room={r} onDone={done} />}
                {mode === 'status' && <StatusForm room={r} onDone={done} />}
                {mode === 'type' && <TypeChangePanel room={r} onDone={(message) => done('success', message)} />}
                {canWrite && (
                  <div className="flex flex-wrap gap-2">
                    <button type="button" className={button} onClick={() => setMode(mode === 'rename' ? 'view' : 'rename')}>
                      {mode === 'rename' ? pages.common.cancel : housing.rename}
                    </button>
                    <button type="button" className={button} onClick={() => setMode(mode === 'status' ? 'view' : 'status')}>
                      {mode === 'status' ? pages.common.cancel : housing.changeStatus}
                    </button>
                    <button type="button" className={button} onClick={() => setMode(mode === 'type' ? 'view' : 'type')}>
                      {mode === 'type' ? pages.common.cancel : housing.schedule.type}
                    </button>
                  </div>
                )}
              </div>
            </>
          )
        }}
      </DetailState>
    </section>
  )
}
