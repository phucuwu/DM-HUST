import { UserRound } from 'lucide-react'
import { Link } from 'react-router'
import type { ProfileStatus } from '../../api/types'
import { pages, profileStatusLabel, text } from '../../shared/messages'
import { ErrorState } from '../../shared/ui/ErrorState'
import { StatusBadge } from '../../shared/ui/fields'
import { Notice } from '../../shared/ui/form'
import { LoadingState } from '../../shared/ui/LoadingState'
import { paths } from '../auth/permissions'
import { useCurrentUser } from '../auth/useAuth'
import { useOwnProfile } from './api'
import { ProfileForm } from './ProfileForm'
import { ProfileView } from './ProfileView'
import { PageTitle } from '../../shared/ui/PageTitle'

const tone = { NOT_SUBMITTED: 'muted', PENDING: 'warning', APPROVED: 'success', REJECTED: 'danger' } as const

// One page for the whole profile life: form before approval, view after (AC-S1-F06-002-07, S1-F07).
export function ProfilePage() {
  const user = useCurrentUser()
  const profile = useOwnProfile()
  const status: ProfileStatus = user.profileStatus ?? 'NOT_SUBMITTED'

  return (
    <section className="max-w-3xl">
      <div className="flex flex-wrap items-center gap-3">
        <PageTitle icon={UserRound} kind="students">{text.profileStatus.title}</PageTitle>
        <StatusBadge tone={tone[status]}>{profileStatusLabel[status]}</StatusBadge>
      </div>

      <div className="mt-5 grid gap-4">
        {profile.isPending ? (
          <LoadingState />
        ) : profile.isError ? (
          <ErrorState title={pages.common.loadFailed} detail={text.checkNetwork} onRetry={() => void profile.refetch()} />
        ) : status === 'APPROVED' && profile.data ? (
          <ProfileView profile={profile.data} />
        ) : (
          <>
            {status === 'REJECTED' && profile.data?.rejectionReason && (
              <Notice tone="danger">
                <p className="font-medium">{pages.profile.rejectedReason}</p>
                <p className="mt-0.5 text-foreground/80">{profile.data.rejectionReason}</p>
              </Notice>
            )}
            <p className="text-sm text-muted">{status === 'NOT_SUBMITTED' ? pages.profile.notSubmittedNote : text.profileStatus[status]}</p>
            <div className="rounded-xl border border-border-strong bg-surface p-5 sm:p-6">
              <ProfileForm key={profile.data?.version ?? 0} profile={profile.data ?? null} />
            </div>
            {profile.data && (
              <Link to={paths.history} className="w-fit text-sm font-medium text-primary hover:underline">
                {pages.profile.viewHistory}
              </Link>
            )}
          </>
        )}
      </div>
    </section>
  )
}
