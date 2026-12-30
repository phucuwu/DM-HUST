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

export interface OccupancyRoom extends OccupancyBuilding {
  roomId: string | null
  floor: number
  roomNumber: string
  roomStatus: 'Available' | 'UnderMaintenance' | 'Inactive'
  roomType: string | null
  typeStatus: string | null
  allocatableNow: boolean | null
}

export interface OccupancySnapshot {
  reference: string
  source: 'SYNTHETIC_DEV_ONLY' | 'UNAVAILABLE'
  rooms: OccupancyRoom[]
  buildings: OccupancyBuilding[]
}

// S1-F07 and S1-F08

export type EnrollmentStatus = 'STUDYING' | 'ON_LEAVE' | 'GRADUATED' | 'WITHDRAWN'
export type Gender = 'MALE' | 'FEMALE' | 'OTHER'
export type AccountStatus = 'ACTIVE' | 'INACTIVE'

export interface StudentProfileInput {
  studentId: string
  fullName: string
  phone: string | null
  faculty: string | null
  academicProgram: string | null
  enrollmentStatus: EnrollmentStatus | null
  gender: Gender | null
}

// identity-api.yaml#/components/schemas/StudentProfile
export interface StudentProfile extends StudentProfileInput {
  accountId: string
  email: string
  status: 'PENDING' | 'APPROVED' | 'REJECTED'
  submittedAt: string
  rejectionReason: string | null
  version: number
}

export type HistoryEvent =
  | 'PROFILE_SUBMITTED'
  | 'PROFILE_APPROVED'
  | 'PROFILE_REJECTED'
  | 'PROFILE_CORRECTED'
  | 'PROFILE_PHONE_UPDATED'
  | 'CORRECTION_REQUESTED'
  | 'CORRECTION_REQUEST_APPROVED'
  | 'CORRECTION_REQUEST_REJECTED'

export interface HistoryEntry {
  occurredAt: string
  event: HistoryEvent
  actorRole: 'STUDENT' | 'HOUSING_MANAGER' | 'ACCOMMODATION_STAFF' | 'SYSTEM_ADMINISTRATOR' | 'UNKNOWN'
  changes: { field: string; oldValue: string | null; newValue: string | null }[]
  reason: string | null
}

export type CorrectableField = 'fullName' | 'email' | 'faculty' | 'academicProgram' | 'enrollmentStatus' | 'gender'

export interface CorrectionRequest {
  requestId: string
  status: 'OPEN' | 'APPROVED' | 'REJECTED'
  changes: Partial<Record<CorrectableField, string>>
  reason: string
  submittedAt: string
  decidedAt: string | null
  decisionReason: string | null
  studentId?: string
  fullName?: string
}

// student-api.yaml: every property except accountId may be absent, by role.
export interface StudentProfileView {
  accountId: string
  studentId?: string
  fullName?: string
  email?: string
  phone?: string | null
  faculty?: string | null
  academicProgram?: string | null
  enrollmentStatus?: EnrollmentStatus | null
  gender?: Gender | null
  profileStatus?: 'PENDING' | 'APPROVED' | 'REJECTED'
  rejectionReason?: string | null
  reviewedAt?: string | null
  reviewedByRole?: string | null
  accountStatus?: AccountStatus
  version?: number
}

export interface ProfileCorrection {
  version: number
  fullName?: string
  email?: string
  faculty?: string | null
  academicProgram?: string | null
  enrollmentStatus?: EnrollmentStatus | null
  gender?: Gender | null
}

export interface AccountStateChange {
  accountId: string
  accountStatus: AccountStatus
  changed: boolean
}

// S1-F09: specs/004-housing/contracts/housing-api.md (incl. directory addendum)

export type RecordStatus = 'ACTIVE' | 'INACTIVE'
export type RoomStatus = 'AVAILABLE' | 'UNDER_MAINTENANCE' | 'INACTIVE'

export interface Building {
  id: string
  code: string
  address: string
  floorCount: number
  status: RecordStatus
  version: number
}

export interface RoomType {
  id: string
  name: string
  description: string | null
  status: RecordStatus
  capacityVersion: number
  bedCapacity: number
  // Absent without CURRENT_RENT_READ.
  monthlyRent?: number
  rentEffectiveFrom: string | null
  version: number
}

export interface Room {
  id: string
  buildingId: string
  buildingCode: string
  floor: string
  roomNumber: string
  status: RoomStatus
  roomTypeId: string
  roomTypeName: string
  capacityVersion: number
  bedCapacity: number
  monthlyRent?: number
  version: number
}

// S1-F10: readRoomRentHistory, readRoomCapacityHistory (occupancy-api.yaml)
export interface RoomHistoryEntryBase {
  building: string
  floor: number
  roomNumber: string
  roomType: string | null
  effectiveFrom: string
}

