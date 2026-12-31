import { saveDetail } from './saveDetail'
import { BedDouble } from 'lucide-react'
import { useQueryClient } from '@tanstack/react-query'
import { useState, type FormEvent } from 'react'
import { useParams } from 'react-router'
import type { RoomType } from '../../api/types'
import { formatDate } from '../../shared/format'
import { housing, pages, recordStatusLabel } from '../../shared/messages'
import { ConfirmDialog } from '../../shared/ui/Dialog'
import { Field } from '../../shared/ui/Field'
import { StatusBadge } from '../../shared/ui/fields'
import { Notice, TextInput } from '../../shared/ui/form'
import { HOUSING_WRITER, paths } from '../auth/permissions'
import { useCurrentUser } from '../auth/useAuth'
import { reviseCapacity, setRoomTypeActive, useRoomType } from './api'
import { RoomTypeForm } from './RoomTypesPage'
import { RentChangePanel } from './ScheduledChanges'
import { actionError, button, isWhole, primary, rent } from './helpers'
import { BackLink, DetailState } from './shared'
import { PageTitle } from '../../shared/ui/PageTitle'

// New capacity version (AC-S1-F09-003-03).
function CapacityForm({ roomType, onDone }: { roomType: RoomType; onDone: (tone: 'success' | 'danger', message: string) => void }) {
  const queryClient = useQueryClient()
  const [value, setValue] = useState('')
  const [error, setError] = useState<string | null>(null)
  const [busy, setBusy] = useState(false)

  const submit = async (event: FormEvent) => {
    event.preventDefault()
    if (busy) return
    if (!isWhole(value)) return setError(housing.positiveWhole)
    setError(null)
    if (Number(value) === roomType.bedCapacity) return onDone('success', housing.noChange)
    setBusy(true)
    try {
      await saveDetail(queryClient, roomType, reviseCapacity(roomType.id, Number(value)))
      onDone('success', housing.capacityRevised)
    } catch (cause) {
      onDone('danger', actionError(cause).notice ?? pages.common.loadFailed)
    } finally {
      setBusy(false)
    }
  }

  return (
    <form noValidate onSubmit={(e) => void submit(e)} className="grid gap-3 rounded-xl border border-border-strong bg-surface p-5">
      <p className="text-xs text-muted">{housing.capacityNote}</p>
      <TextInput label={housing.newCapacity} inputMode="numeric" value={value} error={error} onChange={(e) => setValue(e.target.value)} />
      <button type="submit" disabled={busy} className={`${primary} w-fit`}>
        {busy ? housing.saving : housing.reviseCapacity}
      </button>
    </form>
  )
}

type Action = 'deactivate' | 'reactivate' | null

// AC-S1-F09-001-01, 001-02, 003-02 to 003-05.
export function RoomTypePage() {
  const { roomTypeId = '' } = useParams()
  return <RoomTypeDetail key={roomTypeId} roomTypeId={roomTypeId} />
}

