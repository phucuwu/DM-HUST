import { DoorOpen } from 'lucide-react'
import { useQueryClient } from '@tanstack/react-query'
import { useState, type FormEvent } from 'react'
import { Link, useSearchParams } from 'react-router'
import { housing, pages, roomStatusLabel, text } from '../../shared/messages'
import { Dialog } from '../../shared/ui/Dialog'
import { ErrorState } from '../../shared/ui/ErrorState'
import { Pager, SelectField, StatusBadge } from '../../shared/ui/fields'
import { Notice, TextInput } from '../../shared/ui/form'
import { LoadingState } from '../../shared/ui/LoadingState'
import { HOUSING_WRITER, paths } from '../auth/permissions'
import { useCurrentUser } from '../auth/useAuth'
import { createRoom, housingKeys, useBuildings, useRooms, useRoomTypes } from './api'
import { actionError, cell, floorOptions, primary, rent, roomTone, rowClass } from './helpers'
import { Table } from './shared'
import { EmptyState } from '../../shared/ui/EmptyState'
import { PageTitle } from '../../shared/ui/PageTitle'
import { IconTile } from '../../shared/ui/IconTile'

type Selection = 'buildingId' | 'floor' | 'roomTypeId'
type Field = Selection | 'roomNumber'

// Create a room with exactly building, floor, number and type (AC-S1-F09-004-01).
function RoomForm({ onDone }: { onDone: (message: string) => void }) {
  const queryClient = useQueryClient()
  const buildings = useBuildings({ page: 0, size: 100, status: 'ACTIVE' })
  const types = useRoomTypes({ page: 0, size: 100, status: 'ACTIVE' })
  const [values, setValues] = useState<Record<Selection, string>>({ buildingId: '', floor: '', roomTypeId: '' })
  const [errors, setErrors] = useState<Partial<Record<Field, string>>>({})
  const [notice, setNotice] = useState<string | null>(null)
  const [busy, setBusy] = useState(false)
  const building = buildings.data?.items.find((b) => b.id === values.buildingId)

  const submit = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault()
    if (busy) return
    const roomNumber = String(new FormData(event.currentTarget).get('roomNumber') ?? '').trim()
    const found: Partial<Record<Field, string>> = {}
    for (const f of ['buildingId', 'floor', 'roomTypeId'] as const) if (!values[f].trim()) found[f] = pages.common.required
    if (!roomNumber) found.roomNumber = pages.common.required
    if (roomNumber.length > 20) found.roomNumber = pages.common.tooLong(20)
    setErrors(found)
    setNotice(null)
    if (Object.keys(found).length) return
    setBusy(true)
    try {
      await createRoom({ ...values, roomNumber })
      await queryClient.invalidateQueries({ queryKey: housingKeys.rooms })
      onDone(housing.created)
    } catch (cause) {
      const err = actionError(cause)
      setErrors(err.fields as Partial<Record<Field, string>>)
      setNotice(err.notice)
    } finally {
      setBusy(false)
    }
  }

  const set = (f: Selection) => (e: { target: { value: string } }) =>
    setValues((v) => ({ ...v, [f]: e.target.value, ...(f === 'buildingId' ? { floor: '' } : {}) }))

  return (
    <form noValidate onSubmit={(e) => void submit(e)} className="grid gap-4">
      {notice && <Notice tone="danger">{notice}</Notice>}
      <SelectField
        label={housing.field.building}
        options={Object.fromEntries((buildings.data?.items ?? []).map((b) => [b.id, b.code]))}
        value={values.buildingId}
        error={errors.buildingId}
        onChange={set('buildingId')}
      />
      <SelectField label={housing.field.floor} options={floorOptions(building)} value={values.floor} error={errors.floor} onChange={set('floor')} disabled={!building} />
      <TextInput label={housing.field.roomNumber} name="roomNumber" error={errors.roomNumber} />
      <SelectField
        label={housing.field.roomType}
        options={Object.fromEntries((types.data?.items ?? []).map((t) => [t.id, t.name]))}
        value={values.roomTypeId}
        error={errors.roomTypeId}
        onChange={set('roomTypeId')}
      />
      <button type="submit" disabled={busy} className={`${primary} w-fit`}>
        {busy ? housing.saving : housing.save}
      </button>
    </form>
  )
}

