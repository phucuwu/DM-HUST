import type { Appeal, AppealFile, ApplicationReview, EvidenceFile, Intake, OwnApplication, StaffApplication } from '../api/types'

// Intakes, applications and appeals of the mock backend (S2-F18). Mock only.

export type MockApplication = Omit<StaffApplication, 'appeal'> & { queuePosition: number | null }

export const applicationData: { intakes: Intake[]; applications: MockApplication[]; appeals: Appeal[]; files: Record<string, EvidenceFile[]>; appealFiles: Record<string, AppealFile[]>; nextReference: number } = {
  intakes: [],
  applications: [],
  appeals: [],
  appealFiles: {},
  files: {},
  nextReference: 1,
}

const id = (prefix: string, n: number) => `${prefix}-0000-4000-8000-${String(n).padStart(12, '0')}`

export const INTAKE_OPEN = id('f1000001', 1)
export const INTAKE_CLOSED = id('f1000002', 2)
export const INTAKE_UPCOMING = id('f1000003', 3)
export const INTAKE_DRAFT = id('f1000004', 4)
export const APP_REJECTED = id('f2000001', 1)
export const APP_SUBMITTED = id('f2000002', 2)
export const APP_APPROVED = id('f2000003', 3)
export const APP_WITHDRAWN = id('f2000004', 4)
export const APP_APPEALED = id('f2000005', 5)
export const APP_ON_LEAVE = id('f2000006', 6)
export const APP_FIRST = id('f2000007', 7)
export const APPEAL_PENDING_ID = id('f3000001', 1)

const AN = { studentAccountId: 'a1f0c2d4-0001-4000-8000-000000000001', studentId: '20213001', studentName: 'Nguyễn Văn An' }
const CHAU = { studentAccountId: 'a1f0c2d4-0005-4000-8000-000000000005', studentId: '20214502', studentName: 'Lê Minh Châu' }
const OTHER = { studentAccountId: 'a1f0c2d4-0009-4000-8000-000000000009', studentId: '20219999', studentName: 'Nguyễn Thị Phương Thảo' }
const VINH = { studentAccountId: 'a1f0c2d4-0010-4000-8000-000000000010', studentId: '20210110', studentName: 'Đỗ Quang Vinh' }
const BAO = { studentAccountId: 'a1f0c2d4-0011-4000-8000-000000000011', studentId: '20220211', studentName: 'Hoàng Gia Bảo' }
export const STUDENTS = { AN, CHAU, OTHER, VINH, BAO }
const STAFF = 'b2e1d3c5-0002-4000-8000-000000000102'

const DAY = 86_400_000
// Relative to now, so an open intake stays open whenever the mocks run.
export const at = (days: number) => new Date(Date.now() + days * DAY).toISOString()
export const day = (days: number) => at(days).slice(0, 10)

function intake(intakeId: string, name: string, opens: number, status: Intake['status']): Intake {
  return {
    id: intakeId,
    name,
    opensAt: at(opens),
    closesAt: at(opens + 20),
    stayStart: day(opens + 60),
    stayEnd: day(opens + 240),
    reviewDeadline: at(opens + 28),
    allocationClosesAt: at(opens + 70),
    eligibilityText: 'Sinh viên đang học, hồ sơ cá nhân đã được duyệt.',
    documentRules: { DISABILITY: ['Giấy xác nhận khuyết tật'], FINANCIAL_HARDSHIP: ['Sổ hộ nghèo', 'Giấy xác nhận của xã, phường'] },
    rankingPolicy: 'SCORE_THEN_TIME',
    status,
    publishedAt: status === 'DRAFT' ? null : at(opens - 5),
    cancelledAt: null,
    version: 1,
  }
}

export const evidence = (slot: string, version = 1, uploaded = -90): EvidenceFile => ({
  fileId: crypto.randomUUID(),
  slot,
  version,
  contentType: slot === 'disability' ? 'image/jpeg' : 'application/pdf',
  sizeBytes: 182_400,
  sha256: 'ab'.repeat(32),
  uploadedAt: at(uploaded),
})

type Seed = Pick<MockApplication, 'id' | 'intakeId' | 'status'> & Partial<MockApplication> & { who: typeof AN; submitted: number }

function application({ who, submitted, ...seed }: Seed): MockApplication {
  const from = applicationData.intakes.find((i) => i.id === seed.intakeId)!
  const base = {
    stayStart: from.stayStart!,
    stayEnd: from.stayEnd!,
    preferences: null,
    claimsDisability: false,
    claimsHardship: false,
    ...seed,
  }
  const submittedAt = at(submitted)
  return {
    ...who,
    reference: `APP-2026-${String(applicationData.nextReference++).padStart(6, '0')}`,
    intakeName: from.name,
    allocated: false,
    submittedAt,
    applicationTime: submittedAt,
    revision: 1,
    withdrawnAt: null,
    withdrawalReason: null,
    reviews: [],
    queuePosition: null,
    revisions: [
      {
        revision: 1,
        changedAt: submittedAt,
        stayStart: base.stayStart,
        stayEnd: base.stayEnd,
        preferences: base.preferences,
        claimsDisability: base.claimsDisability,
        claimsHardship: base.claimsHardship,
      },
    ],
    ...base,
  }
}

export function review(result: ApplicationReview['result'], fields: Partial<ApplicationReview> = {}): ApplicationReview {
  return {
    id: crypto.randomUUID(),
    revision: 1,
    result,
    reason: null,
    disabilityPoint: 0,
    hardshipPoint: 0,
    score: 0,
    evidenceRefs: [],
    decidedBy: STAFF,
    decidedAt: at(0),
    appealOpenUntil: result === 'REJECTED' ? at(5) : null,
    viaAppealId: null,
    ...fields,
  }
}

