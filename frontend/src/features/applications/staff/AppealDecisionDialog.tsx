import type { Appeal, StaffApplication } from '../../../api/types'
import { applications, pages, text } from '../../../shared/messages'
import { Dialog } from '../../../shared/ui/Dialog'
import { ErrorState } from '../../../shared/ui/ErrorState'
import { LoadingState } from '../../../shared/ui/LoadingState'
import { dismissAppeal, upholdAppeal, useStaffApplication } from '../api'
import { CommandDialog } from '../forms/CommandDialog'
import { PointFields } from './PointFields'
import { useDecision } from './useDecision'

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
  return <UpholdForm appeal={appeal} application={application.data} {...events} />
}

function UpholdForm({ appeal, application, ...events }: Props & { application: StaffApplication }) {
  const { fields, ready, send } = useDecision(application)
  return (
    <CommandDialog
      title={t.upholdTitle}
      detail={t.upholdDetail}
      text={{ label: t.optionalNote, max: 1000 }}
      confirmLabel={t.uphold}
      ready={ready}
      send={(decisionNote) => send((decision) => upholdAppeal(appeal.id, { ...decision, decisionNote }))}
      {...events}
    >
      <PointFields {...fields} />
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
