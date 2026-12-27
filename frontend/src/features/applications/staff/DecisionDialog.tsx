import type { StaffApplication } from '../../../api/types'
import { applications } from '../../../shared/messages'
import { approveApplication, rejectApplication } from '../api'
import { CommandDialog } from '../forms/CommandDialog'
import { PointFields } from './PointFields'
import { useDecision } from './useDecision'

const t = applications.review

interface Props {
  application: StaffApplication
  onDone: () => void
  onRefused: (message: string) => void
  onClose: () => void
}

export function ApproveDialog({ application: a, ...events }: Props) {
  const { fields, ready, send } = useDecision(a)
  return (
    <CommandDialog
      title={t.approveTitle}
      confirmLabel={t.approve}
      ready={ready}
      send={() => send((decision) => approveApplication(a.id, { revision: a.revision, ...decision }))}
      {...events}
    >
      <PointFields {...fields} />
    </CommandDialog>
  )
}

export function RejectDialog({ application: a, ...events }: Props) {
  return (
    <CommandDialog
      title={t.rejectTitle}
      detail={t.rejectDetail}
      text={{ label: t.rejectReason, max: 1000, required: true }}
      confirmLabel={t.reject}
      danger
      send={(reason) => rejectApplication(a.id, { revision: a.revision, reason: reason! })}
      {...events}
    />
  )
}
