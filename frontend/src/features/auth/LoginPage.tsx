import { useRef, useState, type FormEvent } from 'react'
import { Link, useLocation, useSearchParams } from 'react-router'
import { ErrorCode, isApiError } from '../../api/errors'
import { accountArea, messageFor, text } from '../../shared/messages'
import { AuthCard, Notice, PasswordInput, SubmitButton, TextInput } from '../../shared/ui/form'
import { GoogleButton } from '../google/GoogleButton'
import { paths } from './permissions'
import { useAuth } from './useAuth'

export interface LoginState {
  registeredEmail?: string
}

// After a successful sign-in, PublicOnly sends the user on (AC-S1-F06-002-02).
export function LoginPage() {
  const { signIn } = useAuth()
  const [params] = useSearchParams()
  const location = useLocation()
  const registeredEmail = (location.state as LoginState | null)?.registeredEmail

  const [email, setEmail] = useState(registeredEmail ?? '')
  const [password, setPassword] = useState('')
  const [error, setError] = useState<string | null>(null)
  const [busy, setBusy] = useState(false)
  const busyRef = useRef(false)

  const expired = params.get('reason') === 'expired'

  const submit = async (event: FormEvent) => {
    event.preventDefault()
    if (busyRef.current) return
    if (!email.trim() || !password) {
      setError(!email.trim() ? text.form.emailRequired : text.form.passwordRequired)
      return
    }
    busyRef.current = true
    setBusy(true)
    setError(null)
    try {
      await signIn(email.trim(), password)
    } catch (cause) {
      const code = isApiError(cause) ? cause.code : ErrorCode.UNKNOWN
      // One message for every credential failure; nothing tells whether the account exists.
      if (code === ErrorCode.AUTH_INVALID_CREDENTIALS || code === ErrorCode.VALIDATION_FAILED) {
        setError(messageFor(ErrorCode.AUTH_INVALID_CREDENTIALS))
        setPassword('')
      } else if (isApiError(cause) && cause.status >= 500) {
        setError(messageFor(ErrorCode.NETWORK_ERROR))
      } else {
        setError(messageFor(code))
      }
      busyRef.current = false
      setBusy(false)
    }
  }

  return (
    <AuthCard title={text.login.title} subtitle={text.login.subtitle}>
      <form noValidate onSubmit={(e) => void submit(e)} className="grid gap-4">
        {registeredEmail && !error && <Notice tone="success">{text.registered}</Notice>}
        {expired && !error && <Notice tone="warning">{text.sessionExpired}</Notice>}
        {error && <Notice tone="danger">{error}</Notice>}

        <TextInput
          label={text.form.email}
          type="email"
          name="email"
          autoComplete="username"
          inputMode="email"
          maxLength={254}
          value={email}
          onChange={(e) => setEmail(e.target.value)}
        />
        <PasswordInput
          label={text.form.password}
          name="password"
          autoComplete="current-password"
          maxLength={64}
          value={password}
          onChange={(e) => setPassword(e.target.value)}
        />
        <Link to={paths.forgotPassword} className="-mt-2 justify-self-end text-sm font-medium text-primary hover:underline">
          {accountArea.login.forgot}
        </Link>
        <SubmitButton busy={busy} busyLabel={text.login.busy}>
          {text.login.submit}
        </SubmitButton>
        <GoogleButton />

        <Link to={paths.temporaryPasswordRequest} className="text-sm text-muted hover:text-foreground hover:underline">
          {accountArea.login.replacement}
        </Link>
        <p className="border-t border-border-strong pt-4 text-sm text-muted">
          {text.login.noAccount}{' '}
          <Link to={paths.register} className="font-medium text-primary hover:underline">
            {text.login.toRegister}
          </Link>
        </p>
      </form>
    </AuthCard>
  )
}
