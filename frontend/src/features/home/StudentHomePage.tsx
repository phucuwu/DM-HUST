import { BedDouble } from 'lucide-react'
import { formatDate } from '../../shared/format'
import { pages, text } from '../../shared/messages'
import { ErrorState } from '../../shared/ui/ErrorState'
import { Notice } from '../../shared/ui/form'
import { Link } from 'react-router'
import { paths } from '../auth/permissions'
import { useCurrentUser } from '../auth/useAuth'
import { useStudentHome } from './api'

function Skeleton() {
  return (
    <div role="status" className="grid gap-4">
      {[0, 1].map((i) => (
        <div key={i} className="rounded-xl border border-border-strong bg-surface p-6" aria-hidden>
          <div className="h-3 w-24 animate-pulse rounded bg-background" />
          <div className="mt-4 h-7 w-40 animate-pulse rounded bg-background" />
          <div className="mt-3 h-3 w-2/3 animate-pulse rounded bg-background" />
        </div>
      ))}
      <span className="sr-only">{text.loading}</span>
    </div>
  )
}

// Own profile summary and room state from getStudentHome (AC-S1-F06-004-03, 004-05).
export function StudentHomePage() {
  const user = useCurrentUser()
  const home = useStudentHome()

  return (
    <>
      <h1 className="mb-5 text-lg font-semibold">{text.home.title}</h1>
      <div className="grid max-w-2xl gap-4">
        {home.isPending ? (
          <Skeleton />
        ) : home.isError ? (
          <ErrorState title={text.home.homeLoadFailed} detail={text.home.loadFailedDetail} onRetry={() => void home.refetch()} />
        ) : (
          <>
            {home.data.adminChangeNotice && (
              <Notice tone="info">
                {text.home.adminChanged(formatDate(home.data.adminChangeNotice.changedAt))}{' '}
                <Link to={paths.history} className="font-medium text-primary hover:underline">
                  {pages.profile.viewHistory}
                </Link>
              </Notice>
            )}

            <section aria-labelledby="room-title" className="rounded-xl border border-border-strong bg-surface p-5 sm:p-6">
              <h2 id="room-title" className="text-sm font-medium text-muted">
                {text.home.roomTitle}
              </h2>
              <div className="mt-3 flex items-start gap-3">
                <span className="grid size-10 shrink-0 place-items-center rounded-xl bg-background text-muted">
                  <BedDouble className="size-5" aria-hidden />
                </span>
                <div>
                  <p className="font-semibold">{text.home.unassigned}</p>
                  <p className="mt-1 text-sm text-muted">{text.home.unassignedDetail}</p>
                </div>
              </div>
            </section>

            <section aria-labelledby="profile-title" className="rounded-xl border border-border-strong bg-surface p-5 sm:p-6">
              <h2 id="profile-title" className="text-sm font-medium text-muted">
                {text.profileStatus.title}
              </h2>
              <p className="mt-3 break-words font-semibold">{home.data.profile.fullName ?? user.email}</p>
              <p className="text-sm text-muted tabular-nums">
                {text.home.student} {home.data.profile.studentId ?? text.emptyValue}
              </p>
              <p className="mt-1 break-all text-sm text-muted">{user.email}</p>
            </section>
          </>
        )}
      </div>
    </>
  )
}
