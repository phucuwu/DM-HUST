import { ErrorCode, isApiError } from '../../api/errors'
import type { ApplicationInput, OwnApplication, PublishedIntake } from '../../api/types'
import { applications, messageFor, text } from '../../shared/messages'
import { formatDate } from '../../shared/format'

export const statusTone = {
  SUBMITTED: 'warning',
  UNDER_REVIEW: 'warning',
  APPROVED: 'success',
  REJECTED: 'danger',
  WITHDRAWN: 'muted',
} as const

export const appealTone = { PENDING: 'warning', UPHELD: 'success', DISMISSED: 'danger' } as const

export const card = 'rounded-xl border border-border-strong bg-surface p-5'

export type IntakePhase = 'upcoming' | 'open' | 'closed'

// Open from `opensAt` up to, but not at, `closesAt`. The backend decides again on submit.
export function phaseOf(intake: Pick<PublishedIntake, 'opensAt' | 'closesAt'>, now = Date.now()): IntakePhase {
  if (now < Date.parse(intake.opensAt)) return 'upcoming'
  return now < Date.parse(intake.closesAt) ? 'open' : 'closed'
}

export const isActive = (a: Pick<OwnApplication, 'status'>) =>
  a.status === 'SUBMITTED' || a.status === 'UNDER_REVIEW' || a.status === 'APPROVED'

export const stayText = (a: { stayStart: string; stayEnd: string }) => applications.range(formatDate(a.stayStart), formatDate(a.stayEnd))

export function claimsText(a: Pick<ApplicationInput, 'claimsDisability' | 'claimsHardship'>): string {
  const names = [a.claimsDisability && applications.category.DISABILITY, a.claimsHardship && applications.category.FINANCIAL_HARDSHIP]
  return names.filter(Boolean).join(', ') || applications.no
}

// Field errors or one notice for a refused command; never the server text.
export function commandError(cause: unknown): { fields: Record<string, string>; notice: string | null; code: string } {
  const code = isApiError(cause) ? cause.code : ErrorCode.UNKNOWN
  if (isApiError(cause) && code === ErrorCode.VALIDATION_FAILED && cause.details.length) {
    return { fields: Object.fromEntries(cause.details.map((d) => [d.field, text.form.fieldInvalid])), notice: null, code }
  }
  return { fields: {}, notice: messageFor(code), code }
}
