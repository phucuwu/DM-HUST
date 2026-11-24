import { Navigate, Outlet, useLocation, useSearchParams } from 'react-router'
import type { Role } from '../../api/types'
import { text } from '../../shared/messages'
import { ErrorState } from '../../shared/ui/ErrorState'
import { ForbiddenPage } from '../../shared/ui/ForbiddenPage'
import { LoadingState } from '../../shared/ui/LoadingState'
import { gatedPaths, homeFor } from './permissions'
import { loginPath, pathAfterSignIn } from './returnTo'
import { useAuth, useCurrentUser } from './useAuth'

// Signed-out users go to sign-in, keeping the page they asked for.
export function RequireAuth() {
  const auth = useAuth()
  const location = useLocation()

  if (auth.status === 'loading') return <LoadingState fullPage label={text.loadingSession} />
  if (auth.status === 'error') {
    return <ErrorState fullPage title={text.sessionLoadFailed} detail={text.checkNetwork} onRetry={auth.retry} />
  }
  if (auth.status === 'signedOut') return <Navigate to={loginPath(location.pathname + location.search)} replace />
  return <Outlet />
}

// While a gate is open, only the pages the backend allows in that state (AC-S1-F06-002-07, 003-03).
export function GateGuard() {
  const auth = useAuth()
  const location = useLocation()
  if (auth.status !== 'signedIn') return <Outlet />
  const allowed = gatedPaths(auth.gate)
  if (allowed && !allowed.includes(location.pathname)) return <Navigate to={homeFor(auth.user)} replace />
  return <Outlet />
}

export function RequireRole({ roles }: { roles: Role[] }) {
  const user = useCurrentUser()
  return roles.some((role) => user.roles.includes(role)) ? <Outlet /> : <ForbiddenPage />
}

// Sign-in and registration are for signed-out users only.
// After sign-in: the gate first, then an allowed returnTo, else home (AC-S1-F06-002-02).
export function PublicOnly() {
  const auth = useAuth()
  const [params] = useSearchParams()
  if (auth.status === 'loading') return <LoadingState fullPage label={text.loadingSession} />
  if (auth.status === 'signedIn') return <Navigate to={pathAfterSignIn(auth.user, params.get('returnTo'))} replace />
  return <Outlet />
}
