import type { Me } from '../api/types'

// Full name for students and staff; the email until a student has a profile (AC-S1-F06-004-01).
export function displayName(user: Me): string {
  return user.fullName?.trim() || user.email
}
