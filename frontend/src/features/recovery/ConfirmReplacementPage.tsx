import { useRef, useState, type FormEvent } from 'react'
import { Link } from 'react-router'
import { ErrorCode, isApiError } from '../../api/errors'
import { accountArea } from '../../shared/messages'
import { AuthCard, Notice, SubmitButton } from '../../shared/ui/form'
import { paths } from '../auth/permissions'
import { confirmReplacement, refusalText } from './api'
import { linkClass, LoginLink } from './LoginLink'
import { useLinkToken } from './useLinkToken'

// Nothing is sent until the button is pressed, so opening the link changes nothing.
export function ConfirmReplacementPage() {
  const token = useLinkToken()
  const [error, setError] = useState<string | null>(null)
  const [busy, setBusy] = useState(false)
  const [state, setState] = useState<'form' | 'done' | 'unusable'>(token ? 'form' : 'unusable')
  const busyRef = useRef(false)
  const t = accountArea.recovery

  const submit = async (event: FormEvent) => {
    event.preventDefault()
    if (busyRef.current || !token) return
    busyRef.current = true
    setBusy(true)
    setError(null)
    try {
      await confirmReplacement(token)
      setState('done')
    } catch (cause) {
      if (isApiError(cause) && cause.code === ErrorCode.LINK_UNUSABLE) setState('unusable')
      else setError(refusalText(cause))
    } finally {
      busyRef.current = false
      setBusy(false)
    }
  }

  return (
    <AuthCard title={t.confirmTitle} subtitle={t.confirmSubtitle}>
      {state === 'unusable' && (
        <div className="grid gap-4">
          <Notice tone="danger">{t.linkUnusable}</Notice>
          <Link to={paths.temporaryPasswordRequest} className={linkClass}>
            {accountArea.login.replacement}
          </Link>
        </div>
      )}
      {state === 'done' && (
        <div className="grid gap-4">
          <Notice tone="success">{t.confirmDone}</Notice>
          <LoginLink />
        </div>
      )}
      {state === 'form' && (
        <form noValidate onSubmit={(e) => void submit(e)} className="grid gap-4">
          {error && <Notice tone="danger">{error}</Notice>}
          <p className="text-sm">{t.confirmText}</p>
          <SubmitButton busy={busy} busyLabel={t.confirming}>
            {t.confirm}
          </SubmitButton>
        </form>
      )}
    </AuthCard>
  )
}
