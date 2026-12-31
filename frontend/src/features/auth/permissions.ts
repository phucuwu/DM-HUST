import type { Me, Role } from '../../api/types'
import { accountArea, applications, finance, housing, notices, residency, text, invoices, payments } from '../../shared/messages'

// What each role may open and see in the menu, from backend/docs/ba/access-control-matrix.md and
// the field matrix in specs/003-student-accounts/spec.md. Only pages that exist are listed
// (AC-S1-F06-004-02). The backend still checks every call.

// Profile review belongs to Accommodation Staff since S2-F12 S8 (AC-S2-F12-009-01).
export const PROFILE_REVIEWER: Role = 'ACCOMMODATION_STAFF'

export const STAFF_ROLES: Role[] = [
  'HOUSING_MANAGER',
  'ACCOMMODATION_STAFF',
  'FINANCE_STAFF',
  'MAINTENANCE_STAFF',
  'SYSTEM_ADMINISTRATOR',
]

// Housing grants, as in OperationPermissions (S1-F09 Access table).
export const DIRECTORY_ROLES: Role[] = ['HOUSING_MANAGER', 'ACCOMMODATION_STAFF', 'FINANCE_STAFF', 'MAINTENANCE_STAFF']
export const ROOM_TYPE_READERS: Role[] = ['HOUSING_MANAGER', 'ACCOMMODATION_STAFF', 'FINANCE_STAFF']
export const DASHBOARD_ROLES: Role[] = ['HOUSING_MANAGER', 'ACCOMMODATION_STAFF']
// ROOM_RENT_HISTORY_READ and ROOM_CAPACITY_HISTORY_READ; not Finance (T014 decision).
export const HISTORY_ROLES: Role[] = ['HOUSING_MANAGER', 'ACCOMMODATION_STAFF']
// S2-F13 staff operations (specs/018-frontend-s2-applications/plan.md, decision 1).
export const ACCOMMODATION_STAFF_ROLES: Role[] = ['ACCOMMODATION_STAFF']
// S2-F27 (specs/027-frontend-s2-billing).
export const FINANCE_ROLES: Role[] = ['FINANCE_STAFF']
export const HOUSING_WRITER: Role = 'HOUSING_MANAGER'
// S2-F26: the teams that own notice failures and audit history.
export const RECORD_STAFF_ROLES: Role[] = ['ACCOMMODATION_STAFF', 'FINANCE_STAFF']

