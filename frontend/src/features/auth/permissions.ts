import type { Me, Role } from '../../api/types'
import { text } from '../../shared/messages'

// What each role may open and see in the menu, from backend/docs/ba/access-control-matrix.md and
// the field matrix in specs/003-student-accounts/spec.md. Only pages that exist are listed
// (AC-S1-F06-004-02). The backend still checks every call.

// The identity contract lets only the Housing Manager review profiles. The BA has moved this to
// Accommodation Staff (Sprint_2_Role_Responsibilities_Decision.md); change it here together with
// the backend (OPEN-F07-3, OPEN-F06-7).
export const PROFILE_REVIEWER: Role = 'HOUSING_MANAGER'

export const STAFF_ROLES: Role[] = [
  'HOUSING_MANAGER',
  'ACCOMMODATION_STAFF',
  'FINANCE_STAFF',
  'MAINTENANCE_STAFF',
  'SYSTEM_ADMINISTRATOR',
]

export const paths = {
  login: '/dang-nhap',
  register: '/dang-ky',
  changePassword: '/doi-mat-khau',
  profile: '/ho-so',
  correctionRequest: '/ho-so/yeu-cau-sua',
  history: '/ho-so/lich-su',
  review: '/duyet-ho-so',
  corrections: '/yeu-cau-sua-ho-so',
  students: '/sinh-vien',
  student: (accountId: string) => `/sinh-vien/${accountId}`,
  home: '/',
} as const

export interface NavItem {
  to: string
  label: string
}

type Rule = Role[] | 'any'

// Exact paths, then prefixes for pages with an id.
const ROUTES: { path: string; roles: Rule; prefix?: boolean }[] = [
  { path: paths.home, roles: 'any' },
  { path: paths.changePassword, roles: 'any' },
  { path: paths.profile, roles: ['STUDENT'] },
  { path: paths.correctionRequest, roles: ['STUDENT'] },
  { path: paths.history, roles: ['STUDENT'] },
  { path: paths.review, roles: [PROFILE_REVIEWER] },
  { path: paths.corrections, roles: ['SYSTEM_ADMINISTRATOR'] },
  { path: paths.students, roles: STAFF_ROLES, prefix: true },
]

const NAV: (NavItem & { roles: Rule })[] = [
  { to: paths.home, label: text.nav.home, roles: 'any' },
  { to: paths.profile, label: text.nav.profile, roles: ['STUDENT'] },
  { to: paths.students, label: text.nav.students, roles: STAFF_ROLES },
  { to: paths.review, label: text.nav.review, roles: [PROFILE_REVIEWER] },
  { to: paths.corrections, label: text.nav.corrections, roles: ['SYSTEM_ADMINISTRATOR'] },
]

const allows = (rule: Rule, roles: Role[]) => rule === 'any' || rule.some((r) => roles.includes(r))

export function canAccess(roles: Role[], path: string): boolean {
  const pathname = path.split(/[?#]/)[0]
  const rule =
    ROUTES.find((r) => r.path === pathname) ?? ROUTES.find((r) => r.prefix && pathname.startsWith(`${r.path}/`))
  return rule ? allows(rule.roles, roles) : true
}

export function hasRole(me: Me, role: Role): boolean {
  return me.roles.includes(role)
}

export type Gate = 'password' | 'profile' | null

// Mirrors the backend gates (AC-S1-F02-011-07, 013-01).
export function gateFor(me: Me): Gate {
  if (me.mustChangePassword) return 'password'
  if (me.classification === 'STUDENT' && me.profileStatus !== 'APPROVED') return 'profile'
  return null
}

// Pages a gated account may still open: own profile, its history, password, sign out.
export function gatedPaths(gate: Gate): string[] | null {
  if (gate === 'password') return [paths.changePassword]
  if (gate === 'profile') return [paths.profile, paths.history, paths.changePassword]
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
