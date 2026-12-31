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

// S2-F25: staff accounts, temporary passwords, building access and Google (S2-F12 contracts).
export type StaffRole = Exclude<Role, 'STUDENT'>

export interface StaffAccount {
  accountId: string
  fullName: string
  email: string
  roles: StaffRole[]
  status: 'ACTIVE' | 'INACTIVE'
}

export interface TemporaryPassword {
  temporaryPassword: string
  expiresAt: string
}

export type CreatedStaffAccount = StaffAccount & TemporaryPassword

export interface StaffRolesChange {
  accountId: string
  roles: StaffRole[]
  status: 'ACTIVE' | 'INACTIVE'
  changed: boolean
}

export interface StaffBuildingAccess {
  accountId: string
  fullName: string
  email: string
  status: 'ACTIVE' | 'INACTIVE'
  buildings: { id: string; code: string }[]
}

export interface StaffBuildingChange {
  accountId: string
  buildings: { id: string; code: string }[]
  changed: boolean
}

export interface GoogleIdentity {
  linked: boolean
  linkedAt: string | null
  available: boolean
}

export interface StudentHome {
  profile: { studentId: string | null; fullName: string | null; profileStatus: ProfileStatus | null }
  room: { state: 'UNASSIGNED' | 'ASSIGNED' }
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
  source: 'SYNTHETIC_DEV_ONLY' | 'UNAVAILABLE' | 'LIVE'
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

// Scheduled changes (scheduled-changes.md). No date is offered while a change is pending.
export type ScheduleStatus = 'PAST' | 'CURRENT' | 'PENDING'

export interface RentChanges {
  entries: { monthlyRent: number; effectiveFrom: string; status: ScheduleStatus }[]
  nextEffectiveFrom: string | null
  latestBilledMonth: string | null
}

export interface RoomTypeChanges {
  entries: { roomTypeId: string; roomTypeName: string; capacityVersion: number; bedCapacity: number; effectiveFrom: string; status: ScheduleStatus }[]
  nextEffectiveFrom: string | null
  latestBilledMonth: string | null
  reservedBeds: number | null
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
  source: 'SYNTHETIC_DEV_ONLY' | 'UNAVAILABLE' | 'LIVE'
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

// S2-F24: specs/014-s2-allocation-residency/contracts (S-1 to S-4, T-1 to T-19)

export type AssignmentStatus = 'ALLOCATED' | 'CHECKED_IN' | 'CHECKED_OUT' | 'CANCELLED' | 'REVERSED'
export type CancellationRequestStatus = 'PENDING' | 'WITHDRAWN' | 'APPROVED' | 'REJECTED'
export type SkipReason = 'NOT_STUDYING' | 'ACCOUNT_INACTIVE' | 'OVERLAPPING_ASSIGNMENT' | 'NO_CAPACITY_FOR_STAY'
export type ClearanceStatus = 'PENDING' | 'FINAL' | 'VOID'
export type BlockingCategory = 'POSITIVE_POSTED_BALANCE' | 'UNRESOLVED_FINAL_CHARGES' | 'FINANCE_INCOMPLETE'

export interface RoomLabel {
  roomId: string
  buildingId: string
  buildingCode: string
  floor: string
  roomNumber: string
}

export interface StudentLabel {
  accountId: string
  studentId: string | null
  fullName: string | null
}

export interface OwnCancellationRequest {
  id: string
  assignmentId: string
  status: CancellationRequestStatus
  reason: string
  submittedAt: string
  withdrawnAt: string | null
  decidedAt: string | null
  decisionReason: string | null
}

export interface OwnRoomAssignment {
  id: string
  status: AssignmentStatus
  room: RoomLabel
  startDate: string
  expectedEndDate: string | null
  upcoming: boolean
  checkedInAt: string | null
  checkedOutAt: string | null
  cancelledAt: string | null
  cancellationRequests: OwnCancellationRequest[]
}

export interface StaffCancellationRequest extends OwnCancellationRequest {
  decidedBy: string | null
  room: RoomLabel
  student: StudentLabel
  startDate: string
  expectedEndDate: string | null
}

export interface AllocationCandidate {
  applicationId: string
  applicationRevision: number
  reference: string
  position: number
  score: number
  applicationTime: string
  stayStart: string
  stayEnd: string
  preferences: string | null
  allocationClosesAt: string
  student: StudentLabel
  result: 'QUALIFIES' | 'SKIPPED'
  skipReason: SkipReason | null
}

export interface CandidatePage extends Page<AllocationCandidate> {
  room: RoomLabel
  evaluatedAt: string
  firstQualifyingApplicationId: string | null
}

export interface RoomAssignment {
  id: string
  version: number
  status: AssignmentStatus
  room: RoomLabel
  student: StudentLabel
  applicationId: string | null
  previousAssignmentId: string | null
  startDate: string
  expectedEndDate: string | null
  reservedFrom: string
  reservedUntil: string | null
  checkedInAt: string | null
  checkedOutAt: string | null
  cancelledAt: string | null
  endReason: 'DEPARTURE' | 'TRANSFER' | 'CONTINUATION' | null
  cancellationKind: 'STUDENT_REQUEST' | 'STAFF' | null
  skips: { applicationId: string; queuePosition: number; reasonCode: SkipReason }[]
  createdAt: string
}

export type ResidencyEventType =
  | 'ALLOCATED'
  | 'CHECKED_IN'
  | 'TRANSFERRED_OUT'
  | 'TRANSFERRED_IN'
  | 'CONTINUED_OUT'
  | 'CONTINUED_IN'
  | 'CHECKED_OUT'
  | 'CANCELLED'
  | 'CORRECTED'
  | 'REVERSED'

export interface ResidencyValues {
  effectiveAt?: string | null
  status?: AssignmentStatus | null
  reservedUntil?: string | null
  [name: string]: unknown
}

export interface ResidencyEvent {
  id: string
  assignmentId: string
  stayId: string | null
  stayRevision: number | null
  type: ResidencyEventType
  effectiveAt: string
  recordedAt: string
  actorAccountId: string
  reason: string | null
  targetEventId: string | null
  linkedEventId: string | null
  oldValues: ResidencyValues | null
  newValues: ResidencyValues | null
}

export interface AssignmentDetail {
  assignment: RoomAssignment
  events: ResidencyEvent[]
  cancellationRequests: StaffCancellationRequest[]
}

export interface OverstayConflict {
  room: RoomLabel
  overstaying: RoomAssignment[]
  conflicting: RoomAssignment[]
}

export interface Clearance {
  id: string
  stayId: string
  status: ClearanceStatus
  openedAt: string
  // Null before the first evaluation by finance.
  blockingCategories: BlockingCategory[] | null
  referenceTime: string | null
  finalizedAt: string | null
  room: RoomLabel
  student: StudentLabel
}

export interface ClearanceReviewItem {
  id: string
  clearanceId: string
  stayId: string
  raisedAt: string
  blockingCategories: BlockingCategory[]
  resolvedAt: string | null
  resolvedBy: string | null
  note: string | null
  room: RoomLabel
  student: StudentLabel
}

// S2-F26: notices, failed emails, debt report and audit history (modules/notification/api).

export const NOTICE_KINDS = [
  'APPLICATION_APPROVED', 'APPLICATION_REJECTED', 'APPEAL_DECIDED',
  'ROOM_ALLOCATED', 'ROOM_TRANSFERRED', 'ASSIGNMENT_CANCELLED', 'CANCELLATION_REQUEST_DECIDED',
  'INVOICE_ISSUED', 'CHARGE_ADJUSTED', 'PAYMENT_CLAIM_CONFIRMED', 'PAYMENT_CLAIM_REJECTED', 'PAYMENT_POSTING_CORRECTED',
  'REMINDER_BEFORE_DUE', 'REMINDER_FIRST_OVERDUE',
] as const
export type NoticeKind = (typeof NOTICE_KINDS)[number]

export interface NoticeTarget {
  recordType: string
  recordRef: string
}

export interface StudentNotice extends NoticeTarget {
  id: string
  kind: NoticeKind
  createdAt: string
  read: boolean
}

export interface NoticeInbox extends Page<StudentNotice> {
  unreadCount: number
}

export interface NotificationPreference {
  businessEmails: boolean
}

export type NoticeTeam = 'ACCOMMODATION' | 'FINANCE'

export interface NoticeFailure extends NoticeTarget {
  id: string
  kind: NoticeKind
  attempts: number
  lastErrorClass: string
  failedAt: string
}

export type DeliveryStatus = 'PENDING' | 'SENT' | 'FAILED' | 'SUPPRESSED'

export interface NoticeFailureRetry {
  id: string
  status: DeliveryStatus
}

export type DebtStatus = 'OUTSTANDING' | 'SETTLED' | 'CREDIT' | 'ALL'

export interface DebtReportRow {
  invoiceRef: string
  studentAccountId: string
  studentId: string | null
  studentName: string | null
  billingMonth: string
  dueDate: string
  originalCharges: number | null
  netAdjustments: number | null
  adjustedCharges: number | null
  netConfirmedReceipts: number | null
  outstanding: number | null
  credit: number | null
}

export interface DebtReportFlag {
  scope: 'INVOICE' | 'REPORT'
  invoiceRef: string | null
  problem: 'INCOMPLETE' | 'UNRECONCILED'
  reasons: string[]
}

export interface DebtReport {
  reference: string
  coverage: { complete: boolean; reasons: string[]; sourceRevision: number; invoiceCount: number }
  filters: { studentId: string | null; billingMonth: string | null; status: DebtStatus[] }
  rows: DebtReportRow[]
  page: number
  size: number
  totalElements: number
  totalPages: number
  studentTotals: { studentAccountId: string; outstanding: number | null; credit: number | null }[]
  totals: { outstanding: number | null; overdue: number | null; credit: number | null }
  flags: DebtReportFlag[]
  resultFingerprint: string
}

export type AuditDomain = 'ACCOMMODATION' | 'FINANCE'

export interface AuditHistoryItem {
  id: string
  domain: string
  eventType: string
  actorId: string | null
  actorRole: string | null
  recordedAt: string
  effectiveAt: string | null
  recordType: string
  recordRef: string
  changes: { before: Record<string, unknown> | null; after: Record<string, unknown> | null }
  reason: string | null
  correctsId: string | null
  correctedBy: string[]
}

export interface AuditGap {
  domain: string
  outcomeKind: string
  expectedEventTypes: string[]
  recordType: string
  recordRef: string
  outcomeRecordedAt: string
}

export interface AuditHistory {
  items: AuditHistoryItem[]
  gaps: AuditGap[]
  size: number
  hasMore: boolean
  nextCursor: string | null
}

// S2-F27 finance (controllers of modules/finance). Money and quantities stay the server's strings.

export type Utility = 'ELECTRICITY' | 'WATER'

export interface Meter {
  id: string
  utility: Utility
  unit: string
  identifier: string
  revision: string
  registerLimit: string | null
}

export interface MeterAssignment {
  id: string
  meterId: string
  roomId: string
  effectiveFrom: string
  effectiveTo: string | null
  revision: string
}

export interface Tariff {
  id: string
  utility: Utility
  meterAssignmentId: string
  effectiveMonth: string
  unitPrice: string | null
  revision: string
  cancelled: boolean
}

export interface EvidenceMeta {
  id: string
  kind: 'READING_SOURCE' | 'REPLACEMENT' | 'ROLLOVER' | 'CORRECTION'
  sha256: string
  sizeBytes: number
  mediaType: string
  createdAt: string
}

export type ImportRowStatus = 'VALID' | 'DUPLICATE' | 'EXCEPTION'

export interface ImportRow {
  row: number
  status: ImportRowStatus
  reason: string | null
}

export interface MeterImport {
  id: string
  revision: string
  accepted: boolean
  totalRows: number
  validRows: number
  duplicateRows: number
  exceptionRows: number
}

export interface Reading {
  id: string
  readingId: string
  meterId: string
  observedAt: string
  registerValue: string
  unit: string
  revision: string
  recordedAt: string
  supersedesRevision: string | null
  sourceCorrectionId: string | null
  reason: string | null
}

export type ResultState = 'PREVIEW' | 'NO_CHARGE' | 'ISSUED'
export type ChargeKind = 'RENT' | 'ELECTRICITY' | 'WATER'

export interface Calculation {
  periodStart: string
  periodEnd: string
  unit: string
  quantity: string
  unitRateVnd: string
  residentBillableNights: number
  actualMonthDays: number
  roomBillableNights: number | null
  roomConsumption: string | null
  roundedRoomChargeVnd: string | null
  exactAmountVnd: { numerator: string; denominator: string }
  roundingAdjustmentVnd: string
  roundingRuleVersion: string
}

export interface ChargeLine {
  id: string
  roomId: string
  serviceMonth: string
  kind: ChargeKind
  amountVnd: string
  calculation: Calculation
}

export interface BillingCase {
  studentAccountId: string
  state: ResultState
  complete: boolean
  lines: ChargeLine[]
  totalVnd: string | null
  reasons: string[]
}

export interface BillingBatch {
  id: string
  billingMonth: string
  revision: string
  preparedAt: string
  stale: boolean
  ready: boolean
  cases: BillingCase[]
}

export interface IssueResult {
  batchId: string
  revision: string
  invoiceIds: string[]
  noChargeResultIds: string[]
}

export interface MonthResult {
  id: string
  studentAccountId: string
  billingMonth: string
  revision: string
  state: ResultState
  invoiceId: string | null
  complete: boolean
  historyCount: number
}

export interface MonthResultRevision {
  id: string
  resultId: string
  revision: string
  state: ResultState
  sourceCorrectionId: string | null
  recordedAt: string
}

export interface BalanceReference {
  referenceId: string
  asOf: string
  ledgerRevision: string
}

export interface Invoice {
  id: string
  studentAccountId: string
  billingMonth: string
  reference: string
  issuedAt: string
  dueDate: string
  originalTotalVnd: string
  netAdjustmentsVnd: string | null
  netReceiptsVnd: string | null
  outstandingVnd: string | null
  creditVnd: string | null
  complete: boolean
  revision: string
  lines: ChargeLine[]
  knownAmounts: { netAdjustmentsVnd: string | null; netReceiptsVnd: string | null; outstandingVnd: string | null; creditVnd: string | null }
  completenessReasons: string[]
  financialReference: BalanceReference
}

export interface InvoicePageData extends Page<Invoice> {
  financialReference: BalanceReference
}

export interface InvoiceAdjustment {
  id: string
  invoiceId: string
  postedAt: string
  deltaVnd: string
  reason: string
  revision: string
}

// S2-F28 invoices and payments (modules/finance). Money stays the server's strings.
export type Settlement = 'UNPAID' | 'PARTIALLY_PAID' | 'PAID' | 'SETTLED_BY_ADJUSTMENT'

export interface MyInvoiceSummary {
  id: string
  invoiceReference: string
  issuedAt: string
  dueDate: string
  settlement: Settlement
  originalVnd: string
  adjustedVnd: string
  netConfirmedVnd: string
  outstandingVnd: string
  creditVnd: string
  overdue: boolean
}

export type ClaimStatus = 'PENDING' | 'WITHDRAWN' | 'REJECTED' | 'CONFIRMED'

export interface PaymentClaim {
  id: string
  invoiceId: string
  priorClaimId: string | null
  status: ClaimStatus
  submittedAt: string
  reportedDate: string
  reportedAmountVnd: string
  reportedReference: string
  decisionAt: string | null
  permittedReason: string | null
}

export interface PaymentPosting {
  id: string
  postedAt: string
  kind: 'CONFIRM' | 'REVERSAL' | 'CORRECTED_POSTING'
  deltaVnd: string
  priorPostingId: string | null
}

export interface MyInvoice extends MyInvoiceSummary {
  lines: { id: string; label: string; amountVnd: string }[]
  adjustments: { id: string; postedAt: string; deltaVnd: string; reason: string }[]
  postings: PaymentPosting[]
  claims: PaymentClaim[]
}

export interface TransferFields {
  bank: string
  beneficiary: string
  accountNumber: string
  invoiceReference: string
  suggestedVnd: string
  currency: 'VND'
}

export type TransferInstructions =
  | { state: 'AVAILABLE'; fields: TransferFields; qrPngBase64: string }
  | { state: 'TEXT_ONLY'; fields: TransferFields }
  | { state: 'DESTINATION_UNAVAILABLE' | 'SETTLED' }

// Finance side.
export interface QueueClaim extends PaymentClaim {
  studentAccountId: string
}

export interface ClaimDecision {
  claim: PaymentClaim
  activePostingId: string | null
  receiptId: string | null
}

export type ExceptionKind = 'UNCLAIMED' | 'AMBIGUOUS' | 'SPLIT' | 'UNVERIFIED_ID' | 'UNVERIFIED_AMOUNT' | 'REVERSED'

export interface ReceiptException {
  id: string
  openedAt: string
  kind: ExceptionKind
  reason: string
  receiptId: string | null
  claimId: string | null
}

export interface PostingCorrection {
  originalPostingId: string
  reversalPostingId: string
  correctedPostingId: string | null
  exceptionId: string | null
  receiptId: string
  recordedAt: string
}

export interface ReceivingVersion {
  id: string
  accountId: string
  bank: string
  beneficiary: string
  accountNumber: string
  effectiveFrom: string
  effectiveUntil: string | null
  reason: string
}

export interface QrAttachment {
  versionId: string
  associatedAt: string
  mediaType: string
}
