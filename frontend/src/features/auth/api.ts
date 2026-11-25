import { request } from '../../api/client'
import { ErrorCode, isApiError } from '../../api/errors'
import type { AccountSummary, Me } from '../../api/types'

export const meQueryKey = ['me'] as const

// The backend's ForcedPasswordChangeFilter answers even GET /api/me with 403
// PASSWORD_CHANGE_REQUIRED while a temporary password is in use (AC-S1-F02-011-07).
export const PASSWORD_GATE = 'password-gate' as const
export type MeResult = Me | null | typeof PASSWORD_GATE

// Start-up check: a background request (SD-04). 401 means signed out.
export async function fetchMe(): Promise<MeResult> {
  try {
    return await request<Me>('/api/me', { background: true, noGateEvent: true })
  } catch (error) {
    if (isApiError(error) && error.status === 401) return null
    if (isApiError(error) && error.code === ErrorCode.PASSWORD_CHANGE_REQUIRED) return PASSWORD_GATE
    throw error
  }
}

export function login(email: string, password: string) {
  return request<Me>('/api/auth/login', { method: 'POST', body: { email, password }, skipRefresh: true })
}

export function register(email: string, password: string) {
  return request<AccountSummary>('/api/auth/register', { method: 'POST', body: { email, password }, skipRefresh: true })
}

// 204 or 401 both mean the session is over (AC-S1-F06-005-01).
export async function logout(): Promise<void> {
  try {
    await request<void>('/api/auth/logout', { method: 'POST', skipRefresh: true })
  } catch (error) {
    if (isApiError(error) && error.code === ErrorCode.AUTH_REQUIRED) return
    throw error
  }
}

export function changePassword(currentPassword: string, newPassword: string) {
  return request<void>('/api/me/password', { method: 'POST', body: { currentPassword, newPassword } })
}
