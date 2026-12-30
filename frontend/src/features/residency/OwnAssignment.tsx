import { useQueryClient } from '@tanstack/react-query'
import { useCallback, useState } from 'react'
import type { OwnCancellationRequest, OwnRoomAssignment } from '../../api/types'
import { formatDate, formatDateTime } from '../../shared/format'
import { residency } from '../../shared/messages'
import { Field } from '../../shared/ui/Field'
import { StatusBadge } from '../../shared/ui/fields'
import { card } from '../applications/helpers'
import { button } from '../housing/helpers'
import { askToCancel, residencyKeys, withdrawRequest } from './api'
import { CancellationRequests } from './CancellationRequests'
import { CommandDialog } from './CommandDialog'
import { Feedback, type FeedbackState } from './Feedback'
import { assignmentTone, roomText } from './helpers'

const t = residency.mine
const f = residency.field

export function OwnStatus({ assignment: a }: { assignment: OwnRoomAssignment }) {
  return (
    <div className="flex flex-wrap items-center gap-2">
      <StatusBadge tone={assignmentTone[a.status]}>{residency.status[a.status]}</StatusBadge>
      {a.status === 'ALLOCATED' && <span className="text-sm text-muted">{a.upcoming ? t.upcoming : t.passed}</span>}
    </div>
  )
}

// One own assignment with its requests (AC-S2-F24-001-01, 001-02, US-S2-F24-002).
export function OwnAssignment({ assignment: a, heading: Heading = 'h2' }: { assignment: OwnRoomAssignment; heading?: 'h1' | 'h2' }) {
  const queryClient = useQueryClient()
  const [mode, setMode] = useState<'ask' | OwnCancellationRequest | null>(null)
  const [feedback, setFeedback] = useState<FeedbackState>(null)
  const close = useCallback(() => setMode(null), [])
  const open = (next: typeof mode) => {
    setFeedback(null)
    setMode(next)
  }
  const finish = (state: FeedbackState) => {
    setMode(null)
    setFeedback(state)
    void queryClient.invalidateQueries({ queryKey: residencyKeys.mine })
  }
  const events = { onRefused: (code: string) => finish({ refused: code }), onClose: close }
  const canAsk = a.status === 'ALLOCATED' && !a.cancellationRequests.some((r) => r.status === 'PENDING')

  return (
    <div className="grid gap-4">
      <Feedback state={feedback} />
      <section aria-labelledby={`room-${a.id}`} className={card}>
        <OwnStatus assignment={a} />
        <Heading id={`room-${a.id}`} className="mt-3 text-lg font-semibold">
          {roomText(a.room)}
        </Heading>
        {a.status === 'REVERSED' && <p className="mt-1 text-sm text-muted">{t.reversed}</p>}
        <dl className="mt-4 grid gap-x-4 gap-y-3 sm:grid-cols-2">
          <Field label={t.startDate} value={formatDate(a.startDate)} />
          <Field label={t.endDate} value={a.expectedEndDate ? formatDate(a.expectedEndDate) : residency.noEndDate} />
          {a.checkedInAt && <Field label={f.checkedInAt} value={formatDateTime(a.checkedInAt)} />}
          {a.checkedOutAt && <Field label={f.checkedOutAt} value={formatDateTime(a.checkedOutAt)} />}
          {a.cancelledAt && <Field label={f.cancelledAt} value={formatDateTime(a.cancelledAt)} />}
        </dl>
        {canAsk && (
          <button type="button" className={`${button} mt-5`} onClick={() => open('ask')}>
            {t.ask}
          </button>
        )}
        <CancellationRequests requests={a.cancellationRequests} onWithdraw={open} />
      </section>
      {mode === 'ask' && (
        <CommandDialog
          title={t.askTitle}
          detail={<p>{t.askDetail}</p>}
          reason={{ label: t.askReason }}
          confirmLabel={t.askConfirm}
          danger
          send={(reason) => askToCancel(a.id, reason!)}
          onDone={() => finish({ text: t.asked })}
          {...events}
        />
      )}
      {mode && mode !== 'ask' && (
        <CommandDialog title={t.withdrawTitle} detail={<p>{t.withdrawDetail}</p>} confirmLabel={t.withdraw} send={() => withdrawRequest(mode.id)} onDone={() => finish({ text: t.withdrawn })} {...events} />
      )}
    </div>
  )
}
