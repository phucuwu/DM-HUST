import { useRef, useState, type FormEvent } from 'react'
import { ErrorCode, isApiError } from '../../api/errors'
import { accountArea, accountDetail, text } from '../../shared/messages'
import { AuthCard, Notice, SubmitButton, TextInput } from '../../shared/ui/form'
import { emailError } from '../auth/validation'
import { refusalText, requestPasswordReset } from './api'
import { LoginLink } from './LoginLink'

// One email field; every accepted email gets the same answer, so nothing tells whether it has an account.
export function EmailRequestForm({ send }: { send: (email: string) => Promise<unknown> }) {
  const [email, setEmail] = useState('')
  const [fieldError, setFieldError] = useState<string | null>(null)
  const [error, setError] = useState<string | null>(null)
  const [busy, setBusy] = useState(false)
  const [sent, setSent] = useState(false)
  const busyRef = useRef(false)
  const t = accountArea.recovery

  const submit = async (event: FormEvent) => {
    event.preventDefault()
    if (busyRef.current) return
    const invalid = emailError(email)
    setFieldError(invalid)
    setError(null)
    if (invalid) return
    busyRef.current = true
    setBusy(true)
    try {
      await send(email.trim())
      setSent(true)
    } catch (cause) {
      const detail = isApiError(cause) && cause.code === ErrorCode.VALIDATION_FAILED ? cause.details.find((d) => d.field === 'email') : undefined
      if (detail) setFieldError(accountDetail(detail.code))
      else setError(refusalText(cause))
    } finally {
      busyRef.current = false
      setBusy(false)
    }
  }

  if (sent) {
    return (
      <div className="grid gap-4">
        <Notice tone="success">{t.acknowledgement}</Notice>
        <LoginLink />
      </div>
    )
  }
  return (
    <form noValidate onSubmit={(e) => void submit(e)} className="grid gap-4">
      {error && <Notice tone="danger">{error}</Notice>}
      <TextInput
        label={text.form.email}
        type="email"
        name="email"
        autoComplete="username"
        inputMode="email"
        maxLength={254}
        value={email}
        error={fieldError}
        onChange={(e) => setEmail(e.target.value)}
      />
      <SubmitButton busy={busy} busyLabel={t.sending}>
        {t.send}
      </SubmitButton>
      <LoginLink />
    </form>
  )
}

export function ForgotPasswordPage() {
  return (
    <AuthCard title={accountArea.recovery.forgotTitle} subtitle={accountArea.recovery.forgotSubtitle}>
      <EmailRequestForm send={requestPasswordReset} />
    </AuthCard>
  )
}
