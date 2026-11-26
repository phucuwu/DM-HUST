import { FilePen } from 'lucide-react'
import { useQueryClient } from '@tanstack/react-query'
import { useState } from 'react'
import { ErrorCode, isApiError } from '../../api/errors'
import type { CorrectionRequest } from '../../api/types'
import { formatDate } from '../../shared/format'
import { fieldLabel, messageFor, pages, text } from '../../shared/messages'
import { ConfirmDialog } from '../../shared/ui/Dialog'
import { ErrorState } from '../../shared/ui/ErrorState'
import { Pager } from '../../shared/ui/fields'
import { Notice } from '../../shared/ui/form'
import { LoadingState } from '../../shared/ui/LoadingState'
import { valueText } from '../profile/valueText'
import { approveCorrection, correctionQueueKey, rejectCorrection, useCorrectionQueue } from './api'
import { EmptyState } from '../../shared/ui/EmptyState'
import { PageTitle } from '../../shared/ui/PageTitle'

type Pending = { kind: 'approve' | 'reject'; request: CorrectionRequest } | null

// System Administrator correction queue (AC-S1-F07-006-01 to 006-04).
export function CorrectionQueuePage() {
  const queryClient = useQueryClient()
  const [page, setPage] = useState(0)
  const queue = useCorrectionQueue(page)
  const [pending, setPending] = useState<Pending>(null)
  const [busy, setBusy] = useState(false)
  const [notice, setNotice] = useState<{ tone: 'success' | 'danger'; text: string } | null>(null)

  const decide = async (reason: string) => {
    if (!pending || busy) return
    setBusy(true)
    const { kind, request } = pending
    try {
      if (kind === 'approve') await approveCorrection(request.requestId)
      else await rejectCorrection(request.requestId, reason)
      setNotice({ tone: 'success', text: kind === 'approve' ? pages.corrections.approved : pages.corrections.rejected })
    } catch (cause) {
      const code = isApiError(cause) ? cause.code : ErrorCode.UNKNOWN
      setNotice({
        tone: 'danger',
        text:
          code === ErrorCode.EMAIL_ALREADY_USED
            ? pages.corrections.emailUsed
            : code === ErrorCode.CORRECTION_REQUEST_STATE_CONFLICT
              ? pages.corrections.conflict
              : messageFor(code),
      })
    } finally {
      setBusy(false)
      setPending(null)
      await Promise.all([
        queryClient.invalidateQueries({ queryKey: correctionQueueKey }),
        queryClient.invalidateQueries({ queryKey: ['correction-requests', 'open', 'count'] }),
      ])
    }
  }

  return (
    <section className="max-w-3xl">
      <PageTitle icon={FilePen} kind="students">{pages.corrections.title}</PageTitle>
      <div className="mt-5 grid gap-4">
        {notice && <Notice tone={notice.tone}>{notice.text}</Notice>}
        {queue.isPending ? (
          <LoadingState />
        ) : queue.isError ? (
          <ErrorState title={pages.common.loadFailed} detail={text.checkNetwork} onRetry={() => void queue.refetch()} />
        ) : queue.data.items.length === 0 ? (
          <EmptyState>{pages.corrections.empty}</EmptyState>
        ) : (
          <>
            <ul className="grid gap-3">
              {queue.data.items.map((r) => (
                <li key={r.requestId} className="rounded-xl border border-border-strong bg-surface p-4">
                  <div className="flex flex-wrap items-baseline justify-between gap-2">
                    <p className="break-words font-medium">
                      {r.fullName} <span className="text-sm font-normal text-muted tabular-nums">· {r.studentId}</span>
                    </p>
                    <span className="text-xs text-muted">{formatDate(r.submittedAt)}</span>
                  </div>
                  <dl className="mt-3 grid gap-1 text-sm">
                    {Object.entries(r.changes).map(([field, value]) => (
                      <div key={field} className="flex flex-wrap gap-x-2">
                        <dt className="text-muted">{fieldLabel[field]}:</dt>
                        <dd className="break-words">{valueText(field, value)}</dd>
                      </div>
                    ))}
                  </dl>
                  <p className="mt-2 break-words text-sm">
                    <span className="text-muted">{pages.common.reason}: </span>
                    {r.reason}
                  </p>
                  <div className="mt-4 flex flex-wrap gap-2">
                    <button
                      type="button"
                      onClick={() => setPending({ kind: 'approve', request: r })}
                      className="h-10 rounded-xl bg-primary bg-brand px-4 text-sm font-medium text-primary-foreground transition-[filter] hover:brightness-110"
                    >
                      {pages.corrections.approve}
                    </button>
                    <button
                      type="button"
                      onClick={() => setPending({ kind: 'reject', request: r })}
                      className="h-10 rounded-xl bg-danger-bg px-4 text-sm font-medium text-danger hover:bg-danger-bg-hover"
                    >
                      {pages.corrections.reject}
                    </button>
                  </div>
                </li>
              ))}
            </ul>
            <Pager page={page} totalPages={queue.data.totalPages} onPage={setPage} />
          </>
        )}
      </div>

      {pending && (
        <ConfirmDialog
          title={pending.kind === 'approve' ? pages.corrections.approveTitle : pages.corrections.rejectTitle}
          detail={pending.kind === 'approve' ? pages.corrections.approveDetail : `${pending.request.fullName} · ${pending.request.studentId}`}
          confirmLabel={pending.kind === 'approve' ? pages.corrections.approve : pages.corrections.reject}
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
