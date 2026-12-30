// The backend sets XSRF-TOKEN (not HttpOnly); every unsafe request echoes it in X-XSRF-TOKEN (SD-05).
import { ApiError, ErrorCode } from './errors'

const COOKIE = 'XSRF-TOKEN'
export const DEFAULT_CSRF_TIMEOUT_MS = 10_000
let csrfTimeoutMs = DEFAULT_CSRF_TIMEOUT_MS
let pending: Promise<void> | null = null

export function setCsrfTimeoutMs(timeoutMs: number) {
  csrfTimeoutMs = timeoutMs
}

export function readCsrfCookie(): string | null {
  for (const part of document.cookie.split(';')) {
    const [name, ...rest] = part.trim().split('=')
    if (name === COOKIE) return decodeURIComponent(rest.join('='))
  }
  return null
}

// GET /api/auth/csrf, shared by callers that need a token at the same time.
// Never swallow HTTP errors or hang indefinitely; always clear `pending` in finally.
export function fetchCsrfToken(timeoutMs = csrfTimeoutMs): Promise<void> {
  pending ??= runFetchCsrf(timeoutMs).finally(() => {
    pending = null
  })
  return pending
}

async function runFetchCsrf(timeoutMs: number): Promise<void> {
  const controller = new AbortController()
  const timer = setTimeout(() => controller.abort(), timeoutMs)
  let response: Response
  try {
    response = await fetch('/api/auth/csrf', {
      credentials: 'include',
      signal: controller.signal,
    })
  } catch {
    throw new ApiError(0, ErrorCode.NETWORK_ERROR, 'Network error')
  } finally {
    clearTimeout(timer)
  }
  if (!response.ok) {
    throw await toCsrfError(response)
  }
}

async function toCsrfError(response: Response): Promise<ApiError> {
  if ((response.headers.get('Content-Type') ?? '').includes('json')) {
    try {
      const body = (await response.json()) as {
        success?: boolean
        error?: { code?: string; message?: string }
      }
      if (body && body.success === false && body.error?.code) {
        return new ApiError(response.status, body.error.code, body.error.message ?? response.statusText)
      }
    } catch {
      // fall through to status-derived error
    }
  }
  const code =
    response.status === 401
      ? ErrorCode.AUTH_REQUIRED
      : response.status === 403
        ? ErrorCode.FORBIDDEN
        : response.status === 404
          ? ErrorCode.NOT_FOUND
          : response.status >= 500
            ? ErrorCode.INTERNAL_ERROR
            : ErrorCode.UNKNOWN
  return new ApiError(response.status, code, response.statusText)
}

export async function csrfToken(): Promise<string | null> {
  const token = readCsrfCookie()
  if (token) return token
  await fetchCsrfToken()
  return readCsrfCookie()
}
