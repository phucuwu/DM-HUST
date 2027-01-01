import { BedDouble } from 'lucide-react'
import type { OccupancyMeasures } from '../../api/types'
import { text } from '../../shared/messages'
import { StatusBadge } from '../../shared/ui/fields'
import { Link } from 'react-router'
import { paths } from '../auth/permissions'
import { useOccupancyReport } from '../housing/api'
import { IconTile } from '../../shared/ui/IconTile'

const MEASURES: (keyof OccupancyMeasures)[] = ['totalBeds', 'reserved', 'physical', 'freeCapacity']

const show = (value: number | null) => (value === null ? '—' : String(value))

// Building totals from readOccupancy for Accommodation Staff (AC-S1-F06-004-08).
// The backend limits the buildings to the caller's assignments.
export function OccupancyBlock() {
  const occupancy = useOccupancyReport()

  return (
    <section className="rounded-xl border border-cat-2/15 bg-surface bg-linear-to-b from-cat-2/8 to-transparent to-40% p-5 sm:col-span-2">
      <div className="flex flex-wrap items-center gap-3">
        <IconTile icon={BedDouble} kind="occupancy" />
        <h2 className="text-sm font-medium">{text.home.occupancy.title}</h2>
        {occupancy.data?.source === 'SYNTHETIC_DEV_ONLY' && <StatusBadge tone="warning">{text.home.occupancy.sample}</StatusBadge>}
        <Link to={paths.occupancy} className="ml-auto text-sm font-medium text-primary hover:underline">
          {text.home.occupancy.details}
        </Link>
      </div>

      {occupancy.isPending ? (
        <div role="status" className="mt-4 h-24 animate-pulse rounded-lg bg-background">
          <span className="sr-only">{text.loading}</span>
        </div>
      ) : occupancy.isError ? (
        <p className="mt-4 text-sm text-muted">
          {text.home.countLoadFailed}{' '}
          <button type="button" onClick={() => void occupancy.refetch()} className="font-medium text-primary hover:underline">
            {text.retry}
          </button>
        </p>
      ) : occupancy.data.source === 'UNAVAILABLE' ? (
        <p className="mt-4 text-sm text-muted">{text.home.occupancy.unavailable}</p>
      ) : occupancy.data.buildings.length === 0 ? (
        <p className="mt-4 text-sm text-muted">{text.home.occupancy.noBuildings}</p>
      ) : (
        <div className="mt-4 overflow-x-auto">
          <table className="w-full min-w-[30rem] text-left text-sm">
            <thead className="text-xs text-muted">
              <tr>
                <th className="py-2 pr-4 font-medium">{text.home.occupancy.building}</th>
                {MEASURES.map((m) => (
                  <th key={m} className="py-2 pr-4 text-right font-medium">
                    {text.home.occupancy[m]}
                  </th>
                ))}
              </tr>
            </thead>
            <tbody>
              {occupancy.data.buildings.map((b) => (
                <tr key={b.building} className="border-t border-border-strong">
                  <td className="py-2.5 pr-4 font-medium">{b.building}</td>
                  {MEASURES.map((m) => (
                    <td
                      key={m}
                      className={`py-2.5 pr-4 text-right tabular-nums last:pr-0 ${
                        m === 'freeCapacity' ? `font-semibold ${b[m] === 0 ? 'text-danger' : ''}` : ''
                      }`}
                    >
                      {show(b[m])}
                    </td>
                  ))}
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </section>
  )
}
