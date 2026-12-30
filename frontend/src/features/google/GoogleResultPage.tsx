import { useQueryClient } from '@tanstack/react-query'
import { useEffect, useState } from 'react'
import { Link, Navigate, useLocation, useNavigate, useSearchParams } from 'react-router'
import { accountArea, text } from '../../shared/messages'
import { ErrorState } from '../../shared/ui/ErrorState'
import { AuthCard, Notice } from '../../shared/ui/form'
import { LoadingState } from '../../shared/ui/LoadingState'
import { homeFor, paths } from '../auth/permissions'
import { useAuth } from '../auth/useAuth'
import { linkClass, LoginLink } from '../recovery/LoginLink'
import { googleKey } from './api'

// Where the Google callback sends the browser. Only fixed texts are shown, never the address.
export function GoogleResultPage() {
  const auth = useAuth()
  const [params] = useSearchParams()
  const { pathname, search } = useLocation()
  const navigate = useNavigate()
  const queryClient = useQueryClient()
  const [{ outcome, reason }] = useState(() => ({ outcome: params.get('outcome'), reason: params.get('reason') }))
  const t = accountArea.google
  const signingIn = outcome === 'signed-in'
  // A signed-in browser leaves this page; anything else drops the parameters and stays.
  const leaving = signingIn && (auth.status === 'signedIn' || auth.status === 'passwordGate')
  const waiting = signingIn && auth.status === 'loading'

  useEffect(() => {
    if (search && !leaving && !waiting) navigate(pathname, { replace: true })
  }, [search, leaving, waiting, pathname, navigate])

  useEffect(() => {
    if (outcome) void queryClient.invalidateQueries({ queryKey: googleKey })
  }, [outcome, queryClient])

  if (leaving) return <Navigate to={auth.status === 'signedIn' ? homeFor(auth.user) : paths.changePassword} replace />
  if (auth.status === 'loading') return <LoadingState fullPage label={text.loadingSession} />
  if (signingIn && auth.status === 'error') {
    return <ErrorState fullPage title={text.sessionLoadFailed} detail={text.checkNetwork} onRetry={auth.retry} />
  }

  const reasons = t.reasons as Record<string, string>
  const failure = signingIn ? t.signInFailed : (reason && Object.prototype.hasOwnProperty.call(reasons, reason) ? reasons[reason] : t.fallback)

  return (
    <AuthCard title={t.resultTitle} subtitle={t.resultSubtitle}>
      <div className="grid gap-4">
        {outcome === 'linked' ? <Notice tone="success">{t.linked}</Notice> : <Notice tone="danger">{failure}</Notice>}
        {outcome === 'linked' || auth.status === 'signedIn' ? (
          <Link to={paths.googleAccount} className={linkClass}>
            {t.toLink}
          </Link>
        ) : (
          <LoginLink />
        )}
      </div>
    </AuthCard>
  )
}
