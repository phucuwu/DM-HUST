import type { ResidencyEvent } from '../../../api/types'
import { formatDateTime } from '../../../shared/format'
import { residency } from '../../../shared/messages'
import { button } from '../../housing/helpers'
import { canCorrect, canReverse } from '../helpers'

const t = residency.detail

export type EventAction = { event: ResidencyEvent; kind: 'correct' | 'reverse' }

function Change({ event: e }: { event: ResidencyEvent }) {
  const [before, after] = [e.oldValues, e.newValues]
  return (
    <>
      {before?.effectiveAt && after?.effectiveAt && before.effectiveAt !== after.effectiveAt && <p>{t.timeChange(formatDateTime(before.effectiveAt), formatDateTime(after.effectiveAt))}</p>}
      {before?.status && after?.status && before.status !== after.status && <p>{t.statusChange(residency.status[before.status], residency.status[after.status])}</p>}
    </>
  )
}

// Everything recorded about one assignment. Corrected and reversed events stay listed.
export function EventHistory({ events, onAction }: { events: ResidencyEvent[]; onAction: (action: EventAction) => void }) {
  return (
    <ol className="grid gap-4">
      {events.map((e) => {
        const target = events.find((x) => x.id === e.targetEventId)
        return (
          <li key={e.id} className="border-t border-border-strong pt-4 text-sm first:border-0 first:pt-0">
            <p className="font-medium">
              {residency.event[e.type]}
              {target && `: ${residency.event[target.type]}`}
            </p>
            <div className="mt-1 grid gap-0.5 text-muted">
              <p>{t.effective(formatDateTime(e.effectiveAt))}</p>
              <p>{t.recorded(formatDateTime(e.recordedAt))}</p>
              <Change event={e} />
              {e.reason && <p className="break-words">{t.reason(e.reason)}</p>}
            </div>
            {(canCorrect(e, events) || canReverse(e, events)) && (
              <div className="mt-3 flex flex-wrap gap-2">
                {canCorrect(e, events) && (
                  <button type="button" className={button} onClick={() => onAction({ event: e, kind: 'correct' })}>
                    {residency.correction.correct}
                  </button>
                )}
                {canReverse(e, events) && (
                  <button type="button" className={button} onClick={() => onAction({ event: e, kind: 'reverse' })}>
                    {residency.correction.reverse}
                  </button>
                )}
              </div>
            )}
          </li>
        )
      })}
    </ol>
  )
}
