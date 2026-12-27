import type { OwnApplication } from '../../../api/types'
import { applications } from '../../../shared/messages'
import { fileAppeal } from '../api'
import { CommandDialog } from './CommandDialog'

interface Props {
  application: OwnApplication
  onDone: () => void
  onRefused: (message: string) => void
  onClose: () => void
}

// AC-S2-F18-004-01
export function AppealDialog({ application, ...events }: Props) {
  return (
    <CommandDialog
      title={applications.appealForm.title}
      detail={applications.appealForm.detail}
      text={{ label: applications.appealForm.reason, max: 2000, required: true }}
      confirmLabel={applications.appealForm.confirm}
      send={(reason) => fileAppeal(application.id, { reason: reason! })}
      {...events}
    />
  )
}
