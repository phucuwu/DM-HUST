import { useState } from 'react'
import type { StaffApplication } from '../../../api/types'
import { applications } from '../../../shared/messages'
import { approveApplication, rejectApplication } from '../api'
import { CommandDialog } from '../forms/CommandDialog'
import { pointsOf, type ChosenPoints } from '../helpers'
import { PointFields } from './PointFields'

const t = applications.review

interface Props {
  application: StaffApplication
  onDone: () => void
  onRefused: (message: string) => void
  onClose: () => void
}

export function ApproveDialog({ application: a, ...events }: Props) {
  const [chosen, setChosen] = useState<ChosenPoints>({})
  const [missing, setMissing] = useState(false)
  const points = pointsOf(a, chosen)
  return (
    <CommandDialog
      title={t.approveTitle}
      confirmLabel={t.approve}
      ready={() => {
        setMissing(!points)
        return points !== null
      }}
      send={() => approveApplication(a.id, { revision: a.revision, ...points! })}
      {...events}
    >
      <PointFields claims={a} chosen={chosen} missing={missing} onChange={setChosen} />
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
