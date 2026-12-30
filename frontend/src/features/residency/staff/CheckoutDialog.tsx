import { ErrorCode } from '../../../api/errors'
import { residency } from '../../../shared/messages'
import { checkOut } from '../api'
import { CommandDialog } from '../CommandDialog'
import { roomText, stayDates, useEffectiveTime } from '../helpers'
import type { AssignmentDialogProps } from './dialogs'
import { EffectiveTimeField } from './EffectiveTimeField'

const t = residency.checkout

// AC-S2-F24-006-01 to 006-03
export function CheckoutDialog({ assignment: a, ...events }: AssignmentDialogProps<Awaited<ReturnType<typeof checkOut>>>) {
  const time = useEffectiveTime()
  return (
    <CommandDialog
      title={t.title}
      detail={
        <>
          <p>
            {a.student.fullName ?? residency.unknown} · {roomText(a.room)} · {stayDates(a)}
          </p>
          <p>{t.noDebt}</p>
        </>
      }
      reason={{ label: t.reason, optional: true, code: ErrorCode.CHECKOUT_REASON_REQUIRED }}
      confirmLabel={t.action}
      ready={time.check}
      keepOpen={[ErrorCode.EFFECTIVE_TIME_IN_FUTURE, ErrorCode.EFFECTIVE_TIME_OUT_OF_ORDER]}
      send={(reason) => checkOut(a.id, { effectiveAt: time.value(), reason: reason ?? undefined })}
      {...events}
    >
      <EffectiveTimeField time={time} />
    </CommandDialog>
  )
}
