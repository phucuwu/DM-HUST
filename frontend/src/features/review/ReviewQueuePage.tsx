import { useQueryClient } from '@tanstack/react-query'
import { ChevronDown, ClipboardCheck } from 'lucide-react'
import { useState } from 'react'
import { ErrorCode, isApiError } from '../../api/errors'
import type { StudentProfile } from '../../api/types'
import { formatDate } from '../../shared/format'
import { enrollmentLabel, fieldLabel, genderLabel, messageFor, pages, text } from '../../shared/messages'
import { ConfirmDialog } from '../../shared/ui/Dialog'
import { ErrorState } from '../../shared/ui/ErrorState'
import { Field } from '../../shared/ui/Field'
import { Pager } from '../../shared/ui/fields'
import { Notice } from '../../shared/ui/form'
import { LoadingState } from '../../shared/ui/LoadingState'
import { approveProfile, rejectProfile, reviewKey, useReviewQueue } from './api'
import { EmptyState } from '../../shared/ui/EmptyState'
import { PageTitle } from '../../shared/ui/PageTitle'

type Pending = { kind: 'approve' | 'reject'; profile: StudentProfile } | null

// Housing Manager review queue (AC-S1-F07-005-01 to 005-04).
export function ReviewQueuePage() {
  const queryClient = useQueryClient()
  const [page, setPage] = useState(0)
  const queue = useReviewQueue(page)
  const [open, setOpen] = useState<string | null>(null)
  const [pending, setPending] = useState<Pending>(null)
  const [busy, setBusy] = useState(false)
  const [notice, setNotice] = useState<{ tone: 'success' | 'danger'; text: string } | null>(null)

  const refresh = () => Promise.all([
    queryClient.invalidateQueries({ queryKey: reviewKey }),
    queryClient.invalidateQueries({ queryKey: ['student-profiles', 'pending', 'count'] }),
  ])

  const decide = async (reason: string) => {
    if (!pending || busy) return
    setBusy(true)
    const { kind, profile } = pending
    try {
      if (kind === 'approve') await approveProfile(profile.accountId, profile.version)
      else await rejectProfile(profile.accountId, profile.version, reason)
      setNotice({ tone: 'success', text: kind === 'approve' ? pages.review.approved : pages.review.rejected })
      setOpen(null)
    } catch (cause) {
      const code = isApiError(cause) ? cause.code : ErrorCode.UNKNOWN
      const conflict = code === ErrorCode.PROFILE_VERSION_CONFLICT || code === ErrorCode.PROFILE_STATE_CONFLICT
      setNotice({ tone: 'danger', text: conflict ? pages.review.conflict : messageFor(code) })
    } finally {
      setBusy(false)
      setPending(null)
      await refresh()
    }
  }

  return (
    <section className="max-w-3xl">
      <PageTitle icon={ClipboardCheck} kind="students">{pages.review.title}</PageTitle>
      <div className="mt-5 grid gap-4">
        {notice && <Notice tone={notice.tone}>{notice.text}</Notice>}
        {queue.isPending ? (
          <LoadingState />
        ) : queue.isError ? (
          <ErrorState title={pages.common.loadFailed} detail={text.checkNetwork} onRetry={() => void queue.refetch()} />
        ) : queue.data.items.length === 0 ? (
          <EmptyState>{pages.review.empty}</EmptyState>
        ) : (
          <>
            <ul className="grid gap-3">
              {queue.data.items.map((p) => {
                const expanded = open === p.accountId
                return (
                  <li key={p.accountId} className="rounded-xl border border-border-strong bg-surface">
                    <button
                      type="button"
                      aria-expanded={expanded}
                      onClick={() => setOpen(expanded ? null : p.accountId)}
                      className="flex w-full items-center gap-3 p-4 text-left"
                    >
                      <span className="min-w-0 flex-1">
                        <span className="block break-words font-medium">{p.fullName}</span>
                        <span className="block text-sm text-muted tabular-nums">
                          {p.studentId} · {pages.common.submittedAt} {formatDate(p.submittedAt)}
                        </span>
                      </span>
                      <ChevronDown className={`size-4 shrink-0 text-muted transition-transform ${expanded ? 'rotate-180' : ''}`} aria-hidden />
                    </button>
                    {expanded && (
                      <div className="border-t border-border-strong p-4">
                        <dl className="grid grid-cols-1 gap-x-4 gap-y-3 sm:grid-cols-2">
                          <Field label={fieldLabel.studentId} value={p.studentId} />
                          <Field label={fieldLabel.fullName} value={p.fullName} />
                          <Field label={fieldLabel.email} value={p.email} />
                          <Field label={fieldLabel.phone} value={p.phone} />
                          <Field label={fieldLabel.faculty} value={p.faculty} />
                          <Field label={fieldLabel.academicProgram} value={p.academicProgram} />
                          <Field label={fieldLabel.enrollmentStatus} value={p.enrollmentStatus && enrollmentLabel[p.enrollmentStatus]} />
                          <Field label={fieldLabel.gender} value={p.gender && genderLabel[p.gender]} />
                        </dl>
                        <div className="mt-4 flex flex-wrap gap-2">
                          <button
                            type="button"
                            onClick={() => setPending({ kind: 'approve', profile: p })}
                            className="h-10 rounded-xl bg-primary bg-brand px-4 text-sm font-medium text-primary-foreground transition-[filter] hover:brightness-110"
                          >
                            {pages.review.approve}
                          </button>
                          <button
                            type="button"
                            onClick={() => setPending({ kind: 'reject', profile: p })}
                            className="h-10 rounded-xl bg-danger-bg px-4 text-sm font-medium text-danger hover:bg-danger-bg-hover"
                          >
                            {pages.review.reject}
                          </button>
                        </div>
                      </div>
                    )}
                  </li>
                )
              })}
            </ul>
            <Pager page={page} totalPages={queue.data.totalPages} onPage={setPage} />
          </>
        )}
      </div>

      {pending && (
        <ConfirmDialog
          title={pending.kind === 'approve' ? pages.review.approveTitle : pages.review.rejectTitle}
          detail={pending.kind === 'approve' ? pages.review.approveDetail : `${pending.profile.fullName} · ${pending.profile.studentId}`}
          confirmLabel={pending.kind === 'approve' ? pages.review.approve : pages.review.reject}
          danger={pending.kind === 'reject'}
          reasonLabel={pending.kind === 'reject' ? pages.common.reason : undefined}
          busy={busy}
          onConfirm={(reason) => void decide(reason)}
          onClose={() => setPending(null)}
        />
      )}
    </section>
  )
}
