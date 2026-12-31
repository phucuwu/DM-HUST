import { ChartColumnBig } from 'lucide-react'
import { useEffect, useMemo, useState } from 'react'
import { Link, useSearchParams } from 'react-router'
import type { OccupancyMeasures } from '../../api/types'
import { housing, occupancyStatusLabel, pages, text } from '../../shared/messages'
import { ErrorState } from '../../shared/ui/ErrorState'
import { SelectField, StatusBadge } from '../../shared/ui/fields'
import { LoadingState } from '../../shared/ui/LoadingState'
import { paths } from '../auth/permissions'
import { useOccupancyReport } from './api'
import { cell, rowClass } from './helpers'
import { ReportTable, Table } from './shared'
import { EmptyState } from '../../shared/ui/EmptyState'
import { PageTitle } from '../../shared/ui/PageTitle'

const MEASURES: (keyof OccupancyMeasures)[] = ['totalBeds', 'reserved', 'physical', 'freeCapacity']
const show = (value: number | null) => (value === null ? '—' : String(value))

// Occupancy dashboard (AC-S1-F09-005-01 to 005-03). The backend scopes the buildings.
const occupancyTone: Record<string, 'success' | 'warning' | 'muted'> = {
  Available: 'success',
  UnderMaintenance: 'warning',
  Inactive: 'muted',
}

export function OccupancyPage() {
  const [params, setParams] = useSearchParams()
  const building = params.get('building') ?? ''
  const roomStatus = params.get('roomStatus') ?? ''
  const isUnfiltered = !building && !roomStatus

  const [buildingChoices, setBuildingChoices] = useState<string[] | null>(null)
  const [loadAllBuildings, setLoadAllBuildings] = useState(false)

  const report = useOccupancyReport(building || undefined, roomStatus || undefined)
  // Building choices come from the unfiltered snapshot, so no label is typed by hand.
  // Only fetch it when the user opens the building filter on a cold filtered URL.
  const needsAll = !isUnfiltered && buildingChoices === null && loadAllBuildings
  const all = useOccupancyReport(undefined, undefined, needsAll)

  useEffect(() => {
    const snapshot = isUnfiltered ? report.data : all.data
    if (snapshot && snapshot.source !== 'UNAVAILABLE') {
      setBuildingChoices(snapshot.buildings.map((b) => b.building))
    }
  }, [isUnfiltered, report.data, all.data])

  const buildingOptions = useMemo(() => {
    const list =
      buildingChoices ??
      (isUnfiltered ? report.data : all.data)?.buildings.map((b) => b.building) ??
      report.data?.buildings.map((b) => b.building) ??
      []
    return Object.fromEntries(list.map((b) => [b, b]))
  }, [buildingChoices, isUnfiltered, report.data, all.data])

  const update = (key: string, value: string) => {
    const next = new URLSearchParams(params)
    if (value) next.set(key, value)
    else next.delete(key)
    next.delete('page')
    setParams(next)
  }

  const measureHead = MEASURES.map((m) => text.home.occupancy[m])

  return (
    <section>
      <div className="flex flex-wrap items-center gap-3">
        <PageTitle icon={ChartColumnBig} kind="occupancy">{housing.occupancy.title}</PageTitle>
        {report.data?.source === 'SYNTHETIC_DEV_ONLY' && <StatusBadge tone="warning">{text.home.occupancy.sample}</StatusBadge>}
      </div>
      <div className="mt-4 grid grid-cols-1 gap-3 rounded-xl border border-border-strong bg-surface p-4 sm:grid-cols-2">
        <SelectField
          label={housing.field.building}
          options={buildingOptions}
          value={building}
          onFocus={() => setLoadAllBuildings(true)}
          onPointerDown={() => setLoadAllBuildings(true)}
          onChange={(e) => update('building', e.target.value)}
        />
        <SelectField label={housing.occupancy.roomStatus} options={occupancyStatusLabel} value={roomStatus} onChange={(e) => update('roomStatus', e.target.value)} />
      </div>
      <div className="mt-5 grid grid-cols-1 gap-6">
        {report.isPending ? (
          <LoadingState />
        ) : report.isError ? (
          <ErrorState title={pages.common.loadFailed} detail={text.checkNetwork} onRetry={() => void report.refetch()} />
        ) : report.data.source === 'UNAVAILABLE' ? (
          <EmptyState>{text.home.occupancy.unavailable}</EmptyState>
        ) : (
          <>
            <div className="min-w-0">
              <h2 className="mb-2 text-sm font-medium text-muted">{housing.occupancy.buildings}</h2>
              {report.data.buildings.length === 0 ? (
                <EmptyState>{housing.empty}</EmptyState>
              ) : (
                <Table head={[housing.field.building, ...measureHead]}>
                  {report.data.buildings.map((b) => (
                    <tr key={b.building} className={rowClass}>
                      <td className={`${cell} font-medium`}>{b.building}</td>
                      {MEASURES.map((m) => (
                        <td key={m} className={`${cell} tabular-nums`}>
                          {show(b[m])}
                        </td>
                      ))}
                    </tr>
                  ))}
                </Table>
              )}
            </div>
            <div className="min-w-0">
              <h2 className="mb-2 text-sm font-medium text-muted">{housing.occupancy.rooms}</h2>
              {report.data.rooms.length === 0 ? (
                <EmptyState>{housing.empty}</EmptyState>
              ) : (
                <ReportTable
                  key={`${roomStatus}:${building}`}
                  rows={report.data.rooms}
                  head={[housing.field.building, housing.field.floor, housing.field.roomNumber, housing.field.status, housing.field.roomType, ...measureHead, housing.occupancy.allocatable]}
                >
                  {(r) => (
                    <tr key={`${r.building}-${r.roomNumber}`} className={rowClass}>
                      <td className={cell}>{r.building}</td>
                      <td className={`${cell} tabular-nums`}>{r.floor}</td>
                      <td className={cell}>
                        {r.roomId ? (
                          <Link to={paths.room(r.roomId)} className="font-medium text-primary hover:underline">
                            {r.roomNumber}
                          </Link>
                        ) : (
                          r.roomNumber
                        )}
                      </td>
                      <td className={cell}>
                        <StatusBadge tone={occupancyTone[r.roomStatus]}>{occupancyStatusLabel[r.roomStatus]}</StatusBadge>
                      </td>
                      <td className={`${cell} whitespace-nowrap`}>{r.roomType ?? '—'}</td>
                      {MEASURES.map((m) => (
                        <td key={m} className={`${cell} tabular-nums`}>
                          {show(r[m])}
                        </td>
                      ))}
                      <td className={cell}>
                        {r.allocatableNow === null ? '—' : r.allocatableNow ? housing.occupancy.yes : housing.occupancy.no}
                      </td>
                    </tr>
                  )}
                </ReportTable>
              )}
            </div>
          </>
        )}
      </div>
    </section>
  )
}
