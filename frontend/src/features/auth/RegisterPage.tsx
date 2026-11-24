import { useRef, useState, type FormEvent } from 'react'
import { Link, useNavigate } from 'react-router'
import { ErrorCode, isApiError } from '../../api/errors'
import { messageFor, text } from '../../shared/messages'
import { AuthCard, Notice, PasswordInput, SubmitButton, TextInput } from '../../shared/ui/form'
import { register } from './api'
import type { LoginState } from './LoginPage'
import { paths } from './permissions'
import { confirmError, emailError, hasErrors, newPasswordError, serverFieldErrors, type FieldErrors } from './validation'

type Field = 'email' | 'password' | 'confirm'

// Only email and password are sent; never a role, status or profile field (AC-S1-F06-001-05).
export function RegisterPage() {
  const navigate = useNavigate()
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [confirm, setConfirm] = useState('')
  const [errors, setErrors] = useState<FieldErrors<Field>>({})
  const [notice, setNotice] = useState<string | null>(null)
  const [busy, setBusy] = useState(false)
  const busyRef = useRef(false)

  const submit = async (event: FormEvent) => {
    event.preventDefault()
    if (busyRef.current) return
    const next: FieldErrors<Field> = {
      email: emailError(email) ?? undefined,
      password: newPasswordError(password) ?? undefined,
      confirm: confirmError(password, confirm) ?? undefined,
    }
    setErrors(next)
    setNotice(null)
    if (hasErrors(next)) return

    busyRef.current = true
    setBusy(true)
    try {
      await register(email.trim(), password)
      const state: LoginState = { registeredEmail: email.trim() }
      navigate(paths.login, { state })
    } catch (cause) {
      if (!isApiError(cause)) setNotice(messageFor(ErrorCode.UNKNOWN))
      else if (cause.code === ErrorCode.EMAIL_ALREADY_USED) setErrors({ email: messageFor(cause.code) })
      else if (cause.code === ErrorCode.VALIDATION_FAILED) {
        setErrors(serverFieldErrors<Field>(cause.details, { email: text.form.emailInvalid, password: text.form.passwordRejected }))
      } else if (cause.code === ErrorCode.RATE_LIMITED && cause.retryAfterSeconds) {
        setNotice(text.register.retryAfter(Math.max(1, Math.ceil(cause.retryAfterSeconds / 60))))
      } else if (cause.status >= 500) setNotice(messageFor(ErrorCode.NETWORK_ERROR))
      else setNotice(messageFor(cause.code))
      busyRef.current = false
      setBusy(false)
    }
  }

  return (
    <AuthCard title={text.register.title} subtitle={text.register.subtitle}>
      <form noValidate onSubmit={(e) => void submit(e)} className="grid gap-4">
        {notice && <Notice tone="danger">{notice}</Notice>}
        <TextInput
          label={text.form.email}
          type="email"
          name="email"
          autoComplete="email"
          inputMode="email"
          maxLength={254}
          value={email}
          error={errors.email}
          onChange={(e) => setEmail(e.target.value)}
        />
        <PasswordInput
          label={text.form.password}
          name="password"
          autoComplete="new-password"
          maxLength={64}
          hint={text.form.passwordHint}
          value={password}
          error={errors.password}
          onChange={(e) => setPassword(e.target.value)}
        />
        <PasswordInput
          label={text.form.confirmPassword}
          name="confirm"
          autoComplete="new-password"
          maxLength={64}
          value={confirm}
          error={errors.confirm}
          onChange={(e) => setConfirm(e.target.value)}
        />
        <SubmitButton busy={busy} busyLabel={text.register.busy}>
          {text.register.submit}
        </SubmitButton>
        <p className="border-t border-border-strong pt-4 text-sm text-muted">
          {text.register.hasAccount}{' '}
          <Link to={paths.login} className="font-medium text-primary hover:underline">
            {text.register.toLogin}
          </Link>
        </p>
      </form>
    </AuthCard>
  )
}
