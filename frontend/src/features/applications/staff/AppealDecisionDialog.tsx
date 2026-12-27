import { useState } from 'react'
import type { Appeal } from '../../../api/types'
import { applications, pages, text } from '../../../shared/messages'
import { Dialog } from '../../../shared/ui/Dialog'
import { ErrorState } from '../../../shared/ui/ErrorState'
import { LoadingState } from '../../../shared/ui/LoadingState'
import { dismissAppeal, upholdAppeal, useStaffApplication } from '../api'
import { CommandDialog } from '../forms/CommandDialog'
import { pointsOf, type ChosenPoints } from '../helpers'
import { PointFields } from './PointFields'

const t = applications.appeals

interface Props {
  appeal: Appeal
  onDone: () => void
  onRefused: (message: string) => void
  onClose: () => void
}

// The appeal does not say what was claimed, so the application is read first.
export function UpholdDialog({ appeal, ...events }: Props) {
  const application = useStaffApplication(appeal.applicationId)
  const [chosen, setChosen] = useState<ChosenPoints>({})
  const [missing, setMissing] = useState(false)

  if (!application.data) {
    return (
      <Dialog title={t.upholdTitle} onClose={events.onClose}>
        {application.isError ? (
          <ErrorState title={pages.common.loadFailed} detail={text.checkNetwork} onRetry={() => void application.refetch()} />
        ) : (
          <LoadingState />
        )}
      </Dialog>
    )
  }

  const claims = application.data
  const points = pointsOf(claims, chosen)
  return (
    <CommandDialog
      title={t.upholdTitle}
      detail={t.upholdDetail}
      text={{ label: t.optionalNote, max: 1000 }}
      confirmLabel={t.uphold}
      ready={() => {
        setMissing(!points)
        return points !== null
      }}
      send={(decisionNote) => upholdAppeal(appeal.id, { ...points!, decisionNote })}
      {...events}
    >
      <PointFields claims={claims} chosen={chosen} missing={missing} onChange={setChosen} />
    </CommandDialog>
  )
}

export function DismissDialog({ appeal, ...events }: Props) {
  return (
    <CommandDialog
      title={t.dismissTitle}
      detail={t.dismissDetail}
      text={{ label: t.note, max: 1000, required: true }}
      confirmLabel={t.dismiss}
      danger
      send={(decisionNote) => dismissAppeal(appeal.id, { decisionNote: decisionNote! })}
      {...events}
    />
  )
}
