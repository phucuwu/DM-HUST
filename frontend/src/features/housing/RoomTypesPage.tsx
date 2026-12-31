import { saveDetail } from './saveDetail'
import { BedDouble } from 'lucide-react'
import { useQueryClient } from '@tanstack/react-query'
import { useState, type FormEvent } from 'react'
import { Link, useSearchParams } from 'react-router'
import type { RoomType } from '../../api/types'
import { housing, pages, recordStatusLabel, text } from '../../shared/messages'
import { Dialog } from '../../shared/ui/Dialog'
import { ErrorState } from '../../shared/ui/ErrorState'
import { Pager, SelectField, StatusBadge } from '../../shared/ui/fields'
import { Notice, TextInput } from '../../shared/ui/form'
import { LoadingState } from '../../shared/ui/LoadingState'
import { HOUSING_WRITER, paths } from '../auth/permissions'
import { useCurrentUser } from '../auth/useAuth'
import { createRoomType, housingKeys, updateRoomType, useRoomTypes } from './api'
import { actionError, cell, isWhole, primary, rent, rowClass } from './helpers'
import { Table } from './shared'
import { EmptyState } from '../../shared/ui/EmptyState'
import { PageTitle } from '../../shared/ui/PageTitle'

type Field = 'name' | 'description' | 'bedCapacity' | 'monthlyRent'

// Create (all four fields) or edit (name and description only) a room type
// (AC-S1-F09-003-01, 003-02). Capacity and rent never go in an edit.
export function RoomTypeForm({ roomType, onDone }: { roomType?: RoomType; onDone: (message: string, conflict?: boolean) => void }) {
  const queryClient = useQueryClient()
  const [values, setValues] = useState({
    name: roomType?.name ?? '',
    description: roomType?.description ?? '',
    bedCapacity: '',
    monthlyRent: '',
  })
  const [errors, setErrors] = useState<Partial<Record<Field, string>>>({})
  const [notice, setNotice] = useState<string | null>(null)
  const [busy, setBusy] = useState(false)

  const submit = async (event: FormEvent) => {
    event.preventDefault()
    if (busy) return
    const found: Partial<Record<Field, string>> = {}
    if (!values.name.trim()) found.name = pages.common.required
    else if (values.name.trim().length > 200) found.name = pages.common.tooLong(200)
    if (!roomType) {
      if (!isWhole(values.bedCapacity)) found.bedCapacity = housing.positiveWhole
      if (!isWhole(values.monthlyRent)) found.monthlyRent = housing.positiveWhole
    }
    setErrors(found)
    setNotice(null)
    if (Object.keys(found).length) return

    const name = values.name.trim()
    const description = values.description.trim() || null
    let body: Parameters<typeof updateRoomType>[1] | null = null
    if (roomType) {
      body = { version: roomType.version }
      if (name !== roomType.name) body.name = name
      if (description !== (roomType.description ?? null)) body.description = description
      if (Object.keys(body).length === 1) return setNotice(housing.noChange)
    }
    setBusy(true)
    try {
      if (roomType && body) {
        await saveDetail(queryClient, roomType, updateRoomType(roomType.id, body))
      } else {
        await createRoomType({ name, description, bedCapacity: Number(values.bedCapacity), monthlyRent: Number(values.monthlyRent) })
        await queryClient.invalidateQueries({ queryKey: housingKeys.roomTypes })
      }
      onDone(roomType ? housing.saved : housing.created)
    } catch (cause) {
      const err = actionError(cause)
      if (err.conflict) {
        await queryClient.invalidateQueries({ queryKey: housingKeys.roomTypes })
        onDone(err.notice!, true)
        return
      }
      setErrors(err.fields as Partial<Record<Field, string>>)
      setNotice(err.notice)
    } finally {
      setBusy(false)
    }
  }

  const set = (f: Field) => (e: { target: { value: string } }) => setValues((v) => ({ ...v, [f]: e.target.value }))

  return (
    <form noValidate onSubmit={(e) => void submit(e)} className="grid gap-4">
      {notice && <Notice tone="danger">{notice}</Notice>}
      <TextInput label={housing.field.name} value={values.name} error={errors.name} onChange={set('name')} />
      <TextInput label={housing.field.description} value={values.description} error={errors.description} onChange={set('description')} />
      {roomType ? (
        <p className="text-xs text-muted">{housing.readOnlyRent}</p>
      ) : (
        <div className="grid gap-4 sm:grid-cols-2">
          <TextInput label={housing.field.bedCapacity} inputMode="numeric" value={values.bedCapacity} error={errors.bedCapacity} onChange={set('bedCapacity')} />
          <TextInput label={housing.field.monthlyRent} inputMode="numeric" value={values.monthlyRent} error={errors.monthlyRent} onChange={set('monthlyRent')} />
        </div>
      )}
      <button type="submit" disabled={busy} className={`${primary} w-fit`}>
        {busy ? housing.saving : housing.save}
      </button>
    </form>
  )
}

