import { ClipboardCheck, FilePen, type LucideIcon } from 'lucide-react'
import type { UseQueryResult } from '@tanstack/react-query'
import { displayName } from '../../shared/displayName'
import { roleLabel, text } from '../../shared/messages'
import { useCurrentUser } from '../auth/useAuth'
import { useOpenCorrectionCount, usePendingProfileCount } from './api'

function CountBlock({ icon: Icon, label, query }: { icon: LucideIcon; label: string; query: UseQueryResult<number> }) {
  return (
    <section className="rounded-xl border border-border-strong bg-surface p-5">
      <span className="grid size-10 place-items-center rounded-xl bg-primary-light text-primary">
        <Icon className="size-5" aria-hidden />
      </span>
      <h2 className="mt-4 text-sm text-muted">{label}</h2>
      {query.isPending ? (
        <div role="status" className="mt-2 h-8 w-16 animate-pulse rounded bg-background">
          <span className="sr-only">{text.loading}</span>
        </div>
      ) : query.isError ? (
        <p className="mt-2 text-sm text-muted">
          {text.home.countLoadFailed}{' '}
          <button type="button" onClick={() => void query.refetch()} className="font-medium text-primary hover:underline">
            {text.retry}
          </button>
        </p>
      ) : (
        <p className="mt-1 text-3xl font-semibold tabular-nums">{query.data}</p>
      )}
    </section>
  )
}

// Greeting, roles and one block per role (AC-S1-F06-004-04, 004-06, 004-07).
// The Accommodation Staff occupancy block (004-08) waits on OPEN-F06-5.
export function StaffHomePage() {
  const user = useCurrentUser()
  const isManager = user.roles.includes('HOUSING_MANAGER')
  const isAdmin = user.roles.includes('SYSTEM_ADMINISTRATOR')
  const pending = usePendingProfileCount(isManager)
  const corrections = useOpenCorrectionCount(isAdmin)

  const blocks = user.roles.flatMap((role) => {
    if (role === 'HOUSING_MANAGER') return [<CountBlock key={role} icon={ClipboardCheck} label={text.home.pendingProfiles} query={pending} />]
    if (role === 'SYSTEM_ADMINISTRATOR') return [<CountBlock key={role} icon={FilePen} label={text.home.openCorrections} query={corrections} />]
    return []
  })

  return (
    <>
      <p className="text-sm text-muted">{text.home.hello(displayName(user))}</p>
      <h1 className="mt-1 text-lg font-semibold">{text.home.title}</h1>
      <p className="mt-2 text-sm">
        <span className="text-muted">{text.home.yourRoles}: </span>
        {user.roles.map((role) => roleLabel[role]).join(', ')}
      </p>
      {blocks.length > 0 && <div className="mt-6 grid grid-cols-1 gap-4 sm:grid-cols-2">{blocks}</div>}
    </>
  )
}
