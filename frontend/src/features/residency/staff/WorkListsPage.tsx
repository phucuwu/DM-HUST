import { TriangleAlert } from 'lucide-react'
import { useSearchParams } from 'react-router'
import { residency } from '../../../shared/messages'
import { PageTitle } from '../../../shared/ui/PageTitle'
import { card } from '../../applications/helpers'
import { FilterTabs } from '../../applications/staff/FilterTabs'
import { useOverstays, useReviewList } from '../api'
import { roomText, usePageParam } from '../helpers'
import { PagedList } from '../PagedList'
import { AssignmentTable } from './Labels'

const t = residency.workLists

interface ListProps {
  page: number
  onPage: (page: number) => void
}

function Review({ path, ...paging }: ListProps & { path: 'no-show-review' | 'enrollment-review' }) {
  return (
    <PagedList query={useReviewList(path, paging.page)} empty={t.empty} {...paging}>
      {(items) => <AssignmentTable items={items} />}
    </PagedList>
  )
}

function Overstays(paging: ListProps) {
  return (
    <PagedList query={useOverstays(paging.page)} empty={t.empty} {...paging}>
      {(items) => (
        <ul className="grid gap-4">
          {items.map((c) => (
            <li key={c.room.roomId} className={`min-w-0 ${card}`}>
              <h2 className="font-medium">{roomText(c.room)}</h2>
              <h3 className="mb-2 mt-4 text-sm text-muted">{t.overstaying}</h3>
              <AssignmentTable items={c.overstaying} />
              <h3 className="mb-2 mt-4 text-sm text-muted">{t.blocked}</h3>
              <AssignmentTable items={c.conflicting} />
            </li>
          ))}
        </ul>
      )}
    </PagedList>
  )
}

const LISTS = ['no-show', 'overstay', 'enrollment'] as const
type List = (typeof LISTS)[number]

// What staff have to look into (AC-S2-F24-009-01 to 009-03).
export function WorkListsPage() {
  const [params, setParams] = useSearchParams()
  const [page, onPage] = usePageParam()
  const list: List = LISTS.find((l) => l === params.get('list')) ?? 'no-show'
  const hint = { 'no-show': t.noShowHint, overstay: t.overstayHint, enrollment: t.enrollmentHint }[list]
  return (
    <section>
      <PageTitle icon={TriangleAlert} kind="occupancy">
        {residency.nav.workLists}
      </PageTitle>
      <div className="mt-5 grid gap-4">
        <div className="rounded-xl border border-border-strong bg-surface p-4">
          <FilterTabs label={t.label} options={{ 'no-show': t.noShow, overstay: t.overstay, enrollment: t.enrollment }} value={list} onChange={(l) => setParams({ list: l })} />
        </div>
        <p className="text-sm text-muted">{hint}</p>
        {list === 'overstay' ? <Overstays page={page} onPage={onPage} /> : <Review key={list} path={list === 'no-show' ? 'no-show-review' : 'enrollment-review'} page={page} onPage={onPage} />}
      </div>
    </section>
  )
}
