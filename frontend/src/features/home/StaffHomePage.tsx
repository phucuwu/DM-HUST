import { ArrowUpRight, ClipboardCheck, FilePen, type LucideIcon } from 'lucide-react'
import type { UseQueryResult } from '@tanstack/react-query'
import { displayName } from '../../shared/displayName'
import { roleLabel, text } from '../../shared/messages'
import { Link } from 'react-router'
import { PROFILE_REVIEWER, paths } from '../auth/permissions'
import { useCurrentUser } from '../auth/useAuth'
import { useOpenCorrectionCount, usePendingProfileCount } from './api'
import { OccupancyBlock } from './OccupancyBlock'

function CountBlock({ icon: Icon, label, query, to }: { icon: LucideIcon; label: string; query: UseQueryResult<number>; to: string }) {
  return (
    <Link to={to} className="group flex flex-col rounded-xl border border-border-strong bg-surface p-5 transition-colors hover:bg-item-hover">
      <span className="flex items-center justify-between">
        <span className="grid size-10 place-items-center rounded-xl bg-primary-light text-primary">
          <Icon className="size-5" aria-hidden />
        </span>
        <ArrowUpRight className="size-4 text-muted group-hover:text-foreground" aria-hidden />
      </span>
      <h2 className="mt-4 text-sm text-muted">{label}</h2>
      {query.isPending ? (
        <div role="status" className="mt-2 h-8 w-16 animate-pulse rounded bg-background">
          <span className="sr-only">{text.loading}</span>
        </div>
      ) : query.isError ? (
        <p className="mt-2 text-sm text-muted">
          {text.home.countLoadFailed}{' '}
          <button
            type="button"
            onClick={(e) => {
              e.preventDefault()
              void query.refetch()
            }}
            className="font-medium text-primary hover:underline"
          >
            {text.retry}
          </button>
        </p>
      ) : (
        <p className="mt-1 text-3xl font-semibold tabular-nums">{query.data}</p>
      )}
    </Link>
  )
}

// Greeting, roles and one block per role (AC-S1-F06-004-04, 004-06, 004-07, 004-08).
export function StaffHomePage() {
  const user = useCurrentUser()
  const isReviewer = user.roles.includes(PROFILE_REVIEWER)
  const isAdmin = user.roles.includes('SYSTEM_ADMINISTRATOR')
  const pending = usePendingProfileCount(isReviewer)
  const corrections = useOpenCorrectionCount(isAdmin)

  const blocks = user.roles.flatMap((role) => {
    if (role === PROFILE_REVIEWER) return [<CountBlock key={role} icon={ClipboardCheck} label={text.home.pendingProfiles} query={pending} to={paths.review} />]
    if (role === 'SYSTEM_ADMINISTRATOR') return [<CountBlock key={role} icon={FilePen} label={text.home.openCorrections} query={corrections} to={paths.corrections} />]
    if (role === 'ACCOMMODATION_STAFF') return [<OccupancyBlock key={role} />]
    return []
  })

  return (
    <>
      <p className="text-sm text-muted">{text.home.hello(displayName(user))}</p>
      <h1 className="mt-1 text-xl font-semibold">{text.home.title}</h1>
      <p className="mt-1 text-xs text-muted">
        {text.home.yourRoles}: {user.roles.map((role) => roleLabel[role]).join(', ')}
      </p>
      {blocks.length > 0 && <div className="mt-6 grid grid-cols-1 gap-4 sm:grid-cols-2">{blocks}</div>}
    </>
  )
}
