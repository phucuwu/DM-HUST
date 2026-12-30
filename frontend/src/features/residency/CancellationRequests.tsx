import type { OwnCancellationRequest } from '../../api/types'
import { formatDateTime } from '../../shared/format'
import { residency } from '../../shared/messages'
import { Field } from '../../shared/ui/Field'
import { StatusBadge } from '../../shared/ui/fields'
import { button } from '../housing/helpers'
import { requestTone } from './helpers'

const f = residency.field

// The student's requests for one assignment, newest first (AC-S2-F24-002-02).
export function CancellationRequests({ requests, onWithdraw }: { requests: OwnCancellationRequest[]; onWithdraw: (request: OwnCancellationRequest) => void }) {
  if (requests.length === 0) return null
  const newestFirst = [...requests].sort((a, b) => b.submittedAt.localeCompare(a.submittedAt))
  return (
    <div className="mt-5 border-t border-border-strong pt-5">
      <h3 className="mb-4 text-sm font-medium">{residency.detail.requests}</h3>
      <ol className="grid gap-4">
        {newestFirst.map((r) => (
          <li key={r.id} className="border-t border-border-strong pt-4 first:border-0 first:pt-0">
            <StatusBadge tone={requestTone[r.status]}>{residency.requestStatus[r.status]}</StatusBadge>
            <dl className="mt-3 grid gap-x-4 gap-y-3 sm:grid-cols-2">
              <Field label={f.reason} value={r.reason} />
              <Field label={f.submittedAt} value={formatDateTime(r.submittedAt)} />
              {r.withdrawnAt && <Field label={f.withdrawnAt} value={formatDateTime(r.withdrawnAt)} />}
              {r.decidedAt && <Field label={f.decidedAt} value={formatDateTime(r.decidedAt)} />}
              {r.decisionReason && <Field label={f.decisionReason} value={r.decisionReason} />}
            </dl>
            {r.status === 'PENDING' && (
              <button type="button" className={`${button} mt-3`} onClick={() => onWithdraw(r)}>
                {residency.mine.withdraw}
              </button>
            )}
          </li>
        ))}
      </ol>
    </div>
  )
}
