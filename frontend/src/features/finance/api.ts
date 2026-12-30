import { ErrorCode, isApiError } from '../../api/errors'
import { request, requestFile, type RequestOptions } from '../../api/client'

// Routes under /api/finance, as the controllers of modules/finance define them.

let onForbidden: (() => void) | null = null

export function setForbiddenListener(listener: (() => void) | null) {
  onForbidden = listener
}

function watch<T>(call: Promise<T>): Promise<T> {
  return call.catch((cause: unknown) => {
    if (isApiError(cause) && cause.code === ErrorCode.FORBIDDEN) onForbidden?.()
    throw cause
  })
}

export const finance = <T>(path: string, options?: RequestOptions) => watch(request<T>(`/api/finance${path}`, options))

export const financeFile = (path: string) => watch(requestFile(`/api/finance${path}`))

export const post = <T>(path: string, body: unknown, timeoutMs?: number) => finance<T>(path, { method: 'POST', body, timeoutMs })

export const financeKeys = {
  all: ['finance'] as const,
}