export const paths = {
  login: '/dang-nhap',
  register: '/dang-ky',
  changePassword: '/doi-mat-khau',
  profile: '/ho-so',
  correctionRequest: '/ho-so/yeu-cau-sua',
  history: '/ho-so/lich-su',
  documents: '/ho-so/giay-to',
  review: '/duyet-ho-so',
  corrections: '/yeu-cau-sua-ho-so',
  students: '/sinh-vien',
  student: (accountId: string) => `/sinh-vien/${accountId}`,
  buildings: '/toa-nha',
  building: (id: string) => `/toa-nha/${id}`,
  roomTypes: '/loai-phong',
  roomType: (id: string) => `/loai-phong/${id}`,
  rooms: '/phong',
  room: (id: string) => `/phong/${id}`,
  occupancy: '/tinh-hinh-cho-o',
  roomHistory: '/lich-su-phong',
  intakes: '/dot-dang-ky',
  myApplications: '/ho-so-dang-ky',
  myApplication: (id: string) => `/ho-so-dang-ky/${id}`,
  intakeAdmin: '/quan-ly-dot',
  intakeAdminOne: (id: string) => `/quan-ly-dot/${id}`,
  reviewList: '/xet-duyet',
  reviewApplication: (id: string) => `/xet-duyet/${id}`,
  appeals: '/khieu-nai',
  myRoom: '/phong-cua-toi',
  myAssignment: (id: string) => `/phong-cua-toi/${id}`,
  allocation: '/xep-phong',
  assignments: '/luu-tru',
  assignment: (id: string) => `/luu-tru/${id}`,
  cancellationRequests: '/yeu-cau-huy-cho',
  workLists: '/can-xu-ly',
  clearances: '/hoan-tat-tra-phong',
  // S2-F26
  notices: '/thong-bao',
  noticeFailures: '/thu-gui-loi',
  debtReport: '/bao-cao-cong-no',
  auditHistory: '/lich-su-thay-doi',
  monthClose: '/tai-chinh/chot-thang',
  meters: '/tai-chinh/cong-to',
  meter: (id: string) => `/tai-chinh/cong-to/${id}`,
  readings: '/tai-chinh/chi-so',
  meterImport: (id: string) => `/tai-chinh/chi-so/nhap/${id}`,
  reading: (id: string) => `/tai-chinh/chi-so/${id}`,
  invoices: '/tai-chinh/hoa-don',
  invoice: (id: string) => `/tai-chinh/hoa-don/${id}`,
  results: '/tai-chinh/ket-qua',
  result: (id: string) => `/tai-chinh/ket-qua/${id}`,
  home: '/',
  // S2-F25. The reset, confirmation and Google result paths are fixed by the backend.
  forgotPassword: '/quen-mat-khau',
  temporaryPasswordRequest: '/yeu-cau-mat-khau-tam',
  resetPassword: '/reset-password',
  temporaryPasswordConfirm: '/temporary-password/confirm',
  googleResult: '/google/result',
  googleAccount: '/tai-khoan-google',
  staffAccounts: '/tai-khoan-can-bo',
  buildingAccess: '/phan-cong-toa-nha',
  // S2-F28
  myInvoices: '/hoa-don',
  myInvoice: (id: string) => `/hoa-don/${id}`,
  claimQueue: '/tai-chinh/thanh-toan',
  receiptExceptions: '/tai-chinh/giao-dich',
  receivingAccounts: '/tai-chinh/tai-khoan-nhan',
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
  { path: paths.documents, roles: ['STUDENT'] },
  { path: paths.intakes, roles: ['STUDENT'] },
  { path: paths.myApplications, roles: ['STUDENT'], prefix: true },
  { path: paths.intakeAdmin, roles: ACCOMMODATION_STAFF_ROLES, prefix: true },
  { path: paths.reviewList, roles: ACCOMMODATION_STAFF_ROLES, prefix: true },
  { path: paths.appeals, roles: ACCOMMODATION_STAFF_ROLES },
  { path: paths.myRoom, roles: ['STUDENT'], prefix: true },
  { path: paths.allocation, roles: ACCOMMODATION_STAFF_ROLES },
  { path: paths.assignments, roles: ACCOMMODATION_STAFF_ROLES, prefix: true },
  { path: paths.cancellationRequests, roles: ACCOMMODATION_STAFF_ROLES },
  { path: paths.workLists, roles: ACCOMMODATION_STAFF_ROLES },
  { path: paths.clearances, roles: ACCOMMODATION_STAFF_ROLES },
  { path: paths.review, roles: [PROFILE_REVIEWER] },
  { path: '/tai-chinh', roles: FINANCE_ROLES, prefix: true },
  { path: paths.corrections, roles: ['SYSTEM_ADMINISTRATOR'] },
  { path: paths.students, roles: STAFF_ROLES, prefix: true },
  { path: paths.staffAccounts, roles: ['SYSTEM_ADMINISTRATOR'] },
  { path: paths.buildingAccess, roles: ACCOMMODATION_STAFF_ROLES },
  { path: paths.googleAccount, roles: 'any' },
  { path: paths.buildings, roles: DIRECTORY_ROLES, prefix: true },
  { path: paths.roomTypes, roles: ROOM_TYPE_READERS, prefix: true },
  { path: paths.rooms, roles: DIRECTORY_ROLES, prefix: true },
  { path: paths.occupancy, roles: DASHBOARD_ROLES },
  { path: paths.roomHistory, roles: HISTORY_ROLES },
  // S2-F26
  { path: paths.notices, roles: ['STUDENT'] },
  { path: paths.noticeFailures, roles: RECORD_STAFF_ROLES },
  { path: paths.debtReport, roles: ['FINANCE_STAFF'] },
  { path: paths.auditHistory, roles: RECORD_STAFF_ROLES },
  // S2-F28. The Finance pages fall under the /tai-chinh rule above.
  { path: paths.myInvoices, roles: ['STUDENT'], prefix: true },
]

