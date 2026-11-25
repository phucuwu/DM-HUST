import { createContext } from 'react'
import type { Me } from '../../api/types'
import type { MeResult } from './api'
import type { Gate } from './permissions'

export type AuthState =
  | { status: 'loading' }
  | { status: 'error'; retry: () => void }
  | { status: 'signedOut' }
  | { status: 'signedIn'; user: Me; gate: Gate }
  // Temporary password after a reload: the backend shows no account data until it is changed.
  | { status: 'passwordGate' }

export type AuthContextValue = AuthState & {
  signIn: (email: string, password: string) => Promise<Me>
  signOut: () => Promise<void>
  reloadMe: () => Promise<MeResult>
}

export const AuthContext = createContext<AuthContextValue | null>(null)
