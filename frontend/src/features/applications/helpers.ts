import { ErrorCode, isApiError } from '../../api/errors'
import type { ApplicationInput, EvidenceFile, OwnApplication, PublishedIntake } from '../../api/types'
import { applications, fieldMessage, messageFor } from '../../shared/messages'
import { formatDate } from '../../shared/format'
import type { Points } from './api'

export const statusTone = {
  SUBMITTED: 'warning',
  UNDER_REVIEW: 'warning',
  APPROVED: 'success',
  REJECTED: 'danger',
  WITHDRAWN: 'muted',
} as const

export const appealTone = { PENDING: 'warning', UPHELD: 'success', DISMISSED: 'danger' } as const

export const intakeTone = { DRAFT: 'warning', PUBLISHED: 'success', CANCELLED: 'muted' } as const

export const card = 'rounded-xl border border-border-strong bg-surface p-5'

export type IntakePhase = 'upcoming' | 'open' | 'closed'

// Open from `opensAt` up to, but not at, `closesAt`. The backend decides again on submit.
export function phaseOf(intake: Pick<PublishedIntake, 'opensAt' | 'closesAt'>, now = Date.now()): IntakePhase {
  if (now < Date.parse(intake.opensAt)) return 'upcoming'
  return now < Date.parse(intake.closesAt) ? 'open' : 'closed'
}

export const isActive = (a: Pick<OwnApplication, 'status'>) =>
  a.status === 'SUBMITTED' || a.status === 'UNDER_REVIEW' || a.status === 'APPROVED'

// Edit and withdraw (AC-S2-F18-003-03); an intake that closed is refused by the backend.
export const canChange = (a: Pick<OwnApplication, 'status' | 'allocated'>) => isActive(a) && !a.allocated

export const canAppeal = (a: OwnApplication, now = Date.now()) =>
  a.status === 'REJECTED' && a.appeal === null && !!a.decision?.appealOpenUntil && now < Date.parse(a.decision.appealOpenUntil)

export const stayText = (a: { stayStart: string; stayEnd: string }) => applications.range(formatDate(a.stayStart), formatDate(a.stayEnd))

export function claimsText(a: Pick<ApplicationInput, 'claimsDisability' | 'claimsHardship'>): string {
  const names = [a.claimsDisability && applications.category.DISABILITY, a.claimsHardship && applications.category.FINANCIAL_HARDSHIP]
  return names.filter(Boolean).join(', ') || applications.no
}

// The application is no longer what the page shows, so it is reloaded.
const STALE: string[] = [
  ErrorCode.APPLICATION_REVISION_CHANGED,
  ErrorCode.APPLICATION_STATE_CONFLICT,
  ErrorCode.APPLICATION_ALLOCATED,
  ErrorCode.INTAKE_NOT_OPEN,
  ErrorCode.NOT_FOUND,
]
export const isStale = (cause: unknown) => isApiError(cause) && STALE.includes(cause.code)

// A chosen file was replaced or removed after it was listed (AC-S2-F18-006-05).
export const filesChanged = (cause: unknown) => isApiError(cause) && cause.details.some((d) => d.code === 'NOT_CURRENT')

// Field errors or one notice for a refused command; never the server text.
export function commandError(cause: unknown): { fields: Record<string, string>; notice: string | null; code: string } {
  const code = isApiError(cause) ? cause.code : ErrorCode.UNKNOWN
  if (isApiError(cause) && code === ErrorCode.VALIDATION_FAILED && cause.details.length) {
    if (filesChanged(cause)) return { fields: {}, notice: applications.review.filesChanged, code }
    return { fields: Object.fromEntries(cause.details.map((d) => [d.field, fieldMessage(d.code)])), notice: null, code }
  }
  return { fields: {}, notice: messageFor(code), code }
}

export const categories = [
  { name: 'DISABILITY', slot: 'disability', claim: 'claimsDisability', point: 'disabilityPoint' },
  { name: 'FINANCIAL_HARDSHIP', slot: 'hardship', claim: 'claimsHardship', point: 'hardshipPoint' },
] as const

export type Category = (typeof categories)[number]

export const filesOf = (category: Category, files: EvidenceFile[]) => files.filter((f) => f.slot.startsWith(category.slot))

// The first free slot of a category: `hardship`, `hardship_2`, `hardship_3`.
export function nextSlot(category: Category, files: EvidenceFile[]): string {
  const used = files.map((f) => f.slot)
  let slot: string = category.slot
  for (let n = 2; used.includes(slot); n++) slot = `${category.slot}_${n}`
  return slot
}

const FILE_TYPES: Record<string, string> = { 'application/pdf': 'PDF', 'image/jpeg': 'JPG', 'image/png': 'PNG' }
export const fileType = (f: Pick<EvidenceFile, 'contentType'>) => FILE_TYPES[f.contentType] ?? f.contentType

export type ChosenPoints = Partial<Points>

// A category that was not claimed always gets 0 (contract: 1 only for a claimed category).
export function pointsOf(claims: Pick<ApplicationInput, 'claimsDisability' | 'claimsHardship'>, chosen: ChosenPoints): Points | null {
  const disabilityPoint = claims.claimsDisability ? chosen.disabilityPoint : 0
  const hardshipPoint = claims.claimsHardship ? chosen.hardshipPoint : 0
  return disabilityPoint === undefined || hardshipPoint === undefined ? null : { disabilityPoint, hardshipPoint }
}