export function resetApplications() {
  applicationData.nextReference = 1
  // By student: the current files of the profile (S2-F13 S7).
  applicationData.files = Object.fromEntries([AN, CHAU, OTHER].map((who) => [who.studentAccountId, [evidence('disability'), evidence('hardship', 2)]]))
  applicationData.intakes = [
    intake(INTAKE_OPEN, 'Học kỳ 2 năm học 2026-2027', -10, 'PUBLISHED'),
    intake(INTAKE_CLOSED, 'Học kỳ 1 năm học 2026-2027', -60, 'PUBLISHED'),
    intake(INTAKE_UPCOMING, 'Học kỳ hè 2027', 60, 'PUBLISHED'),
    {
      ...intake(INTAKE_DRAFT, 'Học kỳ 1 năm học 2027-2028', 150, 'DRAFT'),
      opensAt: null,
      closesAt: null,
      stayStart: null,
      stayEnd: null,
      reviewDeadline: null,
      allocationClosesAt: null,
      eligibilityText: null,
      documentRules: null,
    },
  ]
  const appealed = review('REJECTED', { reason: 'Không đủ giấy tờ', decidedAt: at(-3), appealOpenUntil: at(4) })
  applicationData.applications = [
    application({
      id: APP_REJECTED,
      intakeId: INTAKE_CLOSED,
      status: 'REJECTED',
      who: AN,
      submitted: -45,
      claimsHardship: true,
      reviews: [review('REJECTED', { reason: 'Thiếu giấy xác nhận hoàn cảnh khó khăn', decidedAt: at(-2) })],
    }),
    application({
      id: APP_SUBMITTED,
      intakeId: INTAKE_OPEN,
      status: 'SUBMITTED',
      who: CHAU,
      submitted: -5,
      claimsHardship: true,
      preferences: 'Gần thư viện, ở cùng bạn cùng lớp nếu được',
    }),
    application({
      id: APP_APPROVED,
      intakeId: INTAKE_CLOSED,
      status: 'APPROVED',
      who: CHAU,
      submitted: -50,
      claimsHardship: true,
      reviews: [review('APPROVED', { hardshipPoint: 1, score: 1, decidedAt: at(-30) })],
      queuePosition: 3,
    }),
    application({
      id: APP_WITHDRAWN,
      intakeId: INTAKE_OPEN,
      status: 'WITHDRAWN',
      who: CHAU,
      submitted: -8,
      withdrawnAt: at(-7),
      withdrawalReason: 'Nhập nhầm ngày ở',
    }),
    application({ id: APP_APPEALED, intakeId: INTAKE_CLOSED, status: 'REJECTED', who: OTHER, submitted: -55, claimsDisability: true, reviews: [appealed] }),
  ]
  applicationData.appealFiles = { [APPEAL_PENDING_ID]: [evidence('appeal'), evidence('disability')] }
  applicationData.appeals = [
    {
      id: APPEAL_PENDING_ID,
      applicationId: APP_APPEALED,
      reference: applicationData.applications[4].reference,
      studentName: OTHER.studentName,
      rejectionReviewId: appealed.id,
      reason: 'Em đã bổ sung giấy xác nhận khuyết tật vào hồ sơ cá nhân.',
      filedAt: at(-1),
      status: 'PENDING',
      decisionNote: null,
      decidedBy: null,
      decidedAt: null,
    },
  ]
}

// Two more approved applications ahead in the queue (S2-F24).
export function addQueue() {
  applicationData.applications.push(
    application({
      id: APP_ON_LEAVE,
      intakeId: INTAKE_CLOSED,
      status: 'APPROVED',
      who: VINH,
      submitted: -54,
      claimsDisability: true,
      claimsHardship: true,
      reviews: [review('APPROVED', { disabilityPoint: 1, hardshipPoint: 1, score: 2, decidedAt: at(-31) })],
      queuePosition: 1,
    }),
    application({
      id: APP_FIRST,
      intakeId: INTAKE_CLOSED,
      status: 'APPROVED',
      who: BAO,
      submitted: -52,
      claimsHardship: true,
      preferences: 'Tầng thấp, gần cầu thang',
      reviews: [review('APPROVED', { hardshipPoint: 1, score: 1, decidedAt: at(-31) })],
      queuePosition: 2,
    }),
  )
}

const last = <T,>(items: T[]): T | null => items[items.length - 1] ?? null

export const latestAppeal = (applicationId: string) => last(applicationData.appeals.filter((a) => a.applicationId === applicationId))

// What the student gets: no reviewer, evidence or points per category (http-api.md, OwnApplication).
export function toOwn(a: MockApplication): OwnApplication {
  const d = last(a.reviews)
  const appeal = latestAppeal(a.id)
  return {
    id: a.id,
    reference: a.reference,
    intakeId: a.intakeId,
    intakeName: a.intakeName,
    status: a.status,
    allocated: a.allocated,
    stayStart: a.stayStart,
    stayEnd: a.stayEnd,
    preferences: a.preferences,
    claimsDisability: a.claimsDisability,
    claimsHardship: a.claimsHardship,
    submittedAt: a.submittedAt,
    applicationTime: a.applicationTime,
    revision: a.revision,
    withdrawnAt: a.withdrawnAt,
    withdrawalReason: a.withdrawalReason,
    decision: d && { result: d.result, reason: d.reason, score: d.result === 'APPROVED' ? d.score : null, decidedAt: d.decidedAt, appealOpenUntil: d.appealOpenUntil },
    appeal: appeal && { status: appeal.status, filedAt: appeal.filedAt, decisionNote: appeal.decisionNote, decidedAt: appeal.decidedAt },
    queuePosition: a.queuePosition,
    positionMayChange: true,
  }
}

resetApplications()