export interface RentHistoryEntry extends RoomHistoryEntryBase {
  monthlyRentVnd: number
}

export interface CapacityHistoryEntry extends RoomHistoryEntryBase {
  beds: number
}

export interface RoomHistory<T> {
  source: 'SYNTHETIC_DEV_ONLY' | 'UNAVAILABLE'
  entries: T[]
}

// S2-F18: specs/013-s2-applications/contracts/http-api.md (student DTOs)

export type PriorityCategory = 'DISABILITY' | 'FINANCIAL_HARDSHIP'
export type ApplicationStatus = 'SUBMITTED' | 'UNDER_REVIEW' | 'APPROVED' | 'REJECTED' | 'WITHDRAWN'
export type AppealStatus = 'PENDING' | 'UPHELD' | 'DISMISSED'

export interface PublishedIntake {
  id: string
  name: string
  opensAt: string
  closesAt: string
  stayStart: string
  stayEnd: string
  reviewDeadline: string
  allocationClosesAt: string
  eligibilityText: string | null
  documentRules: Partial<Record<PriorityCategory, string[]>> | null
  rankingPolicy: string
}

export interface ApplicationInput {
  stayStart: string
  stayEnd: string
  preferences: string | null
  claimsDisability: boolean
  claimsHardship: boolean
}

export interface OwnApplication extends ApplicationInput {
  id: string
  reference: string
  intakeId: string
  intakeName: string
  status: ApplicationStatus
  allocated: boolean
  submittedAt: string
  applicationTime: string
  revision: number
  withdrawnAt: string | null
  withdrawalReason: string | null
  decision: {
    result: 'APPROVED' | 'REJECTED'
    reason: string | null
    score: number | null
    decidedAt: string
    appealOpenUntil: string | null
  } | null
  appeal: { status: AppealStatus; filedAt: string; decisionNote: string | null; decidedAt: string | null } | null
  queuePosition: number | null
  positionMayChange: boolean
}

// S2-F18: staff DTOs of the same contract

export interface Intake extends Omit<PublishedIntake, 'opensAt' | 'closesAt' | 'stayStart' | 'stayEnd' | 'reviewDeadline' | 'allocationClosesAt'> {
  // Null while a draft is incomplete.
  opensAt: string | null
  closesAt: string | null
  stayStart: string | null
  stayEnd: string | null
  reviewDeadline: string | null
  allocationClosesAt: string | null
  status: 'DRAFT' | 'PUBLISHED' | 'CANCELLED'
  publishedAt: string | null
  cancelledAt: string | null
  version: number
}

export type IntakeDraft = Pick<
  Intake,
  'name' | 'opensAt' | 'closesAt' | 'stayStart' | 'stayEnd' | 'reviewDeadline' | 'allocationClosesAt' | 'eligibilityText' | 'documentRules'
>

export interface ApplicationSummary {
  id: string
  reference: string
  intakeId: string
  intakeName: string
  studentAccountId: string
  studentId: string
  studentName: string
  status: ApplicationStatus
  allocated: boolean
  stayStart: string
  stayEnd: string
  claimsDisability: boolean
  claimsHardship: boolean
  submittedAt: string
  applicationTime: string
  revision: number
}

export interface ApplicationRevision extends ApplicationInput {
  revision: number
  changedAt: string
}

export interface EvidenceRef {
  fileId: string
  version: number
}

// A profile file the next decision may use (S2-F13 http-api.md, "Evidence routes (S7)").
export interface EvidenceFile extends EvidenceRef {
  slot: string
  contentType: string
  sizeBytes: number
  sha256: string
  uploadedAt: string
}

// A file sent with an appeal (http-api.md, "Appeal files (S8)").
export type AppealFile = Pick<EvidenceFile, 'fileId' | 'contentType' | 'sizeBytes' | 'sha256' | 'uploadedAt'>

export interface ApplicationReview {
  id: string
  revision: number
  result: 'APPROVED' | 'REJECTED'
  reason: string | null
  disabilityPoint: number | null
  hardshipPoint: number | null
  score: number | null
  evidenceRefs: EvidenceRef[]
  // Null for the automatic rejection at the review deadline.
  decidedBy: string | null
  decidedAt: string
  appealOpenUntil: string | null
  viaAppealId: string | null
}

export interface Appeal {
  id: string
  applicationId: string
  reference: string
  studentName: string
  rejectionReviewId: string
  reason: string
  filedAt: string
  status: AppealStatus
  decisionNote: string | null
  decidedBy: string | null
  decidedAt: string | null
}

export interface StaffApplication extends ApplicationSummary {
  preferences: string | null
  withdrawnAt: string | null
  withdrawalReason: string | null
  revisions: ApplicationRevision[]
  reviews: ApplicationReview[]
  appeal: Appeal | null
}
