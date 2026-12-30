import { LogIn } from 'lucide-react'
import { useLocation, useSearchParams } from 'react-router'
import type { AssignmentStatus } from '../../../api/types'
import { residency } from '../../../shared/messages'
import { SelectField } from '../../../shared/ui/fields'
import { PageTitle } from '../../../shared/ui/PageTitle'
import { FilterTabs } from '../../applications/staff/FilterTabs'
import { useBuildings } from '../../housing/api'
import { useAssignments, useBuildingRooms } from '../api'
import { Feedback, type FeedbackState } from '../Feedback'
import { usePageParam } from '../helpers'
import { PagedList } from '../PagedList'
import { AssignmentTable } from './Labels'

const t = residency.list
const NEWEST = 'startDate,desc'

// Assignments of the staff member's buildings (AC-S2-F24-004-01).
export function AssignmentsPage() {
  const [params, setParams] = useSearchParams()
  const [page, setPage] = usePageParam()
  const notice = (useLocation().state as { feedback?: FeedbackState } | null)?.feedback ?? null
  const asked = params.get('status') ?? 'ALL'
  const status = (asked in residency.status ? asked : 'ALL') as AssignmentStatus | 'ALL'
  const buildingId = params.get('building') ?? ''
  const roomId = params.get('room') ?? ''
  const sorts: Record<string, string> = { [NEWEST]: t.newestStart, 'startDate,asc': t.oldestStart, 'createdAt,desc': t.newestCreated }
  const sort = (params.get('sort') ?? '') in sorts ? params.get('sort')! : NEWEST
  const buildings = useBuildings({ page: 0, size: 100 })
  const rooms = useBuildingRooms(buildingId)
  const list = useAssignments({ buildingId: buildingId || undefined, roomId: roomId || undefined, status: status === 'ALL' ? undefined : status, sort }, page)

  // A new filter starts again at the first page; a new building clears the room.
  const filter = (name: string, value: string) => {
    const next = new URLSearchParams(params)
    next.set(name, value)
    if (name === 'building') next.delete('room')
    next.delete('page')
    setParams(next)
  }

  return (
    <section>
      <PageTitle icon={LogIn} kind="students">
        {residency.nav.assignments}
      </PageTitle>
      <div className="mt-5 grid gap-4">
        <Feedback state={notice} staff />
        <div className="grid gap-4 rounded-xl border border-border-strong bg-surface p-4">
          <FilterTabs label={residency.field.status} options={{ ALL: residency.all, ...residency.status }} value={status} onChange={(s) => filter('status', s)} />
          <div className="grid gap-4 sm:grid-cols-3">
            <SelectField
              label={residency.field.building}
              allowEmpty={false}
              options={{ '': residency.allBuildings, ...Object.fromEntries((buildings.data?.items ?? []).map((b) => [b.id, b.code])) }}
              value={buildingId}
              onChange={(e) => filter('building', e.target.value)}
            />
            <SelectField
              label={residency.field.room}
              allowEmpty={false}
              disabled={!buildingId}
              options={{ '': residency.allRooms, ...Object.fromEntries((rooms.data ?? []).map((r) => [r.id, r.roomNumber])) }}
              value={roomId}
              onChange={(e) => filter('room', e.target.value)}
            />
            <SelectField label={residency.field.sort} allowEmpty={false} options={sorts} value={sort} onChange={(e) => filter('sort', e.target.value)} />
          </div>
        </div>
        <PagedList query={list} page={page} onPage={setPage} empty={`${t.empty} ${residency.checkBuildings}`}>
          {(items, data) => (
            <>
              <p className="mb-2 text-sm text-muted">{t.total(data.totalElements)}</p>
              <AssignmentTable items={items} />
            </>
          )}
        </PagedList>
      </div>
    </section>
  )
}
