import { createContext } from 'react'
import type { Me } from '../../api/types'
import type { Gate } from './permissions'

export type AuthState =
  | { status: 'loading' }
  | { status: 'error'; retry: () => void }
  | { status: 'signedOut' }
  | { status: 'signedIn'; user: Me; gate: Gate }

export type AuthContextValue = AuthState & {
  signIn: (email: string, password: string) => Promise<Me>
  signOut: () => Promise<void>
  reloadMe: () => Promise<Me | null>
}

export const AuthContext = createContext<AuthContextValue | null>(null)
