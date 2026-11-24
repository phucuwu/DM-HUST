import { profileStatusLabel, text } from '../../shared/messages'
import { useCurrentUser } from './useAuth'

const badgeTone = {
  NOT_SUBMITTED: 'bg-background text-muted',
  PENDING: 'bg-warning-bg text-warning',
  APPROVED: 'bg-success-bg text-success',
  REJECTED: 'bg-danger-bg text-danger',
} as const

// Profile state in words (AC-S1-F06-002-07). The form comes with the profile feature.
export function ProfileStatusPage() {
  const user = useCurrentUser()
  const status = user.profileStatus ?? 'NOT_SUBMITTED'

  return (
    <section className="max-w-xl">
      <h1 className="text-lg font-semibold">{text.profileStatus.title}</h1>
      <div className="mt-5 rounded-xl border border-border-strong bg-surface p-5 sm:p-6">
        <span className={`inline-flex h-6 items-center gap-1.5 rounded-full px-2.5 text-xs font-medium ${badgeTone[status]}`}>
          <span className="size-1.5 rounded-full bg-current" aria-hidden />
          {profileStatusLabel[status]}
        </span>
        <p className="mt-3 text-sm">{text.profileStatus[status]}</p>
        {status !== 'APPROVED' && <p className="mt-4 text-xs text-muted">{text.profileStatus.formLater}</p>}
      </div>
    </section>
  )
}
