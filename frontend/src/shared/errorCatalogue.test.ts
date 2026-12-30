import { describe, expect, it } from 'vitest'
import { ErrorCode } from '../api/errors'
import { en } from './messages.en'
import { vi } from './messages.vi'

// S3-F20 AC-S3-F20-004-05: every error code of the agreed contracts for routes the frontend calls
// has its own text in both languages, or is handled elsewhere. `ErrorCode` lists those codes
// (api/errors.ts); the housing detail codes come from specs/004-housing/contracts/housing-api.md.

// Handled without a page notice: the session and gate handling of the client, field errors, and
// the client-side fallback.
const HANDLED_ELSEWHERE = new Set<string>([
  ErrorCode.AUTH_REQUIRED,
  ErrorCode.PASSWORD_CHANGE_REQUIRED,
  ErrorCode.PROFILE_NOT_APPROVED,
  ErrorCode.VALIDATION_FAILED,
  ErrorCode.UNKNOWN,
])

// VALIDATION_FAILED detail codes the frontend can receive (housing-api.md, student-api.yaml,
// 013 http-api.md).
const DETAIL_CODES = ['FIELD_NOT_EDITABLE', 'FLOOR_OUT_OF_RANGE', 'REFERENCE_NOT_FOUND', 'INVALID', 'TOO_LARGE', 'TOO_MANY', 'UNSUPPORTED_TYPE']

describe('US-S3-F20-004 error catalogue', () => {
  it('AC-S3-F20-004-05 has a text for every contract error code in both languages', () => {
    const missing: string[] = []
    for (const [name, dict] of [['vi', vi], ['en', en]] as const) {
      for (const code of Object.values(ErrorCode)) {
        if (HANDLED_ELSEWHERE.has(code)) continue
        if (!dict.errorText[code] && !dict.housingErrorText[code]) missing.push(`${name}:${code}`)
      }
      for (const code of DETAIL_CODES) {
        if (!dict.fieldErrorText[code] && !dict.housingErrorText[code]) missing.push(`${name}:detail:${code}`)
      }
    }
    expect(missing).toEqual([])
  })
})
