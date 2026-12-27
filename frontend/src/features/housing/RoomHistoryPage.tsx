import { History } from 'lucide-react'
import { useSearchParams } from 'react-router'
import type { CapacityHistoryEntry, RentHistoryEntry } from '../../api/types'
import { formatDate } from '../../shared/format'
import { housing, pages, text } from '../../shared/messages'
import { ErrorState } from '../../shared/ui/ErrorState'
import { SelectField, StatusBadge } from '../../shared/ui/fields'
import { LoadingState } from '../../shared/ui/LoadingState'
import { useRoomHistory } from './api'
import { cell, rent, rowClass } from './helpers'
import { ReportTable } from './shared'
import { EmptyState } from '../../shared/ui/EmptyState'
import { PageTitle } from '../../shared/ui/PageTitle'

type Tab = 'rent' | 'capacity'

// Room rent and capacity history (AC-S1-F10-001-01 to 001-04). Entries keep the server order.
export function RoomHistoryPage() {
  const [params, setParams] = useSearchParams()
  const tab: Tab = params.get('tab') === 'capacity' ? 'capacity' : 'rent'
  const building = params.get('building') ?? ''
  const all = useRoomHistory(tab)
  const history = useRoomHistory(tab, building || undefined)

  const update = (key: string, value: string) => {
    const next = new URLSearchParams(params)
    if (value) next.set(key, value)
    else next.delete(key)
    next.delete('page')
    setParams(next)
  }

  const buildings = [...new Set((all.data?.entries ?? []).map((e) => e.building))]
  const upcoming = (iso: string) => new Date(iso).getTime() > Date.now()

  const tabClass = (active: boolean) =>
    `h-9 rounded-lg px-3 text-sm font-medium ${active ? 'bg-primary-light text-primary' : 'text-muted hover:bg-item-hover'}`

  return (
    <section>
      <div className="flex flex-wrap items-center gap-3">
        <PageTitle icon={History} kind="occupancy">{housing.history.title}</PageTitle>
        {history.data?.source === 'SYNTHETIC_DEV_ONLY' && <StatusBadge tone="warning">{text.home.occupancy.sample}</StatusBadge>}
      </div>
      <div className="mt-4 flex flex-wrap items-end gap-3 rounded-xl border border-border-strong bg-surface p-4">
        <div role="tablist" className="flex gap-1 rounded-xl border border-border-strong bg-surface p-1">
          {(['rent', 'capacity'] as Tab[]).map((t) => (
            <button key={t} type="button" role="tab" aria-selected={tab === t} className={tabClass(tab === t)} onClick={() => update('tab', t === 'rent' ? '' : t)}>
              {housing.history[t]}
            </button>
          ))}
        </div>
        <SelectField
          className="min-w-48"
          label={housing.field.building}
          options={Object.fromEntries(buildings.map((b) => [b, b]))}
          value={building}
          onChange={(e) => update('building', e.target.value)}
        />
      </div>
      <div className="mt-5">
        {history.isPending ? (
          <LoadingState />
        ) : history.isError ? (
          <ErrorState title={pages.common.loadFailed} detail={text.checkNetwork} onRetry={() => void history.refetch()} />
        ) : history.data.source === 'UNAVAILABLE' ? (
          <EmptyState>{text.home.occupancy.unavailable}</EmptyState>
        ) : history.data.entries.length === 0 ? (
          <EmptyState>{housing.empty}</EmptyState>
        ) : (
          <ReportTable
            key={`${tab}:${building}`}
            rows={history.data.entries}
            head={[
              housing.field.building,
              housing.field.floor,
              housing.field.roomNumber,
              housing.field.roomType,
              housing.history.effectiveFrom,
              tab === 'rent' ? housing.field.monthlyRent : housing.history.beds,
            ]}
          >
            {(e, i) => (
              <tr key={`${e.building}-${e.roomNumber}-${e.effectiveFrom}-${i}`} className={rowClass}>
                <td className={cell}>{e.building}</td>
                <td className={`${cell} tabular-nums`}>{e.floor}</td>
                <td className={cell}>{e.roomNumber}</td>
                <td className={cell}>{e.roomType ?? '—'}</td>
                <td className={cell}>
                  <span className="whitespace-nowrap">{formatDate(e.effectiveFrom)}</span>
                  {upcoming(e.effectiveFrom) && (
                    <span className="ml-2">
                      <StatusBadge tone="warning">{housing.history.upcoming}</StatusBadge>
                    </span>
                  )}
                </td>
                <td className={`${cell} tabular-nums`}>
                  {tab === 'rent' ? rent((e as RentHistoryEntry).monthlyRentVnd) : (e as CapacityHistoryEntry).beds}
                </td>
              </tr>
            )}
          </ReportTable>
        )}
      </div>
    </section>
  )
}
