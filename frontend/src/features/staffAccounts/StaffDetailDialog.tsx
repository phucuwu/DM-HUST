import { useCallback, useRef, useState } from 'react'
import { ErrorCode, isApiError } from '../../api/errors'
import type { StaffAccount, TemporaryPassword } from '../../api/types'
import { accountArea, accountDetail, messageFor, pages } from '../../shared/messages'
import { ConfirmDialog, Dialog } from '../../shared/ui/Dialog'
import { Field } from '../../shared/ui/Field'
import { Notice } from '../../shared/ui/form'
import { useCurrentUser } from '../auth/useAuth'
import { resetPassword, setAccountActive } from '../students/api'
import { rolesText } from './api'
import { OneTimePasswordDialog } from './OneTimePasswordDialog'
import { RolesDialog } from './RolesDialog'

interface Props {
  account: StaffAccount
  onChanged: (patch: Partial<StaffAccount>) => void
  onRefused: () => void
  onClose: () => void
}

type Action = 'roles' | 'deactivate' | 'reactivate' | 'reset'
type Told = { tone: 'success' | 'info' | 'danger'; text: string }

const button = 'h-10 max-md:h-11 rounded-xl border border-border-strong bg-surface px-4 text-sm font-medium hover:bg-item-hover'

// The details of the chosen row; there is no route that reads one staff account.
// One dialog at a time: an action replaces the details until it is answered.
export function StaffDetailDialog({ account, onChanged, onRefused, onClose }: Props) {
  const user = useCurrentUser()
  const [action, setAction] = useState<Action | null>(null)
  const [notice, setNotice] = useState<Told | null>(null)
  const [issued, setIssued] = useState<TemporaryPassword | null>(null)
  const [reasonError, setReasonError] = useState<string | null>(null)
  const [busy, setBusy] = useState(false)
  const busyRef = useRef(false)
  const t = accountArea.staff

  const open = (next: Action) => {
    setNotice(null)
    setReasonError(null)
    setAction(next)
  }
  const back = useCallback(() => setAction(null), [])
  const closePassword = useCallback(() => setIssued(null), [])

  const refuse = (message: string) => {
    setNotice({ tone: 'danger', text: message })
    setAction(null)
    onRefused()
  }

  const run = async (reason: string) => {
    if (busyRef.current || !action) return
    busyRef.current = true
    setBusy(true)
    setReasonError(null)
    try {
      if (action === 'reset') {
        setIssued(await resetPassword(account.accountId, reason))
      } else {
        const result = await setAccountActive(account.accountId, action === 'reactivate', reason)
        const text =
          action === 'deactivate'
            ? result.changed ? t.deactivated : t.alreadyInactive
            : result.changed ? t.reactivated : t.alreadyActive
        setNotice({ tone: result.changed ? 'success' : 'info', text })
        onChanged({ status: result.accountStatus })
      }
      setAction(null)
    } catch (cause) {
      const detail = isApiError(cause) ? cause.details.find((d) => d.field === 'reason') : undefined
      if (detail) setReasonError(accountDetail(detail.code))
      else refuse(messageFor(isApiError(cause) ? cause.code : ErrorCode.UNKNOWN))
    } finally {
      busyRef.current = false
      setBusy(false)
    }
  }

  if (issued) return <OneTimePasswordDialog issued={issued} onClose={closePassword} />

  if (action === 'roles') {
    return (
      <RolesDialog
        account={account}
        onClose={back}
        onRefused={refuse}
        onDone={(result) => {
          setNotice(result.changed ? { tone: 'success', text: t.rolesChanged } : { tone: 'info', text: t.rolesUnchanged })
          setAction(null)
          onChanged({ roles: result.roles, status: result.status })
        }}
      />
    )
  }

  if (action) {
    const [title, detail, label] = {
      deactivate: [t.deactivateTitle, t.deactivateDetail, t.deactivate],
      reactivate: [t.reactivateTitle, t.reactivateDetail, t.reactivate],
      reset: [t.resetTitle, t.resetDetail, t.reset],
    }[action]
    return (
      <ConfirmDialog
        title={title}
        detail={detail}
        confirmLabel={label}
        danger={action === 'deactivate'}
        reasonLabel={accountArea.reason}
        reasonError={reasonError}
        busy={busy}
        onConfirm={(reason) => void run(reason)}
        onClose={back}
      />
    )
  }

  return (
    <Dialog
      title={t.detailTitle}
      onClose={onClose}
      footer={
        <button type="button" onClick={onClose} className={button}>
          {pages.common.close}
        </button>
      }
    >
      <div className="grid gap-4 text-foreground">
        {notice && <Notice tone={notice.tone}>{notice.text}</Notice>}
        <dl className="grid gap-3 break-words">
          <Field label={t.fullName} value={account.fullName} />
          <Field label={t.email} value={account.email} />
          <Field label={t.roles} value={rolesText(account.roles)} />
          <Field label={t.status} value={t.statuses[account.status]} />
        </dl>
        <div className="flex flex-wrap gap-2">
          <button type="button" className={button} onClick={() => open('roles')}>
            {t.changeRoles}
          </button>
          {account.status === 'ACTIVE' ? (
            <button type="button" className={`${button} text-danger`} onClick={() => open('deactivate')}>
              {t.deactivate}
            </button>
          ) : (
            <button type="button" className={button} onClick={() => open('reactivate')}>
              {t.reactivate}
            </button>
          )}
          {account.accountId !== user.accountId && (
            <button type="button" className={button} onClick={() => open('reset')}>
              {t.reset}
            </button>
          )}
        </div>
      </div>
    </Dialog>
  )
}
