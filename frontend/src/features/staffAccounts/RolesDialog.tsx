import { useRef, useState } from 'react'
import { ErrorCode, isApiError } from '../../api/errors'
import type { StaffAccount, StaffRole, StaffRolesChange } from '../../api/types'
import { accountArea, accountDetail, messageFor, pages } from '../../shared/messages'
import { TextArea } from '../../shared/ui/form'
import { changeStaffRoles } from './api'
import { FormDialog } from './FormDialog'
import { RoleChoice } from './RoleChoice'

interface Props {
  account: StaffAccount
  onDone: (result: StaffRolesChange) => void
  onRefused: (message: string) => void
  onClose: () => void
}

export function RolesDialog({ account, onDone, onRefused, onClose }: Props) {
  const [roles, setRoles] = useState<StaffRole[]>(account.roles)
  const [reason, setReason] = useState('')
  const [errors, setErrors] = useState<{ roles?: string; reason?: string }>({})
  const [busy, setBusy] = useState(false)
  const busyRef = useRef(false)

  const submit = async () => {
    if (busyRef.current) return
    const text = reason.trim()
    const found: { roles?: string; reason?: string } = {}
    if (!roles.length) found.roles = accountDetail('REQUIRED')
    if (!text) found.reason = pages.common.reasonRequired
    else if ([...text].length > 500) found.reason = pages.common.reasonTooLong
    setErrors(found)
    if (Object.keys(found).length) return

    busyRef.current = true
    setBusy(true)
    try {
      onDone(await changeStaffRoles(account.accountId, roles, text))
    } catch (cause) {
      const details = isApiError(cause) ? cause.details : []
      const fields = details.filter((d) => d.field === 'roles' || d.field === 'reason')
      if (fields.length) {
        setErrors(Object.fromEntries(fields.map((d) => [d.field, accountDetail(d.code)])))
        busyRef.current = false
        setBusy(false)
      } else if (details.length) onRefused(accountDetail(details[0].code))
      else onRefused(messageFor(isApiError(cause) ? cause.code : ErrorCode.UNKNOWN))
    }
  }

  return (
    <FormDialog title={accountArea.staff.rolesTitle} confirmLabel={accountArea.staff.save} busy={busy} onSubmit={() => void submit()} onClose={onClose}>
      <p className="break-words text-muted">
        {account.fullName} ({account.email})
      </p>
      <RoleChoice value={roles} error={errors.roles} onChange={setRoles} />
      <TextArea label={accountArea.reason} value={reason} error={errors.reason} maxLength={500} onChange={(e) => setReason(e.target.value)} />
    </FormDialog>
  )
}
