import type { StaffAccount } from '../../api/types'
import { accountArea, pages } from '../../shared/messages'
import { Dialog } from '../../shared/ui/Dialog'
import { Field } from '../../shared/ui/Field'
import { rolesText } from './api'

interface Props {
  account: StaffAccount
  onClose: () => void
}

// The details of the chosen row; there is no route that reads one staff account.
export function StaffDetailDialog({ account, onClose }: Props) {
  const t = accountArea.staff
  return (
    <Dialog
      title={t.detailTitle}
      onClose={onClose}
      footer={
        <button type="button" onClick={onClose} className="h-10 max-md:h-11 rounded-xl border border-border-strong px-4 text-sm font-medium hover:bg-item-hover">
          {pages.common.close}
        </button>
      }
    >
      <dl className="grid gap-3 break-words text-foreground">
        <Field label={t.fullName} value={account.fullName} />
        <Field label={t.email} value={account.email} />
        <Field label={t.roles} value={rolesText(account.roles)} />
        <Field label={t.status} value={t.statuses[account.status]} />
      </dl>
    </Dialog>
  )
}