// AC-S1-F09-001-01, 001-03, 004-01.
export function RoomsPage() {
  const user = useCurrentUser()
  const [params, setParams] = useSearchParams()
  const page = Number(params.get('page') ?? 0)
  const buildingId = params.get('buildingId') ?? ''
  const floor = params.get('floor') ?? ''
  const status = params.get('status') ?? ''
  const buildings = useBuildings({ page: 0, size: 100 })
  const list = useRooms({ page, buildingId: buildingId || undefined, floor: floor || undefined, status: status || undefined })
  const [creating, setCreating] = useState(false)
  const [notice, setNotice] = useState<string | null>(null)
  const canWrite = user.roles.includes(HOUSING_WRITER)
  const building = buildings.data?.items.find((b) => b.id === buildingId)
  const showRent = list.data?.items.some((r) => r.monthlyRent !== undefined) ?? false

  const update = (changes: Record<string, string>) => {
    const next = new URLSearchParams(params)
    for (const [key, value] of Object.entries(changes)) {
      if (value) next.set(key, value)
      else next.delete(key)
    }
    if (!('page' in changes)) next.delete('page')
    setParams(next)
  }

  return (
    <section>
      <div className="flex flex-wrap items-center justify-between gap-3">
        <PageTitle icon={DoorOpen} kind="rooms">{housing.nav.rooms}</PageTitle>
        {canWrite && (
          <button type="button" className={primary} onClick={() => setCreating(true)}>
            {housing.create.room}
          </button>
        )}
      </div>
      <div className="mt-4 grid gap-4">
        {notice && <Notice tone="success">{notice}</Notice>}
        <div className="grid grid-cols-1 gap-3 rounded-xl border border-border-strong bg-surface p-4 sm:grid-cols-3">
          <SelectField
            label={housing.field.building}
            options={Object.fromEntries((buildings.data?.items ?? []).map((b) => [b.id, b.code]))}
            value={buildingId}
            onChange={(e) => update({ buildingId: e.target.value, floor: '' })}
          />
          <SelectField label={housing.field.floor} options={floorOptions(building)} value={floor} disabled={!building} onChange={(e) => update({ floor: e.target.value })} />
          <SelectField label={housing.field.status} options={roomStatusLabel} value={status} onChange={(e) => update({ status: e.target.value })} />
        </div>
        {list.isPending ? (
          <LoadingState />
        ) : list.isError ? (
          <ErrorState title={pages.common.loadFailed} detail={text.checkNetwork} onRetry={() => void list.refetch()} />
        ) : list.data.items.length === 0 ? (
          <EmptyState>{housing.empty}</EmptyState>
        ) : (
          <>
            <Table
              head={[housing.field.roomNumber, housing.field.building, housing.field.floor, housing.field.roomType, housing.field.bedCapacity, ...(showRent ? [housing.field.monthlyRent] : []), housing.field.status]}
            >
              {list.data.items.map((r) => (
                <tr key={r.id} className={rowClass}>
                  <td className={cell}>
                    <span className="flex items-center gap-2.5">
                      <IconTile icon={DoorOpen} kind="rooms" size="sm" />
                      <Link to={paths.room(r.id)} className="font-medium text-primary hover:underline">
                      {r.roomNumber}
                    </Link>
                    </span>
                  </td>
                  <td className={cell}>{r.buildingCode}</td>
                  <td className={`${cell} tabular-nums`}>{r.floor}</td>
                  <td className={`${cell} whitespace-nowrap`}>{r.roomTypeName}</td>
                  <td className={`${cell} tabular-nums`}>{r.bedCapacity}</td>
                  {showRent && <td className={`${cell} whitespace-nowrap tabular-nums`}>{rent(r.monthlyRent)}</td>}
                  <td className={cell}>
                    <StatusBadge tone={roomTone[r.status]}>{roomStatusLabel[r.status]}</StatusBadge>
                  </td>
                </tr>
              ))}
            </Table>
            <Pager page={page} totalPages={list.data.totalPages} onPage={(p) => update({ page: String(p) })} />
          </>
        )}
      </div>
      {creating && (
        <Dialog title={housing.create.room} onClose={() => setCreating(false)}>
          <RoomForm
            onDone={(message) => {
              setCreating(false)
              setNotice(message)
            }}
          />
        </Dialog>
      )}
    </section>
  )
}
