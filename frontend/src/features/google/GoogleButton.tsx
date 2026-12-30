import { useState } from 'react'
import { ErrorCode, isApiError } from '../../api/errors'
import { accountArea } from '../../shared/messages'
import { Notice } from '../../shared/ui/form'
import { refusalText } from '../recovery/api'
import { startGoogleSignIn, useGoogleStart } from './api'

export function GoogleButton() {
  const [error, setError] = useState<string | null>(null)
  // A signed-out page cannot ask first, so the button goes once the server says it is not set up.
  const [unavailable, setUnavailable] = useState(false)
  const { busy, go } = useGoogleStart(startGoogleSignIn, (cause) => {
    if (isApiError(cause) && cause.code === ErrorCode.GOOGLE_NOT_CONFIGURED) setUnavailable(true)
    else setError(refusalText(cause))
  })

  if (unavailable) return <Notice tone="info">{accountArea.google.unavailable}</Notice>
  return (
    <div className="grid gap-3">
      <p className="flex items-center gap-3 text-xs text-muted">
        <span className="h-px flex-1 bg-border-strong" />
        {accountArea.login.or}
        <span className="h-px flex-1 bg-border-strong" />
      </p>
      {error && <Notice tone="danger">{error}</Notice>}
      <button
        type="button"
        disabled={busy}
        aria-busy={busy}
        onClick={() => {
          setError(null)
          go()
        }}
        className="h-11 w-full rounded-xl border border-border-strong bg-surface px-4 text-sm font-medium hover:bg-item-hover disabled:opacity-60"
      >
        {accountArea.login.google}
      </button>
    </div>
  )
}
