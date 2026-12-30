import { BedDouble } from 'lucide-react'
import { formatDate } from '../../shared/format'
import type { ProfileStatus } from '../../api/types'
import { fieldLabel, pages, profileStatusLabel, text } from '../../shared/messages'
import { StatusBadge } from '../../shared/ui/fields'
import { ErrorState } from '../../shared/ui/ErrorState'
import { Notice } from '../../shared/ui/form'
import { Link } from 'react-router'
import { paths } from '../auth/permissions'
import { useCurrentUser } from '../auth/useAuth'
import { useStudentHome } from './api'
import { IconTile } from '../../shared/ui/IconTile'
import { HomeBanner } from '../../shared/ui/HomeBanner'
import { displayName } from '../../shared/displayName'

const statusTone: Record<ProfileStatus, 'muted' | 'warning' | 'success' | 'danger'> = {
  NOT_SUBMITTED: 'muted',
  PENDING: 'warning',
  APPROVED: 'success',
  REJECTED: 'danger',
}

function initials(name: string) {
  if (name.includes('@')) return name.charAt(0).toUpperCase()
  const parts = name.trim().split(/\s+/)
  return ((parts.length > 1 ? parts[parts.length - 2].charAt(0) : '') + parts[parts.length - 1].charAt(0)).toUpperCase()
}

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
  const name = home.data?.profile.fullName ?? user.email
  const status = home.data?.profile.profileStatus ?? null
  const assigned = home.data?.room.state === 'ASSIGNED'

  return (
    <>
      <div className="mb-6 max-w-3xl">
        <HomeBanner greeting={text.home.hello(displayName(user))} title={text.home.title} />
      </div>
      <div className="grid max-w-3xl grid-cols-1 gap-4">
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

            <section aria-labelledby="room-title" className="flex items-center gap-4 rounded-xl border border-border-strong bg-surface p-5">
              <IconTile icon={BedDouble} kind="rooms" />
              <div className="min-w-0">
                <h2 id="room-title" className="sr-only">
                  {text.home.roomTitle}
                </h2>
                <p className="font-medium">{assigned ? text.home.assigned : text.home.unassigned}</p>
                <p className="text-sm text-muted">{assigned ? text.home.assignedDetail : text.home.unassignedDetail}</p>
                <Link to={paths.myRoom} className="mt-1 inline-block text-sm font-medium text-primary hover:underline">
                  {text.home.openMyRoom}
                </Link>
              </div>
            </section>

            <section aria-labelledby="profile-title" className="rounded-xl border border-border-strong bg-surface p-5 sm:p-6">
              <h2 id="profile-title" className="sr-only">
                {text.profileStatus.title}
              </h2>
              <div className="flex flex-wrap items-center gap-4">
                <span className="grid size-14 shrink-0 place-items-center rounded-full bg-primary-light text-lg font-semibold text-primary" aria-hidden>
                  {initials(name)}
                </span>
                <div className="min-w-0 flex-1">
                  <p className="break-words text-lg font-semibold">{name}</p>
                  <p className="text-sm text-muted tabular-nums">
                    {text.home.student} {home.data.profile.studentId ?? text.emptyValue}
                  </p>
                  {status && (
                    <span className="mt-2 block sm:hidden">
                      <StatusBadge tone={statusTone[status]}>{profileStatusLabel[status]}</StatusBadge>
                    </span>
                  )}
                </div>
                {status && (
                  <span className="hidden sm:block">
                    <StatusBadge tone={statusTone[status]}>{profileStatusLabel[status]}</StatusBadge>
                  </span>
                )}
              </div>
              <dl className="mt-5 border-t border-border-strong pt-5 text-sm">
                <dt className="text-muted">{fieldLabel.email}</dt>
                <dd className="mt-0.5 break-all">{user.email}</dd>
              </dl>
              <Link to={paths.profile} className="mt-5 inline-flex h-11 items-center justify-center rounded-xl border border-border-strong bg-surface px-4 text-sm font-medium hover:bg-item-hover">
                {text.home.viewProfile}
              </Link>
            </section>
          </>
        )}
      </div>
    </>
  )
}