const NAV: (NavItem & { roles: Rule })[] = [
  { to: paths.home, get label() { return text.nav.home }, roles: 'any' },
  { to: paths.profile, get label() { return text.nav.profile }, roles: ['STUDENT'] },
  { to: paths.intakes, get label() { return applications.nav.intakes }, roles: ['STUDENT'] },
  { to: paths.myApplications, get label() { return applications.nav.mine }, roles: ['STUDENT'] },
  { to: paths.myRoom, get label() { return residency.nav.myRoom }, roles: ['STUDENT'] },
  { to: paths.myInvoices, get label() { return invoices.nav }, roles: ['STUDENT'] },
  { to: paths.students, get label() { return text.nav.students }, roles: STAFF_ROLES },
  { to: paths.review, get label() { return text.nav.review }, roles: [PROFILE_REVIEWER] },
  { to: paths.corrections, get label() { return text.nav.corrections }, roles: ['SYSTEM_ADMINISTRATOR'] },
  { to: paths.staffAccounts, get label() { return accountArea.nav.staffAccounts }, roles: ['SYSTEM_ADMINISTRATOR'] },
  { to: paths.buildingAccess, get label() { return accountArea.nav.buildingAccess }, roles: ACCOMMODATION_STAFF_ROLES },
  { to: paths.intakeAdmin, get label() { return applications.nav.intakeAdmin }, roles: ACCOMMODATION_STAFF_ROLES },
  { to: paths.reviewList, get label() { return applications.nav.review }, roles: ACCOMMODATION_STAFF_ROLES },
  { to: paths.appeals, get label() { return applications.nav.appeals }, roles: ACCOMMODATION_STAFF_ROLES },
  { to: paths.allocation, get label() { return residency.nav.allocation }, roles: ACCOMMODATION_STAFF_ROLES },
  { to: paths.assignments, get label() { return residency.nav.assignments }, roles: ACCOMMODATION_STAFF_ROLES },
  { to: paths.cancellationRequests, get label() { return residency.nav.requests }, roles: ACCOMMODATION_STAFF_ROLES },
  { to: paths.workLists, get label() { return residency.nav.workLists }, roles: ACCOMMODATION_STAFF_ROLES },
  { to: paths.clearances, get label() { return residency.nav.clearances }, roles: ACCOMMODATION_STAFF_ROLES },
  { to: paths.monthClose, get label() { return finance.nav.monthClose }, roles: FINANCE_ROLES },
  { to: paths.meters, get label() { return finance.nav.meters }, roles: FINANCE_ROLES },
  { to: paths.readings, get label() { return finance.nav.readings }, roles: FINANCE_ROLES },
  { to: paths.invoices, get label() { return finance.nav.invoices }, roles: FINANCE_ROLES },
  { to: paths.claimQueue, get label() { return payments.nav.claims }, roles: FINANCE_ROLES },
  { to: paths.receiptExceptions, get label() { return payments.nav.exceptions }, roles: FINANCE_ROLES },
  { to: paths.receivingAccounts, get label() { return payments.nav.accounts }, roles: FINANCE_ROLES },
  { to: paths.occupancy, get label() { return housing.nav.occupancy }, roles: DASHBOARD_ROLES },
  { to: paths.buildings, get label() { return housing.nav.buildings }, roles: DIRECTORY_ROLES },
  { to: paths.roomTypes, get label() { return housing.nav.roomTypes }, roles: ROOM_TYPE_READERS },
  { to: paths.rooms, get label() { return housing.nav.rooms }, roles: DIRECTORY_ROLES },
  { to: paths.roomHistory, get label() { return housing.nav.history }, roles: HISTORY_ROLES },
  // S2-F26
  { to: paths.notices, get label() { return notices.nav.notices }, roles: ['STUDENT'] },
  { to: paths.noticeFailures, get label() { return notices.nav.failures }, roles: RECORD_STAFF_ROLES },
  { to: paths.debtReport, get label() { return notices.nav.debtReport }, roles: ['FINANCE_STAFF'] },
  { to: paths.auditHistory, get label() { return notices.nav.audit }, roles: RECORD_STAFF_ROLES },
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
