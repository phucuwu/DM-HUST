import { useRef, useState, type FormEvent } from 'react'
import { Link, useNavigate } from 'react-router'
import { ErrorCode, isApiError } from '../../api/errors'
import { accountArea, accountDetail, messageFor, text } from '../../shared/messages'
import { Notice, PasswordInput, SubmitButton } from '../../shared/ui/form'
import { changePassword, PASSWORD_GATE } from './api'
import { homeFor, paths } from './permissions'
import { useAuth } from './useAuth'
import { confirmError, hasErrors, newPasswordError, serverFieldErrors, type FieldErrors } from './validation'

type Field = 'currentPassword' | 'newPassword' | 'confirm'

export function ChangePasswordPage() {
  const auth = useAuth()
  const navigate = useNavigate()
  const forced = auth.status === 'passwordGate' || (auth.status === 'signedIn' && auth.gate === 'password')

  const [current, setCurrent] = useState('')
  const [next, setNext] = useState('')
  const [confirm, setConfirm] = useState('')
  const [errors, setErrors] = useState<FieldErrors<Field>>({})
  const [notice, setNotice] = useState<{ tone: 'danger' | 'success'; text: string } | null>(null)
  const [busy, setBusy] = useState(false)
  const [expired, setExpired] = useState(false)
  const busyRef = useRef(false)

  const submit = async (event: FormEvent) => {
    event.preventDefault()
    if (busyRef.current) return
    const found: FieldErrors<Field> = {
      currentPassword: current ? undefined : text.form.passwordRequired,
      newPassword: newPasswordError(next) ?? undefined,
      confirm: confirmError(next, confirm) ?? undefined,
    }
    setErrors(found)
    setNotice(null)
    setExpired(false)
    if (hasErrors(found)) return

    busyRef.current = true
    setBusy(true)
    try {
      await changePassword(current, next)
      setCurrent('')
      setNext('')
      setConfirm('')
      if (forced) {
        // The temporary password is gone: reload Me and leave the gate (AC-S1-F06-003-03).
        const me = await auth.reloadMe()
        if (me && me !== PASSWORD_GATE) navigate(homeFor(me), { replace: true })
      } else {
        setNotice({ tone: 'success', text: text.changePasswordPage.done })
      }
    } catch (cause) {
      if (isApiError(cause) && cause.code === ErrorCode.VALIDATION_FAILED) {
        // An expired temporary password is not a wrong one; it needs a new one.
        const lapsed = cause.details.some((d) => d.field === 'currentPassword' && d.code === 'EXPIRED')
        setExpired(lapsed)
        setErrors(
          serverFieldErrors<Field>(cause.details, {
            currentPassword: lapsed ? accountDetail('EXPIRED') : text.form.currentPasswordWrong,
            newPassword: text.form.passwordRejected,
          }),
        )
      } else {
        setNotice({ tone: 'danger', text: messageFor(isApiError(cause) ? cause.code : ErrorCode.UNKNOWN) })
      }
    } finally {
      busyRef.current = false
      setBusy(false)
    }
  }

  return (
    <section className="max-w-md">
      <h1 className="text-xl font-semibold">{text.changePasswordPage.title}</h1>
      <form noValidate onSubmit={(e) => void submit(e)} className="mt-5 grid gap-4 rounded-xl border border-border-strong bg-surface p-5 sm:p-6">
        {forced && <Notice tone="warning">{text.changePasswordPage.forced}</Notice>}
        {notice && <Notice tone={notice.tone}>{notice.text}</Notice>}
        <PasswordInput
          label={text.form.currentPassword}
          name="currentPassword"
          autoComplete="current-password"
          maxLength={64}
          value={current}
          error={errors.currentPassword}
          onChange={(e) => setCurrent(e.target.value)}
        />
        {expired && (
          <Link to={paths.temporaryPasswordRequest} className="-mt-2 text-sm font-medium text-primary hover:underline">
            {accountArea.login.replacement}
          </Link>
        )}
        <PasswordInput
          label={text.form.newPassword}
          name="newPassword"
          autoComplete="new-password"
          maxLength={64}
          hint={text.form.passwordHint}
          value={next}
          error={errors.newPassword}
          onChange={(e) => setNext(e.target.value)}
        />
        <PasswordInput
          label={text.form.confirmNewPassword}
          name="confirm"
          autoComplete="new-password"
          maxLength={64}
          value={confirm}
          error={errors.confirm}
          onChange={(e) => setConfirm(e.target.value)}
        />
        <SubmitButton busy={busy} busyLabel={text.changePasswordPage.busy}>
          {text.changePasswordPage.submit}
        </SubmitButton>
      </form>
    </section>
  )
}
