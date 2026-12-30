import { useQueryClient } from '@tanstack/react-query'
import { MapPinned } from 'lucide-react'
import { useCallback, useState, type FormEvent } from 'react'
import { useSearchParams } from 'react-router'
import type { StaffBuildingAccess } from '../../api/types'
import { accountArea } from '../../shared/messages'
import { SelectField, StatusBadge } from '../../shared/ui/fields'
import { Notice, TextInput } from '../../shared/ui/form'
import { PageTitle } from '../../shared/ui/PageTitle'
import { useCurrentUser } from '../auth/useAuth'
import { housingKeys } from '../housing/api'
import { cell, primary, rowClass } from '../housing/helpers'
import { Table } from '../housing/shared'
import { PagedList } from '../residency/PagedList'
import { accessKey, useAllBuildings, useBuildingAccess, type AccessFilters } from './api'
import { EditBuildingsDialog } from './EditBuildingsDialog'

export function BuildingAccessPage() {
  const user = useCurrentUser()
  const [params, setParams] = useSearchParams()
  const queryClient = useQueryClient()
  const filters: AccessFilters = {
    fullName: params.get('fullName') ?? '',
    email: params.get('email') ?? '',
    status: params.get('status') ?? '',
    building: params.get('building') ?? '',
  }
  const page = Number(params.get('page') ?? 0)
  const list = useBuildingAccess(filters, page)
  const buildings = useAllBuildings()
  const [name, setName] = useState(filters.fullName)
  const [email, setEmail] = useState(filters.email)
  const [editing, setEditing] = useState<StaffBuildingAccess | null>(null)
  const [notice, setNotice] = useState<{ tone: 'success' | 'info' | 'danger'; text: string } | null>(null)
  const t = accountArea.buildings
  const statuses = accountArea.staff.statuses

  const show = (next: Partial<AccessFilters>, at = 0) => {
    const all = { ...filters, fullName: name.trim(), email: email.trim(), ...next }
    setNotice(null)
    setParams(Object.fromEntries(Object.entries({ ...all, page: at ? String(at) : '' }).filter(([, value]) => value)))
  }
  const search = (event: FormEvent) => {
    event.preventDefault()
    show({})
  }
  const close = useCallback(() => setEditing(null), [])

  return (
    <section>
      <PageTitle icon={MapPinned} kind="buildings">
        {accountArea.nav.buildingAccess}
      </PageTitle>
      <div className="mt-5 grid gap-4">
        {notice && <Notice tone={notice.tone}>{notice.text}</Notice>}
        <form onSubmit={search} className="grid gap-4 rounded-xl border border-border-strong bg-surface p-4 sm:grid-cols-2 lg:grid-cols-4">
          <TextInput label={t.fullName} value={name} onChange={(e) => setName(e.target.value)} />
          <TextInput label={t.email} value={email} onChange={(e) => setEmail(e.target.value)} />
          <SelectField label={t.status} allowEmpty={false} options={{ '': t.all, ...statuses }} value={filters.status} onChange={(e) => show({ status: e.target.value })} />
          <SelectField
            label={t.building}
            allowEmpty={false}
            options={{ '': t.all, ...Object.fromEntries((buildings.data ?? []).map((b) => [b.id, b.code])) }}
            value={filters.building}
            onChange={(e) => show({ building: e.target.value })}
          />
          <div>
            <button type="submit" className={primary}>
              {t.search}
            </button>
          </div>
        </form>
        <PagedList query={list} page={page} onPage={(p) => show({ fullName: filters.fullName, email: filters.email }, p)} empty={t.empty}>
          {(items, data) => (
            <>
              <p className="mb-2 text-sm text-muted">{t.total(data.totalElements)}</p>
              <Table head={[t.fullName, t.email, t.status, t.codes, t.actions]}>
                {items.map((m) => (
                  <tr key={m.accountId} className={rowClass}>
                    <td className={cell}>{m.fullName}</td>
                    <td className={cell}>{m.email}</td>
                    <td className={cell}>
                      <StatusBadge tone={m.status === 'ACTIVE' ? 'success' : 'muted'}>{statuses[m.status]}</StatusBadge>
                    </td>
                    <td className={cell}>{m.buildings.map((b) => b.code).join(', ') || t.none}</td>
                    <td className={cell}>
                      {m.accountId !== user.accountId && (
                        <button
                          type="button"
                          disabled={!buildings.data}
                          className="h-9 max-md:h-11 whitespace-nowrap rounded-lg border border-border-strong bg-surface px-3 text-sm font-medium hover:bg-item-hover disabled:opacity-60"
                          onClick={() => {
                            setNotice(null)
                            setEditing(m)
                          }}
                        >
                          {t.edit}
                        </button>
                      )}
                    </td>
                  </tr>
                ))}
              </Table>
            </>
          )}
        </PagedList>
      </div>

      {editing && buildings.data && (
        <EditBuildingsDialog
          member={editing}
          buildings={buildings.data}
          onClose={close}
          onDone={(result) => {
            setEditing(null)
            setNotice(result.changed ? { tone: 'success', text: t.changed } : { tone: 'info', text: t.unchanged })
            void queryClient.invalidateQueries({ queryKey: accessKey })
          }}
          onRefused={(message) => {
            setEditing(null)
            setNotice({ tone: 'danger', text: message })
            void queryClient.invalidateQueries({ queryKey: accessKey })
            void queryClient.invalidateQueries({ queryKey: housingKeys.buildings })
          }}
        />
      )}
    </section>
  )
}
