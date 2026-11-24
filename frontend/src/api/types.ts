// Shapes from the agreed contracts:
// specs/002-identity-session/contracts/identity-api.yaml
// specs/003-student-accounts/contracts/student-api.yaml
// specs/005-occupancy-read-access/contracts/occupancy-api.yaml

export interface FieldError {
  field: string
  code: string
  message: string
}

export type Envelope<T> =
  | { success: true; data: T; message: string | null }
  | { success: false; data: null; error: { code: string; message: string; details?: FieldError[] } }

export interface Page<T> {
  items: T[]
  page: number
  size: number
  totalElements: number
  totalPages: number
}

export const ROLES = [
  'STUDENT',
  'HOUSING_MANAGER',
  'ACCOMMODATION_STAFF',
  'FINANCE_STAFF',
  'MAINTENANCE_STAFF',
  'SYSTEM_ADMINISTRATOR',
] as const

export type Role = (typeof ROLES)[number]

export type Classification = 'STUDENT' | 'STAFF'

export type ProfileStatus = 'NOT_SUBMITTED' | 'PENDING' | 'APPROVED' | 'REJECTED'

export interface Me {
  accountId: string
  email: string
  classification: Classification
  fullName: string | null
  roles: Role[]
  mustChangePassword: boolean
  profileStatus: ProfileStatus | null
}

export interface AccountSummary {
  accountId: string
  email: string
  classification: Classification
}

export interface StudentHome {
  profile: { studentId: string | null; fullName: string | null; profileStatus: ProfileStatus | null }
  room: { state: 'UNASSIGNED' }
  adminChangeNotice: { changedAt: string } | null
}

export interface OccupancyMeasures {
  totalBeds: number | null
  reserved: number | null
  physical: number | null
  freeCapacity: number | null
}

export interface OccupancyBuilding extends OccupancyMeasures {
  building: string
}

export interface OccupancySnapshot {
  reference: string
  source: 'SYNTHETIC_DEV_ONLY' | 'UNAVAILABLE'
  buildings: OccupancyBuilding[]
}
