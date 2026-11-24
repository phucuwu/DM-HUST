import { useContext } from 'react'
import type { Me } from '../../api/types'
import { AuthContext } from './authContext'

export function useAuth() {
  const value = useContext(AuthContext)
  if (!value) throw new Error('useAuth must be used inside <AuthProvider>')
  return value
}

// For components rendered only behind RequireAuth.
export function useCurrentUser(): Me {
  const auth = useAuth()
  if (auth.status !== 'signedIn') throw new Error('useCurrentUser needs a signed-in user')
  return auth.user
}
