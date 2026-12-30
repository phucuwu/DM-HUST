import { useQueryClient } from '@tanstack/react-query'
import { useRef, useState, type FormEvent } from 'react'
import { Link } from 'react-router'
import { ErrorCode, isApiError } from '../../api/errors'
import { accountArea, accountDetail, clearLocalizedMessages, text } from '../../shared/messages'
import { AuthCard, Notice, PasswordInput, SubmitButton } from '../../shared/ui/form'
import { meQueryKey } from '../auth/api'
import { paths } from '../auth/permissions'
import { confirmError, hasErrors, newPasswordError, type FieldErrors } from '../auth/validation'
import { completePasswordReset, refusalText } from './api'
import { linkClass, LoginLink } from './LoginLink'
import { useLinkToken } from './useLinkToken'

type Field = 'newPassword' | 'confirm'

export function ResetPasswordPage() {
  const token = useLinkToken()
  const queryClient = useQueryClient()
  const [next, setNext] = useState('')
  const [confirm, setConfirm] = useState('')
  const [errors, setErrors] = useState<FieldErrors<Field>>({})
  const [error, setError] = useState<string | null>(null)
  const [busy, setBusy] = useState(false)
  const [state, setState] = useState<'form' | 'done' | 'unusable'>(token ? 'form' : 'unusable')
  const busyRef = useRef(false)
  const t = accountArea.recovery

  const submit = async (event: FormEvent) => {
    event.preventDefault()
    if (busyRef.current || !token) return
    const found: FieldErrors<Field> = {
      newPassword: newPasswordError(next) ?? undefined,
      confirm: confirmError(next, confirm) ?? undefined,
    }
    setErrors(found)
    setError(null)
    if (hasErrors(found)) return
    busyRef.current = true
    setBusy(true)
    try {
      await completePasswordReset(token, next)
      // The server ended every session, so this browser forgets its own.
      queryClient.setQueryData(meQueryKey, null)
      queryClient.removeQueries({ predicate: (query) => query.queryKey[0] !== meQueryKey[0] })
      clearLocalizedMessages()
      setNext('')
      setConfirm('')
      setState('done')
    } catch (cause) {
      const detail = isApiError(cause) && cause.code === ErrorCode.VALIDATION_FAILED ? cause.details.find((d) => d.field === 'newPassword') : undefined
      if (isApiError(cause) && cause.code === ErrorCode.LINK_UNUSABLE) setState('unusable')
      else if (detail) setErrors({ newPassword: accountDetail(detail.code) })
      else setError(refusalText(cause))
    } finally {
      busyRef.current = false
      setBusy(false)
    }
  }

  return (
    <AuthCard title={t.resetTitle} subtitle={t.resetSubtitle}>
      {state === 'unusable' && (
        <div className="grid gap-4">
          <Notice tone="danger">{t.linkUnusable}</Notice>
          <Link to={paths.forgotPassword} className={linkClass}>
            {t.requestAgain}
          </Link>
        </div>
      )}
      {state === 'done' && (
        <div className="grid gap-4">
          <Notice tone="success">{t.resetDone}</Notice>
          <LoginLink />
        </div>
      )}
      {state === 'form' && (
        <form noValidate onSubmit={(e) => void submit(e)} className="grid gap-4">
          {error && <Notice tone="danger">{error}</Notice>}
          <PasswordInput
            label={text.form.newPassword}
            name="newPassword"
            autoComplete="new-password"
            hint={text.form.passwordHint}
            value={next}
            error={errors.newPassword}
            onChange={(e) => setNext(e.target.value)}
          />
          <PasswordInput
            label={text.form.confirmNewPassword}
            name="confirm"
            autoComplete="new-password"
            value={confirm}
            error={errors.confirm}
            onChange={(e) => setConfirm(e.target.value)}
          />
          <SubmitButton busy={busy} busyLabel={t.resetBusy}>
            {t.resetSubmit}
          </SubmitButton>
        </form>
      )}
    </AuthCard>
  )
}
