import { csrfToken, fetchCsrfToken } from './csrf'
import { ApiError, ErrorCode } from './errors'
import type { Envelope } from './types'

type Method = 'GET' | 'POST' | 'PUT' | 'PATCH' | 'DELETE'

export interface RequestOptions {
  method?: Method
  signal?: AbortSignal
  body?: unknown
  query?: Record<string, string | number | undefined>
  // Not triggered by the user (refetch on focus, start-up check): never counts as activity (SD-04).
  background?: boolean
  // login, register, logout and refresh handle their own 401.
  skipRefresh?: boolean
  // The Me request reads the gate itself; it must not announce it (that would reload Me again).
  noGateEvent?: boolean
}

export type ApiEvent =
  | { type: 'session-expired' }
  | { type: 'gate'; code: typeof ErrorCode.PASSWORD_CHANGE_REQUIRED | typeof ErrorCode.PROFILE_NOT_APPROVED }

type Listener = (event: ApiEvent) => void
let listener: Listener | null = null

// AuthProvider registers here, so session and gate changes are handled in one place.
export function setApiListener(next: Listener | null) {
  listener = next
}

const REFRESH_KEY = 'dms.lastRefreshAt'
let refreshing: Promise<boolean> | null = null

export async function request<T>(path: string, options: RequestOptions = {}): Promise<T> {
  const response = await sendWithRefresh(path, options)
  if (response.status === 204) return undefined as T
  const envelope = await readEnvelope<T>(response, options.signal)
  options.signal?.throwIfAborted()
  if (response.ok && envelope?.success) return envelope.data
  throw await refused(response, options, envelope)
}

// A file route answers with the bytes, not with the envelope; its errors are the usual ones.
export async function requestFile(path: string): Promise<Blob> {
  const response = await sendWithRefresh(path, {})
  if (response.ok) return response.blob()
  throw await refused(response, {})
}

async function sendWithRefresh(path: string, options: RequestOptions): Promise<Response> {
  const sentAt = Date.now()
  let response = await send(path, options)

  if (response.status === 401 && !options.skipRefresh) {
    const first = await toError(response)
    options.signal?.throwIfAborted()
    if (first.code !== ErrorCode.AUTH_REQUIRED) throw first
    // The refresh belongs to all callers. Only cancel this caller's replay.
    const refreshed = await refreshSession(sentAt)
    options.signal?.throwIfAborted()
    if (!refreshed) throw first
    response = await send(path, options)
  }
  return response
}

async function refused<T>(response: Response, options: RequestOptions, envelope?: Envelope<T> | null): Promise<ApiError> {
  const error = await toError(response, envelope)
  if (error.code === ErrorCode.CSRF_INVALID) await fetchCsrfToken().catch(() => undefined)
  if (!options.noGateEvent && (error.code === ErrorCode.PASSWORD_CHANGE_REQUIRED || error.code === ErrorCode.PROFILE_NOT_APPROVED)) {
    listener?.({ type: 'gate', code: error.code })
  }
  if (error.status === 401 && !options.skipRefresh) listener?.({ type: 'session-expired' })
  return error
}

// One refresh at a time, in this tab and across tabs. A second refresh with an already rotated
// cookie would revoke the whole session (ERD v1 §11.1, AC-S1-F06-005-03, 005-06).
export function refreshSession(sentAt: number): Promise<boolean> {
  refreshing ??= withLock(async () => {
    if (lastRefreshAt() > sentAt) return true
    const response = await send('/api/auth/refresh', { method: 'POST', background: true }).catch(() => null)
    if (response?.status !== 204) {
      // Report the shared failure once, even if the initiating query has gone away.
      listener?.({ type: 'session-expired' })
      return false
    }
    saveRefreshAt(Date.now())
    return true
  }).finally(() => {
    refreshing = null
  })
  return refreshing
}

async function withLock<T>(task: () => Promise<T>): Promise<T> {
  if (typeof navigator !== 'undefined' && navigator.locks) {
    return navigator.locks.request('dms-refresh', task)
  }
  return task()
}

// Only a timestamp is stored; never a credential (Principle X).
function lastRefreshAt(): number {
  try {
    return Number(localStorage.getItem(REFRESH_KEY) ?? 0)
  } catch {
    return 0
  }
}

function saveRefreshAt(time: number) {
  try {
    localStorage.setItem(REFRESH_KEY, String(time))
  } catch {
    // storage blocked: the in-tab lock still applies
  }
}

async function send(path: string, options: RequestOptions): Promise<Response> {
  const method = options.method ?? 'GET'
  const headers: Record<string, string> = { Accept: 'application/json' }
  // The browser sets the type of a form itself, with its boundary.
  const form = options.body instanceof FormData ? options.body : null
  if (options.body !== undefined && !form) headers['Content-Type'] = 'application/json'
  if (options.background) headers['X-Background-Request'] = 'true'

  try {
    if (method !== 'GET') {
      const token = await csrfToken()
      if (token) headers['X-XSRF-TOKEN'] = token
    }
    return await fetch(withQuery(path, options.query), {
      method,
      signal: options.signal,
      headers,
      credentials: 'include',
      body: form ?? (options.body === undefined ? undefined : JSON.stringify(options.body)),
    })
  } catch {
    options.signal?.throwIfAborted()
    throw new ApiError(0, ErrorCode.NETWORK_ERROR, 'Network error')
  }
}

function withQuery(path: string, query: RequestOptions['query']): string {
  if (!query) return path
  const params = new URLSearchParams()
  for (const [key, value] of Object.entries(query)) {
    if (value !== undefined) params.set(key, String(value))
  }
  const text = params.toString()
  return text ? `${path}?${text}` : path
}

async function readEnvelope<T>(response: Response, signal?: AbortSignal): Promise<Envelope<T> | null> {
  if (!(response.headers.get('Content-Type') ?? '').includes('json')) return null
  try {
    return (await response.json()) as Envelope<T>
  } catch (error) {
    signal?.throwIfAborted()
    // A connection can fail after fetch resolves but before the body finishes.
    if (response.ok && error instanceof TypeError) throw new ApiError(0, ErrorCode.NETWORK_ERROR, 'Network error')
    return null
  }
}

async function toError<T>(response: Response, envelope?: Envelope<T> | null): Promise<ApiError> {
  const body = envelope === undefined ? await readEnvelope<T>(response) : envelope
  const retryAfter = Number(response.headers.get('Retry-After'))
  const retryAfterSeconds = Number.isFinite(retryAfter) && retryAfter > 0 ? retryAfter : null
  if (body && !body.success) {
    return new ApiError(response.status, body.error.code, body.error.message, body.error.details ?? [], retryAfterSeconds)
  }
  return new ApiError(response.status, statusCode(response.status), response.statusText, [], retryAfterSeconds)
}

function statusCode(status: number): string {
  if (status === 401) return ErrorCode.AUTH_REQUIRED
  if (status === 403) return ErrorCode.FORBIDDEN
  if (status === 404) return ErrorCode.NOT_FOUND
  if (status >= 500) return ErrorCode.INTERNAL_ERROR
  return ErrorCode.UNKNOWN
}
