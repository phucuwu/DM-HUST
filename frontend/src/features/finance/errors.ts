import { ErrorCode, isApiError } from '../../api/errors'
import { finance, messageFor } from '../../shared/messages'

// No answer, or nothing was recorded yet: the same request may be sent again.
export function isRetryable(cause: unknown): boolean {
  return !isApiError(cause) || cause.status === 0 || cause.status >= 500 || cause.code === ErrorCode.CONCURRENT_RETRY
}

export function refusalText(cause: unknown): string {
  if (!isApiError(cause)) return messageFor(ErrorCode.UNKNOWN)
  return cause.status === 0 || cause.status >= 500 ? finance.lost : messageFor(cause.code)
}