// AC-S1-F09-001-01, 001-02, 003-01.
export function RoomTypesPage() {
  const user = useCurrentUser()
  const [params, setParams] = useSearchParams()
  const page = Number(params.get('page') ?? 0)
  const status = params.get('status') ?? ''
  const list = useRoomTypes({ page, status: status || undefined })
  const [creating, setCreating] = useState(false)
  const [notice, setNotice] = useState<string | null>(null)
  const canWrite = user.roles.includes(HOUSING_WRITER)
  const showRent = list.data?.items.some((t) => t.monthlyRent !== undefined) ?? false

  const update = (key: string, value: string) => {
    const next = new URLSearchParams(params)
    if (value) next.set(key, value)
    else next.delete(key)
    if (key !== 'page') next.delete('page')
    setParams(next)
  }

  return (
    <section>
      <div className="flex flex-wrap items-center justify-between gap-3">
        <PageTitle icon={BedDouble} kind="rooms">{housing.nav.roomTypes}</PageTitle>
        {canWrite && (
          <button type="button" className={primary} onClick={() => setCreating(true)}>
            {housing.create.roomType}
          </button>
        )}
      </div>
      <div className="mt-4 grid gap-4">
        {notice && <Notice tone="success">{notice}</Notice>}
        <div className="rounded-xl border border-border-strong bg-surface p-4">
          <SelectField className="max-w-60" label={housing.field.status} options={recordStatusLabel} value={status} onChange={(e) => update('status', e.target.value)} />
        </div>
        {list.isPending ? (
          <LoadingState />
        ) : list.isError ? (
          <ErrorState title={pages.common.loadFailed} detail={text.checkNetwork} onRetry={() => void list.refetch()} />
        ) : list.data.items.length === 0 ? (
          <EmptyState>{housing.empty}</EmptyState>
        ) : (
          <>
            <Table head={[housing.field.name, housing.field.bedCapacity, ...(showRent ? [housing.field.monthlyRent] : []), housing.field.status]}>
              {list.data.items.map((t) => (
                <tr key={t.id} className={rowClass}>
                  <td className={cell}>
                    <Link to={paths.roomType(t.id)} className="font-medium text-primary hover:underline">
                      {t.name}
                    </Link>
                  </td>
                  <td className={`${cell} tabular-nums`}>{t.bedCapacity}</td>
                  {showRent && <td className={`${cell} tabular-nums`}>{rent(t.monthlyRent)}</td>}
                  <td className={cell}>
                    <StatusBadge tone={t.status === 'ACTIVE' ? 'success' : 'muted'}>{recordStatusLabel[t.status]}</StatusBadge>
                  </td>
                </tr>
              ))}
            </Table>
            <Pager page={page} totalPages={list.data.totalPages} onPage={(p) => update('page', String(p))} />
          </>
        )}
      </div>
      {creating && (
        <Dialog title={housing.create.roomType} onClose={() => setCreating(false)}>
          <RoomTypeForm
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
