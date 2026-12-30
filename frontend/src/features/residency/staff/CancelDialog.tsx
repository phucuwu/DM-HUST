import type { RoomAssignment } from '../../../api/types'
import { residency } from '../../../shared/messages'
import { cancelAssignment } from '../api'
import { CommandDialog } from '../CommandDialog'
import { useEffectiveTime } from '../helpers'
import type { AssignmentDialogProps } from './dialogs'
import { EffectiveTimeField } from './EffectiveTimeField'

const t = residency.cancel

// AC-S2-F24-007-03
export function CancelDialog({ assignment: a, ...events }: AssignmentDialogProps<RoomAssignment>) {
  const time = useEffectiveTime()
  return (
    <CommandDialog
      title={t.title}
      detail={<p>{t.detail}</p>}
      reason={{ label: residency.field.reason }}
      confirmLabel={t.action}
      danger
      ready={time.check}
      send={(reason) => cancelAssignment(a.id, { reason: reason!, effectiveAt: time.value() })}
      {...events}
    >
      <EffectiveTimeField time={time} />
    </CommandDialog>
  )
}
