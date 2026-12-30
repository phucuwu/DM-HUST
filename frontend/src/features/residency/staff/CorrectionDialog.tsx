import { useState } from 'react'
import { ErrorCode } from '../../../api/errors'
import { fromLocalInput, toLocalInput } from '../../../shared/format'
import { messageFor, pages, residency } from '../../../shared/messages'
import { TextInput } from '../../../shared/ui/form'
import { correctEvent, reverseEvent } from '../api'
import { CommandDialog } from '../CommandDialog'
import { movesTwoRooms } from '../helpers'
import type { EventAction } from './EventHistory'

const t = residency.correction

interface Props extends EventAction {
  onDone: () => void
  onRefused: (code: string) => void
  onClose: () => void
}

// AC-S2-F24-011-01 to 011-03: a refusal stays in the dialog, because nothing on the page changed.
export function CorrectionDialog({ event, kind, ...events }: Props) {
  const recorded = toLocalInput(event.effectiveAt)
  const [local, setLocal] = useState(recorded)
  const [error, setError] = useState<string | null>(null)
  const name = residency.event[event.type]

  if (kind === 'reverse') {
    return (
      <CommandDialog
        title={t.reverseTitle(name)}
        detail={
          <p>
            {t.reverseDetail} {movesTwoRooms(event) && t.bothRooms}
          </p>
        }
        reason={{ label: residency.field.reason }}
        confirmLabel={t.reverse}
        danger
        keepOpen
        send={(reason) => reverseEvent(event.id, { reason: reason! })}
        {...events}
      />
    )
  }

  // The field is precise to the minute, so an untouched value would drop the seconds.
  const ready = () => {
    const problem = !local ? pages.common.required : local === recorded ? messageFor(ErrorCode.CORRECTION_UNCHANGED) : null
    setError(problem)
    return !problem
  }
  return (
    <CommandDialog
      title={t.correctTitle(name)}
      reason={{ label: residency.field.reason }}
      confirmLabel={t.correct}
      ready={ready}
      keepOpen
      send={(reason) => correctEvent(event.id, { correctedEffectiveAt: fromLocalInput(local), reason: reason! })}
      {...events}
    >
      <TextInput type="datetime-local" label={t.correctTime} value={local} error={error} onChange={(e) => setLocal(e.target.value)} />
    </CommandDialog>
  )
}
