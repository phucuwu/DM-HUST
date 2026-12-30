import { useCallback, useEffect, useRef, type ReactNode } from 'react'
import { useQuery, useQueryClient } from '@tanstack/react-query'
import { useLocation, useNavigate } from 'react-router'
import { setApiListener } from '../../api/client'
import { clearLocalizedMessages } from '../../shared/messages'
import { fetchMe, login, logout, meQueryKey, PASSWORD_GATE, type MeResult } from './api'
import { AuthContext, type AuthContextValue, type AuthState } from './authContext'
import { gateFor, paths } from './permissions'
import { loginPath } from './returnTo'

export function AuthProvider({ children }: { children: ReactNode }) {
  const queryClient = useQueryClient()
  const navigate = useNavigate()
  const location = useLocation()
  const currentPath = useRef('')
  currentPath.current = location.pathname + location.search

  const me = useQuery({ queryKey: meQueryKey, queryFn: fetchMe, staleTime: Infinity, retry: false })

  const endSession = useCallback(
    (to: string) => {
      queryClient.clear()
      queryClient.setQueryData(meQueryKey, null)
      clearLocalizedMessages()
      navigate(to, { replace: true })
    },
    [queryClient, navigate],
  )

  // Several requests can expire at once; only the first one decides where to go.
  const expiredHandled = useRef(false)
  useEffect(() => {
    if (me.data) expiredHandled.current = false
  }, [me.data])

  useEffect(() => {
    setApiListener((event) => {
      if (event.type === 'session-expired') {
        const signedIn = queryClient.getQueryData<MeResult>(meQueryKey)
        if (!signedIn || expiredHandled.current) return
        expiredHandled.current = true
        endSession(loginPath(currentPath.current, 'expired'))
      } else {
        // PASSWORD_CHANGE_REQUIRED or PROFILE_NOT_APPROVED: reload Me, the gate guard redirects.
        // Only reload a loaded account. While Me itself is loading or at the password gate,
        // GET /api/me answers 403, and reloading again would loop.
        const cached = queryClient.getQueryData<MeResult>(meQueryKey)
        if (!cached || cached === PASSWORD_GATE) return
        void queryClient.invalidateQueries({ queryKey: meQueryKey })
      }
    })
    return () => setApiListener(null)
  }, [queryClient, endSession])

  const signIn = useCallback(
    async (email: string, password: string) => {
      const user = await login(email, password)
      queryClient.setQueryData(meQueryKey, user)
      return user
    },
    [queryClient],
  )

  const signOut = useCallback(async () => {
    await logout()
    endSession(paths.login)
  }, [endSession])

  const reloadMe = useCallback(() => queryClient.fetchQuery({ queryKey: meQueryKey, queryFn: fetchMe }), [queryClient])

  const state: AuthState = me.isPending
    ? { status: 'loading' }
    : me.isError
      ? { status: 'error', retry: () => void me.refetch() }
      : me.data === PASSWORD_GATE
        ? { status: 'passwordGate' }
        : me.data
          ? { status: 'signedIn', user: me.data, gate: gateFor(me.data) }
          : { status: 'signedOut' }

  const value: AuthContextValue = { ...state, signIn, signOut, reloadMe }
  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>
}
