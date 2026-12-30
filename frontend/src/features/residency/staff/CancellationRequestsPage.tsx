import { useQueryClient } from '@tanstack/react-query'
import { CalendarX } from 'lucide-react'
import { useCallback, useState } from 'react'
import { useSearchParams } from 'react-router'
import type { CancellationRequestStatus, StaffCancellationRequest } from '../../../api/types'
import { formatDateTime } from '../../../shared/format'
import { residency } from '../../../shared/messages'
import { StatusBadge } from '../../../shared/ui/fields'
import { PageTitle } from '../../../shared/ui/PageTitle'
import { FilterTabs } from '../../applications/staff/FilterTabs'
import { paths } from '../../auth/permissions'
import { button, cell, primary, rowClass } from '../../housing/helpers'
import { Table } from '../../housing/shared'
import { decideRequest, residencyKeys, useCancellationRequests } from '../api'
import { CommandDialog } from '../CommandDialog'
import { Feedback, type FeedbackState } from '../Feedback'
import { requestTone, roomText, stayDates, usePageParam } from '../helpers'
import { PagedList } from '../PagedList'
import { Student } from './Labels'

const t = residency.requests
const f = residency.field

// Students' cancellation requests, oldest first (AC-S2-F24-007-01, 007-02, 007-04).
export function CancellationRequestsPage() {
  const [params, setParams] = useSearchParams()
  const [page, setPage] = usePageParam()
  const asked = params.get('status') ?? 'PENDING'
  const status = (asked in residency.requestStatus ? asked : 'ALL') as CancellationRequestStatus | 'ALL'
  const list = useCancellationRequests(status === 'ALL' ? undefined : status, page)
  const queryClient = useQueryClient()
  const [chosen, setChosen] = useState<{ request: StaffCancellationRequest; decision: 'approve' | 'reject' } | null>(null)
  const [feedback, setFeedback] = useState<FeedbackState>(null)
  const close = useCallback(() => setChosen(null), [])

  const open = (request: StaffCancellationRequest, decision: 'approve' | 'reject') => {
    setFeedback(null)
    setChosen({ request, decision })
  }
  const finish = (state: FeedbackState) => {
    setChosen(null)
    setFeedback(state)
    void queryClient.invalidateQueries({ queryKey: residencyKeys.staff })
  }
  const approving = chosen?.decision === 'approve'

  return (
    <section>
      <PageTitle icon={CalendarX} kind="students">
        {residency.nav.requests}
      </PageTitle>
      <div className="mt-5 grid gap-4">
        <div className="rounded-xl border border-border-strong bg-surface p-4">
          <FilterTabs label={f.status} options={{ ...residency.requestStatus, ALL: residency.all }} value={status} onChange={(s) => setParams({ status: s })} />
        </div>
        <Feedback state={feedback} staff />
        <PagedList query={list} page={page} onPage={setPage} empty={t.empty}>
          {(items) => (
            <Table head={[f.student, f.room, f.stay, f.reason, f.submittedAt, f.status]}>
              {items.map((r) => (
                <tr key={r.id} className={rowClass}>
                  <td className={cell}>
                    <Student student={r.student} to={paths.assignment(r.assignmentId)} />
                  </td>
                  <td className={cell}>{roomText(r.room)}</td>
                  <td className={cell}>{stayDates(r)}</td>
                  <td className={`${cell} min-w-48 max-w-96 break-words`}>{r.reason}</td>
                  <td className={`${cell} whitespace-nowrap`}>{formatDateTime(r.submittedAt)}</td>
                  <td className={cell}>
                    {r.status === 'PENDING' ? (
                      <div className="flex gap-2">
                        <button type="button" className={primary} onClick={() => open(r, 'approve')}>
                          {t.approve}
                        </button>
                        <button type="button" className={`${button} whitespace-nowrap`} onClick={() => open(r, 'reject')}>
                          {t.reject}
                        </button>
                      </div>
                    ) : (
                      <>
                        <StatusBadge tone={requestTone[r.status]}>{residency.requestStatus[r.status]}</StatusBadge>
                        {r.decisionReason && <span className="mt-1 block text-xs text-muted">{r.decisionReason}</span>}
                      </>
                    )}
                  </td>
                </tr>
              ))}
            </Table>
          )}
        </PagedList>
      </div>
      {chosen && (
        <CommandDialog
          title={approving ? t.approveTitle : t.rejectTitle}
          detail={
            <>
              <p>
                {chosen.request.student.fullName ?? residency.unknown} · {roomText(chosen.request.room)}
              </p>
              <p>{approving ? t.approveDetail : t.rejectDetail}</p>
            </>
          }
          reason={{ label: t.reason, optional: true }}
          confirmLabel={approving ? t.approve : t.reject}
          danger={approving}
          send={(reason) => decideRequest(chosen.request.id, chosen.decision, reason)}
          onDone={() => finish({ text: approving ? t.approved : t.rejected })}
          onRefused={(code) => finish({ refused: code })}
          onClose={close}
        />
      )}
    </section>
  )
}
