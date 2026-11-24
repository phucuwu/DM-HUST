import type { Me, Role } from '../../api/types'
import { text } from '../../shared/messages'

// What each role may open and see in the menu, from backend/docs/ba/access-control-matrix.md.
// Only pages that exist are listed (AC-S1-F06-004-02). The backend still checks every call.

export const paths = {
  login: '/dang-nhap',
  register: '/dang-ky',
  changePassword: '/doi-mat-khau',
  profile: '/ho-so',
  home: '/',
} as const

export interface NavItem {
  to: string
  label: string
}

interface RouteRule {
  path: string
  roles: Role[] | 'any'
}

const ROUTES: RouteRule[] = [
  { path: paths.home, roles: 'any' },
  { path: paths.changePassword, roles: 'any' },
  { path: paths.profile, roles: ['STUDENT'] },
]

const NAV: (NavItem & { roles: Role[] | 'any' })[] = [
  { to: paths.home, label: text.nav.home, roles: 'any' },
  { to: paths.profile, label: text.nav.profile, roles: ['STUDENT'] },
]

const allows = (rule: Role[] | 'any', roles: Role[]) => rule === 'any' || rule.some((r) => roles.includes(r))

export function canAccess(roles: Role[], path: string): boolean {
  const pathname = path.split(/[?#]/)[0]
  const rule = ROUTES.find((r) => r.path === pathname)
  return rule ? allows(rule.roles, roles) : true
}

export type Gate = 'password' | 'profile' | null

// Mirrors the backend gates (AC-S1-F02-011-07, 013-01).
export function gateFor(me: Me): Gate {
  if (me.mustChangePassword) return 'password'
  if (me.classification === 'STUDENT' && me.profileStatus !== 'APPROVED') return 'profile'
  return null
}

// Pages a gated account may still open.
export function gatedPaths(gate: Gate): string[] | null {
  if (gate === 'password') return [paths.changePassword]
  if (gate === 'profile') return [paths.profile, paths.changePassword]
  return null
}

export function navFor(me: Me): NavItem[] {
  const allowed = gatedPaths(gateFor(me))
  return NAV.filter((item) => allows(item.roles, me.roles) && (!allowed || allowed.includes(item.to))).map(
    ({ to, label }) => ({ to, label }),
  )
}

export function homeFor(me: Me): string {
  const gate = gateFor(me)
  if (gate === 'password') return paths.changePassword
  if (gate === 'profile') return paths.profile
  return paths.home
}