function RoomTypeDetail({ roomTypeId }: { roomTypeId: string }) {
  const user = useCurrentUser()
  const queryClient = useQueryClient()
  const roomType = useRoomType(roomTypeId)
  const canWrite = user.roles.includes(HOUSING_WRITER)
  const [mode, setMode] = useState<'view' | 'edit' | 'capacity' | 'rent'>('view')
  const [action, setAction] = useState<Action>(null)
  const [busy, setBusy] = useState(false)
  const [notice, setNotice] = useState<{ tone: 'success' | 'danger'; text: string } | null>(null)

  const run = async () => {
    if (!action || busy || !roomType.data) return
    setBusy(true)
    try {
      await saveDetail(queryClient, roomType.data, setRoomTypeActive(roomType.data.id, action === 'reactivate'))
      setNotice({ tone: 'success', text: action === 'reactivate' ? housing.reactivated : housing.deactivated })
    } catch (cause) {
      setNotice({ tone: 'danger', text: actionError(cause).notice ?? pages.common.loadFailed })
    } finally {
      setBusy(false)
      setAction(null)
    }
  }

  return (
    <section className="max-w-3xl">
      <BackLink to={paths.roomTypes} />
      <DetailState query={roomType}>
        {() => {
          const t = roomType.data!
          return (
            <>
              <div className="mt-3 flex flex-wrap items-center gap-3">
                <PageTitle icon={BedDouble} kind="rooms" className="break-words">{t.name}</PageTitle>
                <StatusBadge tone={t.status === 'ACTIVE' ? 'success' : 'muted'}>{recordStatusLabel[t.status]}</StatusBadge>
              </div>
              <div className="mt-5 grid gap-4">
                {notice && <Notice tone={notice.tone}>{notice.text}</Notice>}
                {mode === 'edit' ? (
                  <div className="rounded-xl border border-border-strong bg-surface p-5">
                    <RoomTypeForm
                      key={t.version}
                      roomType={t}
                      onDone={(message, conflict) => {
                        setMode('view')
                        setNotice({ tone: conflict ? 'danger' : 'success', text: message })
                      }}
                    />
                  </div>
                ) : (
                  <dl className="grid grid-cols-1 gap-x-4 gap-y-3 rounded-xl border border-border-strong bg-surface p-5 sm:grid-cols-2">
                    <Field label={housing.field.description} value={t.description} />
                    <Field label={housing.field.bedCapacity} value={t.bedCapacity} />
                    <Field label={housing.field.capacityVersion} value={t.capacityVersion} />
                    {t.monthlyRent !== undefined && <Field label={housing.field.monthlyRent} value={rent(t.monthlyRent)} />}
                    {t.rentEffectiveFrom && <Field label={housing.field.rentEffectiveFrom} value={formatDate(t.rentEffectiveFrom)} />}
                  </dl>
                )}
                {mode === 'capacity' && (
                  <CapacityForm
                    roomType={t}
                    onDone={(tone, message) => {
                      setMode('view')
                      setNotice({ tone, text: message })
                    }}
                  />
                )}
                {mode === 'rent' && (
                  <RentChangePanel
                    roomType={t}
                    onDone={(message) => {
                      setMode('view')
                      setNotice({ tone: 'success', text: message })
                    }}
                  />
                )}
                {canWrite && (
                  <div className="flex flex-wrap gap-2">
                    <button type="button" className={button} onClick={() => setMode(mode === 'edit' ? 'view' : 'edit')}>
                      {mode === 'edit' ? pages.common.cancel : housing.edit}
                    </button>
                    <button type="button" className={button} onClick={() => setMode(mode === 'capacity' ? 'view' : 'capacity')}>
                      {mode === 'capacity' ? pages.common.cancel : housing.reviseCapacity}
                    </button>
                    <button type="button" className={button} onClick={() => setMode(mode === 'rent' ? 'view' : 'rent')}>
                      {mode === 'rent' ? pages.common.cancel : housing.schedule.rent}
                    </button>
                    {t.status === 'ACTIVE' ? (
                      <button type="button" className={`${button} text-danger`} onClick={() => setAction('deactivate')}>
                        {housing.deactivate}
                      </button>
                    ) : (
                      <button type="button" className={button} onClick={() => setAction('reactivate')}>
                        {housing.reactivate}
                      </button>
                    )}
                  </div>
                )}
              </div>
            </>
          )
        }}
      </DetailState>
      {action && (
        <ConfirmDialog
          title={action === 'deactivate' ? housing.confirmDeactivate : housing.confirmReactivate}
          confirmLabel={action === 'deactivate' ? housing.deactivate : housing.reactivate}
          danger={action === 'deactivate'}
          busy={busy}
          onConfirm={() => void run()}
          onClose={() => setAction(null)}
        />
      )}
    </section>
  )
}
