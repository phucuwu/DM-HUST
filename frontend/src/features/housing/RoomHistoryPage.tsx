import { History } from 'lucide-react'
import { useEffect, useMemo, useState } from 'react'
import { useSearchParams } from 'react-router'
import type { CapacityHistoryEntry, RentHistoryEntry, RoomHistory } from '../../api/types'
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
type HistoryData = RoomHistory<RentHistoryEntry | CapacityHistoryEntry>

function extractBuildings(entries: { building: string }[]): string[] {
  const seen = new Set<string>()
  const result: string[] = []
  for (let i = 0; i < entries.length; i++) {
    const b = entries[i].building
    if (!seen.has(b)) {
      seen.add(b)
      result.push(b)
    }
  }
  return result
}

function isUpcoming(iso: string, nowMs: number, nowUtcSecond: string): boolean {
  // Backend Instant values serialize as whole-second UTC (`YYYY-MM-DDTHH:mm:ssZ`).
  // For that format, string order matches epoch seconds for every millisecond in `nowUtcSecond`.
  if (iso.length === 20 && iso.charCodeAt(19) === 90) {
    return iso > nowUtcSecond
  }
  return Date.parse(iso) > nowMs
}

// Room rent and capacity history (AC-S1-F10-001-01 to 001-04). Entries keep the server order.
export function RoomHistoryPage() {
  const [params, setParams] = useSearchParams()
  const tab: Tab = params.get('tab') === 'capacity' ? 'capacity' : 'rent'
  const building = params.get('building') ?? ''
  const isUnfiltered = !building
  const cacheKey = `${tab}:${building}`

  // Keep loaded lists only in component state while this page is mounted so tab flips reuse
  // them, while `gcTime: 0` and unmount drop every copy as soon as the user leaves the page.
  const [cached, setCached] = useState<Record<string, HistoryData>>({})
  const [buildingsByTab, setBuildingsByTab] = useState<Partial<Record<Tab, string[]>>>({})
  const [loadAllByTab, setLoadAllByTab] = useState<Partial<Record<Tab, boolean>>>({})

  const cachedData = cached[cacheKey]
  const history = useRoomHistory(tab, building || undefined, cachedData === undefined)
  // Only fetch the unfiltered history when the user opens the building filter on a cold filtered URL.
  const needsAll = !isUnfiltered && buildingsByTab[tab] === undefined && Boolean(loadAllByTab[tab])
  const all = useRoomHistory(tab, undefined, needsAll)

  useEffect(() => {
    if (!history.data) return
    setCached((prev) => (prev[cacheKey] === history.data ? prev : { ...prev, [cacheKey]: history.data }))
    if (isUnfiltered && history.data.source !== 'UNAVAILABLE') {
      const list = extractBuildings(history.data.entries)
      setBuildingsByTab((prev) => ({ ...prev, [tab]: list }))
    }
  }, [cacheKey, isUnfiltered, tab, history.data])

  useEffect(() => {
    if (!all.data || all.data.source === 'UNAVAILABLE') return
    const list = extractBuildings(all.data.entries)
    setBuildingsByTab((prev) => ({ ...prev, [tab]: list }))
    const unfilteredKey = `${tab}:`
    setCached((prev) => (prev[unfilteredKey] === all.data ? prev : { ...prev, [unfilteredKey]: all.data }))
  }, [all.data, tab])

  const data = cachedData ?? history.data
  const isPending = cachedData === undefined && history.isPending
  const isError = cachedData === undefined && history.isError

  const update = (key: string, value: string) => {
    const next = new URLSearchParams(params)
    if (value) next.set(key, value)
    else next.delete(key)
    next.delete('page')
    setParams(next)
  }

  const fallbackBuildings = useMemo(() => extractBuildings(data?.entries ?? []), [data?.entries])
  const buildings = buildingsByTab[tab] ?? fallbackBuildings
  const buildingOptions = useMemo(() => Object.fromEntries(buildings.map((b) => [b, b])), [buildings])

  const nowMs = Date.now()
  const nowUtcSecond = `${new Date(nowMs).toISOString().slice(0, 19)}Z`
  const upcomingCache = new Map<string, boolean>()
  const upcoming = (iso: string) => {
    let result = upcomingCache.get(iso)
    if (result === undefined) {
      result = isUpcoming(iso, nowMs, nowUtcSecond)
      upcomingCache.set(iso, result)
    }
    return result
  }

  const tabClass = (active: boolean) =>
    `h-9 rounded-lg px-3 text-sm font-medium ${active ? 'bg-primary-light text-primary' : 'text-muted hover:bg-item-hover'}`

  return (
    <section>
      <div className="flex flex-wrap items-center gap-3">
        <PageTitle icon={History} kind="occupancy">{housing.history.title}</PageTitle>
        {data?.source === 'SYNTHETIC_DEV_ONLY' && <StatusBadge tone="warning">{text.home.occupancy.sample}</StatusBadge>}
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
          options={buildingOptions}
          value={building}
          onFocus={() => setLoadAllByTab((prev) => (prev[tab] ? prev : { ...prev, [tab]: true }))}
          onPointerDown={() => setLoadAllByTab((prev) => (prev[tab] ? prev : { ...prev, [tab]: true }))}
          onChange={(e) => update('building', e.target.value)}
        />
      </div>
      <div className="mt-5">
        {isPending ? (
          <LoadingState />
        ) : isError ? (
          <ErrorState title={pages.common.loadFailed} detail={text.checkNetwork} onRetry={() => void history.refetch()} />
        ) : !data || data.source === 'UNAVAILABLE' ? (
          <EmptyState>{text.home.occupancy.unavailable}</EmptyState>
        ) : data.entries.length === 0 ? (
          <EmptyState>{housing.empty}</EmptyState>
        ) : (
          <ReportTable
            key={`${tab}:${building}`}
            rows={data.entries}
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
