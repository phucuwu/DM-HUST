import { request } from '../../api/client'
import { ErrorCode, isApiError } from '../../api/errors'
import { accountArea, messageFor } from '../../shared/messages'

// Public routes: no session is needed, so a 401 is never answered with a refresh.
const send = <T,>(path: string, body: unknown) => request<T>(path, { method: 'POST', body, skipRefresh: true })

export const requestPasswordReset = (email: string) => send<unknown>('/api/auth/password-reset-requests', { email })
export const requestReplacement = (email: string) => send<unknown>('/api/auth/temporary-password/replacement-requests', { email })
export const confirmReplacement = (token: string) => send<unknown>('/api/auth/temporary-password/confirmations', { token })
export const completePasswordReset = (token: string, newPassword: string) => send<void>('/api/auth/password-resets', { token, newPassword })

// The text of a refusal; a rate limit says how long to wait when the server does.
export function refusalText(cause: unknown): string {
  if (!isApiError(cause)) return messageFor(ErrorCode.UNKNOWN)
  if (cause.code === ErrorCode.RATE_LIMITED && cause.retryAfterSeconds) return accountArea.rateLimited(cause.retryAfterSeconds)
  return messageFor(cause.code)
}
