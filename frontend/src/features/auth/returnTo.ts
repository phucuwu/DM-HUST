import type { Me } from '../../api/types'
import { canAccess, gateFor, homeFor, paths } from './permissions'

const AUTH_PAGES: string[] = [paths.login, paths.register]

// Only a path on this site, starting with a single "/" (AC-S1-F06-002-06).
export function safeReturnTo(value: string | null | undefined): string | null {
  if (!value) return null
  if (!value.startsWith('/') || value.startsWith('//') || value.includes('\\')) return null
  if (AUTH_PAGES.includes(value.split(/[?#]/)[0])) return null
  return value
}

// Gate first, then returnTo if the roles allow it, else home (AC-S1-F06-002-02).
export function pathAfterSignIn(me: Me, returnTo: string | null | undefined): string {
  if (gateFor(me)) return homeFor(me)
  const safe = safeReturnTo(returnTo)
  if (safe && canAccess(me.roles, safe)) return safe
  return homeFor(me)
}

export function loginPath(returnTo?: string, reason?: 'expired'): string {
  const params = new URLSearchParams()
  if (reason) params.set('reason', reason)
  const safe = safeReturnTo(returnTo)
  if (safe && safe !== '/') params.set('returnTo', safe)
  const query = params.toString()
  return query ? `${paths.login}?${query}` : paths.login
}
