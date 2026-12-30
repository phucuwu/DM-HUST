import type { FieldError } from '../../api/types'
import { fieldMessage, text } from '../../shared/messages'

// Same limits as the contract: email ≤ 254, password 8–64 (identity-api.yaml, BQ-27a).
const EMAIL = /^[^\s@]+@[^\s@]+\.[^\s@]+$/

export function emailError(value: string): string | null {
  const email = value.trim()
  if (!email) return text.form.emailRequired
  if (email.length > 254 || !EMAIL.test(email)) return text.form.emailInvalid
  return null
}

export function newPasswordError(value: string): string | null {
  if (!value) return text.form.passwordRequired
  if (value.length < 8 || value.length > 64) return text.form.passwordLength
  return null
}

export function confirmError(password: string, confirm: string): string | null {
  return password === confirm ? null : text.form.passwordMismatch
}

export type FieldErrors<K extends string> = Partial<Record<K, string>>

// Server field errors shown next to their field with our own text (FR-003).
export function serverFieldErrors<K extends string>(
  details: FieldError[],
  texts: Partial<Record<K, string>>,
): FieldErrors<K> {
  const result: FieldErrors<K> = {}
  for (const detail of details) {
    const field = detail.field as K
    result[field] = texts[field] ?? fieldMessage(detail.code)
  }
  return result
}

export function hasErrors(errors: Record<string, string | null | undefined>): boolean {
  return Object.values(errors).some(Boolean)
}
