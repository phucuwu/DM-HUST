import { BedSingle } from 'lucide-react'
import { Link } from 'react-router'
import { residency } from '../../shared/messages'
import { PageTitle } from '../../shared/ui/PageTitle'
import { card } from '../applications/helpers'
import { paths } from '../auth/permissions'
import { useMyAssignments } from './api'
import { currentOf, roomText, stayDates, usePageParam } from './helpers'
import { OwnAssignment, OwnStatus } from './OwnAssignment'
import { PagedList } from './PagedList'

const t = residency.mine

// The current room first, every other stay below (AC-S2-F24-001-01, 001-02).
export function MyRoomPage() {
  const [page, setPage] = usePageParam()
  // Latest start first, so the current or next room is on the first page.
  const first = useMyAssignments(0)
  const list = useMyAssignments(page)
  const current = first.data && currentOf(first.data.items)

  return (
    <section className="max-w-3xl">
      <PageTitle icon={BedSingle} kind="rooms">
        {residency.nav.myRoom}
      </PageTitle>
      <div className="mt-5 grid gap-4">
        {current && <OwnAssignment key={current.id} assignment={current} />}
        <PagedList query={list} page={page} onPage={setPage} empty={t.none}>
          {(items) => {
            const others = items.filter((a) => a.id !== current?.id)
            return (
              <>
                {!current && <p className="mb-4 text-sm">{t.noCurrent}</p>}
                {others.length > 0 && (
                  <section aria-labelledby="others-title">
                    <h2 id="others-title" className="mb-3 font-medium">
                      {t.others}
                    </h2>
                    <ul className="grid gap-3">
                      {others.map((a) => (
                        <li key={a.id} className={card}>
                          <OwnStatus assignment={a} />
                          <Link to={paths.myAssignment(a.id)} className="mt-2 block font-medium text-primary hover:underline">
                            {roomText(a.room)}
                          </Link>
                          <p className="mt-1 text-sm text-muted">{stayDates(a)}</p>
                        </li>
                      ))}
                    </ul>
                  </section>
                )}
              </>
            )
          }}
        </PagedList>
      </div>
    </section>
  )
}
