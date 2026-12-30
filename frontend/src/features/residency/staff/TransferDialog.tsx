import { useState } from 'react'
import { formatDate } from '../../../shared/format'
import { pages, residency } from '../../../shared/messages'
import { TextInput } from '../../../shared/ui/form'
import { transferResident } from '../api'
import { CommandDialog } from '../CommandDialog'
import { roomText, useEffectiveTime } from '../helpers'
import type { AssignmentDialogProps } from './dialogs'
import { EffectiveTimeField } from './EffectiveTimeField'
import { RoomPicker } from './RoomPicker'

const t = residency.transfer

// AC-S2-F24-008-01 to 008-03: every refusal keeps the input, because the resident has not moved.
export function TransferDialog({ assignment: a, ...events }: AssignmentDialogProps<Awaited<ReturnType<typeof transferResident>>>) {
  const time = useEffectiveTime()
  const [buildingId, setBuildingId] = useState(a.room.buildingId)
  const [roomId, setRoomId] = useState('')
  const [end, setEnd] = useState('')
  const [errors, setErrors] = useState<{ room?: string; end?: string }>({})

  const ready = () => {
    const found = {
      room: roomId ? undefined : pages.common.required,
      end: end && a.expectedEndDate && end > a.expectedEndDate ? t.endTooLate : undefined,
    }
    setErrors(found)
    return time.check() && !found.room && !found.end
  }

  return (
    <CommandDialog
      title={t.title}
      detail={<p>{t.from(roomText(a.room))}</p>}
      reason={{ label: residency.field.reason }}
      confirmLabel={t.confirm}
      ready={ready}
      keepOpen
      keptNote={t.still}
      send={(reason) => transferResident(a.id, { targetRoomId: roomId, reason: reason!, effectiveAt: time.value(), revisedExpectedEndDate: end || undefined })}
      {...events}
    >
      <RoomPicker
        buildingId={buildingId}
        roomId={roomId}
        without={a.room.roomId}
        error={errors.room}
        onChange={(building, room) => {
          setBuildingId(building)
          setRoomId(room)
        }}
      />
      <EffectiveTimeField time={time} />
      <TextInput
        type="date"
        label={t.newEnd}
        hint={a.expectedEndDate ? t.endHint(formatDate(a.expectedEndDate)) : undefined}
        value={end}
        error={errors.end}
        onChange={(e) => setEnd(e.target.value)}
      />
    </CommandDialog>
  )
}
