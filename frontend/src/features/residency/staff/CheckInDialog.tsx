import { residency } from '../../../shared/messages'
import { Notice } from '../../../shared/ui/form'
import { checkIn, useAssignments } from '../api'
import { CommandDialog } from '../CommandDialog'
import { roomText, stayDates, useEffectiveTime } from '../helpers'
import type { AssignmentDialogProps } from './dialogs'
import { EffectiveTimeField } from './EffectiveTimeField'

const t = residency.checkIn

// AC-S2-F24-005-01 to 005-04
export function CheckInDialog({ assignment: a, ...events }: AssignmentDialogProps<Awaited<ReturnType<typeof checkIn>>>) {
  const time = useEffectiveTime()
  // Where the student lives now. A failed lookup does not block the check-in (plan.md, decision 11).
  const current = useAssignments({ studentAccountId: a.student.accountId, status: 'CHECKED_IN' }, 0, 1)
  const stay = current.data?.items.find((x) => x.id !== a.id)
  return (
    <CommandDialog
      title={t.title}
      detail={
        <p>
          {a.student.fullName ?? residency.unknown} · {roomText(a.room)} · {stayDates(a)}
        </p>
      }
      confirmLabel={t.action}
      ready={time.check}
      send={() => checkIn(a.id, { effectiveAt: time.value() })}
      {...events}
    >
      {current.isPending && <p className="text-muted">{t.looking}</p>}
      {current.isError && <Notice tone="warning">{t.lookupFailed}</Notice>}
      {stay && <Notice tone="warning">{t.continues(roomText(stay.room))}</Notice>}
      <EffectiveTimeField time={time} />
    </CommandDialog>
  )
}
