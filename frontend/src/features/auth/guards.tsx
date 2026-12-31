import { lazy, Suspense, useState } from 'react'
import { Navigate, Outlet, useLocation, useSearchParams } from 'react-router'
import type { Role } from '../../api/types'
import { text } from '../../shared/messages'
import { Brand } from '../../shared/ui/Brand'
import { ErrorState } from '../../shared/ui/ErrorState'
import { ForbiddenPage } from '../../shared/ui/ForbiddenPage'
import { LoadingState } from '../../shared/ui/LoadingState'
import { gatedPaths, homeFor, paths } from './permissions'
import { loginPath, pathAfterSignIn } from './returnTo'
import { useAuth, useCurrentUser } from './useAuth'

const ChangePasswordPage = lazy(() =>
  import('./ChangePasswordPage').then((module) => ({ default: module.ChangePasswordPage })),
)

// Signed-out users go to sign-in, keeping the page they asked for.
export function RequireAuth() {
  const auth = useAuth()
  const location = useLocation()

  if (auth.status === 'loading') return <LoadingState fullPage label={text.loadingSession} />
  if (auth.status === 'error') {
    return <ErrorState fullPage title={text.sessionLoadFailed} detail={text.checkNetwork} onRetry={auth.retry} />
  }
  if (auth.status === 'signedOut') return <Navigate to={loginPath(location.pathname + location.search)} replace />
  if (auth.status === 'passwordGate') {
    if (location.pathname !== paths.changePassword) return <Navigate to={paths.changePassword} replace />
    return <ForcedPasswordScreen />
  }
  return <Outlet />
}

// Full-page change-password with sign out, used when no account data can be loaded (AC-S1-F06-003-03).
function ForcedPasswordScreen() {
  const { signOut } = useAuth()
  const [failed, setFailed] = useState(false)
  return (
    <div className="mx-auto grid min-h-dvh max-w-md content-center gap-4 px-4 py-10">
      <Brand />
      <Suspense fallback={<LoadingState />}>
        <ChangePasswordPage />
      </Suspense>
      {failed && <p role="alert" className="text-sm text-danger">{text.signOutFailed}</p>}
      <button
        type="button"
        onClick={() => void signOut().catch(() => setFailed(true))}
        className="h-10 w-fit rounded-xl bg-danger-bg px-4 text-sm font-medium text-danger hover:bg-danger-bg-hover"
      >
        {text.signOut}
      </button>
    </div>
  )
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
  if (auth.status === 'passwordGate') return <Navigate to={paths.changePassword} replace />
  return <Outlet />
}
