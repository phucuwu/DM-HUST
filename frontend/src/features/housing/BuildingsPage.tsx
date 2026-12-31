import { saveDetail } from './saveDetail'
import { Building2 } from 'lucide-react'
import { useQueryClient } from '@tanstack/react-query'
import { useState, type FormEvent } from 'react'
import { Link, useLocation, useSearchParams } from 'react-router'
import type { Building } from '../../api/types'
import { housing, pages, recordStatusLabel, text } from '../../shared/messages'
import { Dialog } from '../../shared/ui/Dialog'
import { ErrorState } from '../../shared/ui/ErrorState'
import { Pager, SelectField, StatusBadge } from '../../shared/ui/fields'
import { Notice, TextInput } from '../../shared/ui/form'
import { LoadingState } from '../../shared/ui/LoadingState'
import { HOUSING_WRITER, paths } from '../auth/permissions'
import { useCurrentUser } from '../auth/useAuth'
import { createBuilding, housingKeys, updateBuilding, useBuildings } from './api'
import { actionError, cell, isWhole, primary, rowClass } from './helpers'
import { Table } from './shared'
import { EmptyState } from '../../shared/ui/EmptyState'
import { PageTitle } from '../../shared/ui/PageTitle'
import { IconTile } from '../../shared/ui/IconTile'

type Field = 'code' | 'address' | 'floorCount'

// Create or edit a building (AC-S1-F09-002-01, 002-02). Edits send only changed fields.
export function BuildingForm({ building, onDone }: { building?: Building; onDone: (message: string, conflict?: boolean) => void }) {
  const queryClient = useQueryClient()
  const [values, setValues] = useState({
    code: building?.code ?? '',
    address: building?.address ?? '',
    floorCount: building ? String(building.floorCount) : '',
  })
  const [errors, setErrors] = useState<Partial<Record<Field, string>>>({})
  const [notice, setNotice] = useState<string | null>(null)
  const [busy, setBusy] = useState(false)

  const submit = async (event: FormEvent) => {
    event.preventDefault()
    if (busy) return
    const found: Partial<Record<Field, string>> = {}
    if (!values.code.trim()) found.code = pages.common.required
    else if (values.code.trim().length > 20) found.code = pages.common.tooLong(20)
    if (!values.address.trim()) found.address = pages.common.required
    else if (values.address.trim().length > 500) found.address = pages.common.tooLong(500)
    if (!isWhole(values.floorCount)) found.floorCount = housing.positiveWhole
    setErrors(found)
    setNotice(null)
    if (Object.keys(found).length) return

    const next = { code: values.code.trim(), address: values.address.trim(), floorCount: Number(values.floorCount) }
    let body: Parameters<typeof updateBuilding>[1] | null = null
    if (building) {
      body = { version: building.version }
      if (next.code !== building.code) body.code = next.code
      if (next.address !== building.address) body.address = next.address
      if (next.floorCount !== building.floorCount) body.floorCount = next.floorCount
      if (Object.keys(body).length === 1) return setNotice(housing.noChange)
    }
    setBusy(true)
    try {
      if (building && body) {
        await saveDetail(queryClient, building, updateBuilding(building.id, body))
      } else {
        await createBuilding(next)
        await queryClient.invalidateQueries({ queryKey: housingKeys.buildings })
      }
      onDone(building ? housing.saved : housing.created)
    } catch (cause) {
      const err = actionError(cause)
      if (err.conflict) {
        await queryClient.invalidateQueries({ queryKey: housingKeys.buildings })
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
      <TextInput label={housing.field.code} value={values.code} error={errors.code} onChange={set('code')} />
      <TextInput label={housing.field.address} value={values.address} error={errors.address} onChange={set('address')} />
      <TextInput label={housing.field.floorCount} inputMode="numeric" value={values.floorCount} error={errors.floorCount} onChange={set('floorCount')} />
      <button type="submit" disabled={busy} className={`${primary} w-fit`}>
        {busy ? housing.saving : housing.save}
      </button>
    </form>
  )
}

// AC-S1-F09-001-01, 002-01.
export function BuildingsPage() {
  const user = useCurrentUser()
  const [params, setParams] = useSearchParams()
  const page = Number(params.get('page') ?? 0)
  const status = params.get('status') ?? ''
  const list = useBuildings({ page, status: status || undefined })
  const [creating, setCreating] = useState(false)
  const location = useLocation()
  const [notice, setNotice] = useState<string | null>((location.state as { notice?: string } | null)?.notice ?? null)
  const canWrite = user.roles.includes(HOUSING_WRITER)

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
        <PageTitle icon={Building2} kind="buildings">{housing.nav.buildings}</PageTitle>
        {canWrite && (
          <button type="button" className={primary} onClick={() => setCreating(true)}>
            {housing.create.building}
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
            <Table head={[housing.field.code, housing.field.address, housing.field.floorCount, housing.field.status]}>
              {list.data.items.map((b) => (
                <tr key={b.id} className={rowClass}>
                  <td className={cell}>
                    <span className="flex items-center gap-2.5">
                      <IconTile icon={Building2} kind="buildings" size="sm" />
                      <Link to={paths.building(b.id)} className="font-medium text-primary hover:underline">
                      {b.code}
                    </Link>
                    </span>
                  </td>
                  <td className={`${cell} text-muted`}>{b.address}</td>
                  <td className={`${cell} tabular-nums`}>{b.floorCount}</td>
                  <td className={cell}>
                    <StatusBadge tone={b.status === 'ACTIVE' ? 'success' : 'muted'}>{recordStatusLabel[b.status]}</StatusBadge>
                  </td>
                </tr>
              ))}
            </Table>
            <Pager page={page} totalPages={list.data.totalPages} onPage={(p) => update('page', String(p))} />
          </>
        )}
      </div>
      {creating && (
        <Dialog title={housing.create.building} onClose={() => setCreating(false)}>
          <BuildingForm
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
