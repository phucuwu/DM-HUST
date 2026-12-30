import { useRef, useState } from 'react'
import { ErrorCode, isApiError } from '../../api/errors'
import type { CreatedStaffAccount, StaffRole } from '../../api/types'
import { accountArea, accountDetail, messageFor, pages } from '../../shared/messages'
import { Notice, TextInput } from '../../shared/ui/form'
import { emailError } from '../auth/validation'
import { createStaffAccount } from './api'
import { FormDialog } from './FormDialog'
import { RoleChoice } from './RoleChoice'

type Field = 'fullName' | 'email' | 'roles'

interface Props {
  onCreated: (account: CreatedStaffAccount) => void
  onRefused: () => void
  onClose: () => void
}

// Called directly, so the one-time password never enters the query or mutation cache.
export function CreateStaffDialog({ onCreated, onRefused, onClose }: Props) {
  const [fullName, setFullName] = useState('')
  const [email, setEmail] = useState('')
  const [roles, setRoles] = useState<StaffRole[]>([])
  const [errors, setErrors] = useState<Partial<Record<Field, string>>>({})
  const [notice, setNotice] = useState<string | null>(null)
  const [busy, setBusy] = useState(false)
  const busyRef = useRef(false)
  const t = accountArea.staff

  const submit = async () => {
    if (busyRef.current) return
    const found: Partial<Record<Field, string>> = {}
    if (!fullName.trim()) found.fullName = pages.common.required
    else if (fullName.trim().length > 200) found.fullName = pages.common.tooLong(200)
    const mail = emailError(email)
    if (mail) found.email = mail
    if (!roles.length) found.roles = accountDetail('REQUIRED')
    setErrors(found)
    setNotice(null)
    if (Object.keys(found).length) return

    busyRef.current = true
    setBusy(true)
    try {
      onCreated(await createStaffAccount({ fullName: fullName.trim(), email: email.trim(), roles }))
    } catch (cause) {
      const code = isApiError(cause) ? cause.code : ErrorCode.UNKNOWN
      if (code === ErrorCode.EMAIL_ALREADY_USED) setErrors({ email: messageFor(code) })
      else if (isApiError(cause) && code === ErrorCode.VALIDATION_FAILED) {
        setErrors(Object.fromEntries(cause.details.map((d) => [d.field, accountDetail(d.code)])))
      } else setNotice(messageFor(code))
      // Also after a lost answer: the list is read again and nothing is sent twice.
      onRefused()
      busyRef.current = false
      setBusy(false)
    }
  }

  return (
    <FormDialog title={t.createTitle} confirmLabel={busy ? t.creating : t.create} busy={busy} onSubmit={() => void submit()} onClose={onClose}>
      {notice && <Notice tone="danger">{notice}</Notice>}
      <TextInput label={t.fullName} value={fullName} error={errors.fullName} autoComplete="off" onChange={(e) => setFullName(e.target.value)} />
      <TextInput label={t.email} type="email" value={email} error={errors.email} autoComplete="off" onChange={(e) => setEmail(e.target.value)} />
      <RoleChoice value={roles} error={errors.roles} onChange={setRoles} />
    </FormDialog>
  )
}
