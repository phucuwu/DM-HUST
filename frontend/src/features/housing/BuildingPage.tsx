import { saveDetail } from './saveDetail'
import { Building2 } from 'lucide-react'
import { useQueryClient } from '@tanstack/react-query'
import { useState } from 'react'
import { Link, useNavigate, useParams } from 'react-router'
import { housing, pages, recordStatusLabel } from '../../shared/messages'
import { ConfirmDialog } from '../../shared/ui/Dialog'
import { Field } from '../../shared/ui/Field'
import { StatusBadge } from '../../shared/ui/fields'
import { Notice } from '../../shared/ui/form'
import { HOUSING_WRITER, paths } from '../auth/permissions'
import { useCurrentUser } from '../auth/useAuth'
import { deleteBuilding, housingKeys, setBuildingActive, useBuilding } from './api'
import { BuildingForm } from './BuildingsPage'
import { actionError, button } from './helpers'
import { BackLink, DetailState } from './shared'
import { PageTitle } from '../../shared/ui/PageTitle'

type Action = 'deactivate' | 'reactivate' | 'delete' | null

// AC-S1-F09-001-01, 002-02 to 002-04.
export function BuildingPage() {
  const { buildingId = '' } = useParams()
  return <BuildingDetail key={buildingId} buildingId={buildingId} />
}

function BuildingDetail({ buildingId }: { buildingId: string }) {
  const user = useCurrentUser()
  const navigate = useNavigate()
  const queryClient = useQueryClient()
  const building = useBuilding(buildingId)
  const canWrite = user.roles.includes(HOUSING_WRITER)
  const [editing, setEditing] = useState(false)
  const [action, setAction] = useState<Action>(null)
  const [busy, setBusy] = useState(false)
  const [notice, setNotice] = useState<{ tone: 'success' | 'danger'; text: string } | null>(null)

  const run = async () => {
    if (!action || busy || !building.data) return
    setBusy(true)
    try {
      if (action === 'delete') {
        await deleteBuilding(building.data.id)
        await queryClient.invalidateQueries({ queryKey: housingKeys.buildings, refetchType: 'none' })
        navigate(paths.buildings, { replace: true, state: { notice: housing.deleted } })
        return
      }
      await saveDetail(queryClient, building.data, setBuildingActive(building.data.id, action === 'reactivate'))
      setNotice({ tone: 'success', text: action === 'reactivate' ? housing.reactivated : housing.deactivated })
    } catch (cause) {
      setNotice({ tone: 'danger', text: actionError(cause).notice ?? housing.notFound })
    } finally {
      setBusy(false)
      setAction(null)
    }
  }

  return (
    <section className="max-w-3xl">
      <BackLink to={paths.buildings} />
      <DetailState query={building}>
        {() => {
          const b = building.data!
          return (
            <>
              <div className="mt-3 flex flex-wrap items-center gap-3">
                <PageTitle icon={Building2} kind="buildings">
                  {housing.field.building} {b.code}
                </PageTitle>
                <StatusBadge tone={b.status === 'ACTIVE' ? 'success' : 'muted'}>{recordStatusLabel[b.status]}</StatusBadge>
              </div>
              <div className="mt-5 grid gap-4">
                {notice && <Notice tone={notice.tone}>{notice.text}</Notice>}
                {editing ? (
                  <div className="rounded-xl border border-border-strong bg-surface p-5">
                    <BuildingForm
                      key={b.version}
                      building={b}
                      onDone={(message, conflict) => {
                        setEditing(false)
                        setNotice({ tone: conflict ? 'danger' : 'success', text: message })
                      }}
                    />
                  </div>
                ) : (
                  <dl className="grid grid-cols-1 gap-x-4 gap-y-3 rounded-xl border border-border-strong bg-surface p-5 sm:grid-cols-2">
                    <Field label={housing.field.code} value={b.code} />
                    <Field label={housing.field.floorCount} value={b.floorCount} />
                    <Field label={housing.field.address} value={b.address} />
                  </dl>
                )}
                <div className="flex flex-wrap gap-2">
                  <Link to={`${paths.rooms}?buildingId=${b.id}`} className={`${button} inline-flex items-center`}>
                    {housing.roomsInBuilding}
                  </Link>
                  {canWrite && (
                    <>
                      <button type="button" className={button} onClick={() => setEditing((v) => !v)}>
                        {editing ? pages.common.cancel : housing.edit}
                      </button>
                      {b.status === 'ACTIVE' ? (
                        <button type="button" className={`${button} text-danger`} onClick={() => setAction('deactivate')}>
                          {housing.deactivate}
                        </button>
                      ) : (
                        <button type="button" className={button} onClick={() => setAction('reactivate')}>
                          {housing.reactivate}
                        </button>
                      )}
                      <button type="button" className={`${button} text-danger`} onClick={() => setAction('delete')}>
                        {housing.delete}
                      </button>
                    </>
                  )}
                </div>
              </div>
            </>
          )
        }}
      </DetailState>
      {action && (
        <ConfirmDialog
          title={action === 'delete' ? housing.confirmDelete : action === 'deactivate' ? housing.confirmDeactivate : housing.confirmReactivate}
          detail={action === 'delete' ? housing.deleteDetail : undefined}
          confirmLabel={action === 'delete' ? housing.delete : action === 'deactivate' ? housing.deactivate : housing.reactivate}
          danger={action !== 'reactivate'}
          busy={busy}
          onConfirm={() => void run()}
          onClose={() => setAction(null)}
        />
      )}
    </section>
  )
}
