import type { FieldError } from './types'

// Codes from the agreed contracts. NETWORK_ERROR and UNKNOWN are client-side only.
export const ErrorCode = {
  AUTH_INVALID_CREDENTIALS: 'AUTH_INVALID_CREDENTIALS',
  ACCOUNT_NOT_ELIGIBLE: 'ACCOUNT_NOT_ELIGIBLE',
  AUTH_REQUIRED: 'AUTH_REQUIRED',
  PASSWORD_CHANGE_REQUIRED: 'PASSWORD_CHANGE_REQUIRED',
  PROFILE_NOT_APPROVED: 'PROFILE_NOT_APPROVED',
  FORBIDDEN: 'FORBIDDEN',
  CSRF_INVALID: 'CSRF_INVALID',
  VALIDATION_FAILED: 'VALIDATION_FAILED',
  EMAIL_ALREADY_USED: 'EMAIL_ALREADY_USED',
  RATE_LIMITED: 'RATE_LIMITED',
  NOT_FOUND: 'NOT_FOUND',
  STUDENT_ID_TAKEN: 'STUDENT_ID_TAKEN',
  PROFILE_VERSION_CONFLICT: 'PROFILE_VERSION_CONFLICT',
  PROFILE_STATE_CONFLICT: 'PROFILE_STATE_CONFLICT',
  CORRECTION_REQUEST_ALREADY_OPEN: 'CORRECTION_REQUEST_ALREADY_OPEN',
  CORRECTION_REQUEST_STATE_CONFLICT: 'CORRECTION_REQUEST_STATE_CONFLICT',
  LAST_ADMINISTRATOR: 'LAST_ADMINISTRATOR',
  INTERNAL_ERROR: 'INTERNAL_ERROR',
  NETWORK_ERROR: 'NETWORK_ERROR',
  UNKNOWN: 'UNKNOWN',
} as const

export class ApiError extends Error {
  readonly status: number
  readonly code: string
  readonly details: FieldError[]
  readonly retryAfterSeconds: number | null

  constructor(
    status: number,
    code: string,
    message: string,
    details: FieldError[] = [],
    retryAfterSeconds: number | null = null,
  ) {
    super(message)
    this.name = 'ApiError'
    this.status = status
    this.code = code
    this.details = details
    this.retryAfterSeconds = retryAfterSeconds
  }
}

export function isApiError(error: unknown): error is ApiError {
  return error instanceof ApiError
}
