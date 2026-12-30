import type { OwnApplication } from '../../../api/types'
import { applications } from '../../../shared/messages'
import { withdrawApplication } from '../api'
import { CommandDialog } from './CommandDialog'

interface Props {
  application: OwnApplication
  onDone: () => void
  onRefused: (message: string) => void
  onClose: () => void
}

// AC-S2-F18-003-02
export function WithdrawDialog({ application, ...events }: Props) {
  return (
    <CommandDialog
      title={applications.withdraw.title}
      detail={applications.withdraw.detail}
      text={{ label: applications.withdraw.reason, max: 500 }}
      confirmLabel={applications.withdraw.confirm}
      danger
      send={(reason) => withdrawApplication(application.id, { revision: application.revision, reason })}
      {...events}
    />
  )
}
