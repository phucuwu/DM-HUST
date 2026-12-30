import { boundedFetch } from './boundedFetch'
import { csrfToken, fetchCsrfToken, setCsrfTimeoutMs } from './csrf'
import { ApiError, ErrorCode } from './errors'
import type { Envelope } from './types'

type Method = 'GET' | 'POST' | 'PUT' | 'PATCH' | 'DELETE'

export const DEFAULT_REQUEST_TIMEOUT_MS = 15_000
export const DEFAULT_AUTH_TIMEOUT_MS = 10_000

let requestTimeoutMs = DEFAULT_REQUEST_TIMEOUT_MS
let authTimeoutMs = DEFAULT_AUTH_TIMEOUT_MS

export function configureApiTimeouts(options: { requestMs?: number; authMs?: number; csrfMs?: number }) {
  if (options.requestMs !== undefined) requestTimeoutMs = options.requestMs
  if (options.authMs !== undefined) authTimeoutMs = options.authMs
  if (options.csrfMs !== undefined) setCsrfTimeoutMs(options.csrfMs)
}

export interface RequestOptions {
  method?: Method
  body?: unknown
  query?: Record<string, string | number | undefined>
  // Not triggered by the user (refetch on focus, start-up check): never counts as activity (SD-04).
  background?: boolean
  // login, register, logout and refresh handle their own 401.
  skipRefresh?: boolean
  // The Me request reads the gate itself; it must not announce it (that would reload Me again).
  noGateEvent?: boolean
  // Optional caller cancellation signal (composed with the request timeout).
  signal?: AbortSignal
  // Optional per-request timeout override in milliseconds.
  timeoutMs?: number
}

export type ApiEvent =
  | { type: 'session-expired' }
  | { type: 'gate'; code: typeof ErrorCode.PASSWORD_CHANGE_REQUIRED | typeof ErrorCode.PROFILE_NOT_APPROVED }

export type RefreshResult = 'refreshed' | 'unauthorized' | 'error'

type Listener = (event: ApiEvent) => void
let listener: Listener | null = null

// AuthProvider registers here, so session and gate changes are handled in one place.
export function setApiListener(next: Listener | null) {
  listener = next
}

const REFRESH_KEY = 'dms.lastRefreshAt'
let refreshing: Promise<RefreshOutcome> | null = null

interface RefreshOutcome {
  result: RefreshResult
  error?: ApiError
}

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
    const outcome = await refreshSessionOutcome(sentAt)
    options.signal?.throwIfAborted()
    if (outcome.result === 'unauthorized') throw first
    if (outcome.result === 'error') {
      throw outcome.error ?? new ApiError(0, ErrorCode.NETWORK_ERROR, 'Network error')
    }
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
  return refreshSessionOutcome(sentAt).then((outcome) => outcome.result === 'refreshed')
}

export function refreshSessionResult(sentAt: number): Promise<RefreshResult> {
  return refreshSessionOutcome(sentAt).then((outcome) => outcome.result)
}

function refreshSessionOutcome(sentAt: number): Promise<RefreshOutcome> {
  refreshing ??= withLock(async () => {
    if (lastRefreshAt() >= sentAt) return { result: 'refreshed' as const }
    let response: Response
    try {
      response = await send('/api/auth/refresh', {
        method: 'POST',
        background: true,
        timeoutMs: authTimeoutMs,
      })
    } catch (cause) {
      const error =
        cause instanceof ApiError ? cause : new ApiError(0, ErrorCode.NETWORK_ERROR, 'Network error')
      return { result: 'error' as const, error }
    }
    if (response.status === 204) {
      saveRefreshAt(Date.now())
      return { result: 'refreshed' as const }
    }
    const error = await toError(response)
    if (response.status === 401 || response.status === 403) {
      // Report the shared failure once, even if the initiating query has gone away.
      listener?.({ type: 'session-expired' })
      return { result: 'unauthorized' as const, error }
    }
    return { result: 'error' as const, error }
  }, authTimeoutMs).finally(() => {
    refreshing = null
  })
  return refreshing
}

async function withLock<T>(task: () => Promise<T>, timeoutMs: number): Promise<T> {
  if (typeof navigator !== 'undefined' && navigator.locks) {
    const controller = new AbortController()
    const timer = setTimeout(() => controller.abort(), timeoutMs * 2)
    try {
      return await navigator.locks.request('dms-refresh', { signal: controller.signal }, task)
    } catch (cause) {
      if (cause instanceof Error && cause.name === 'AbortError') {
        throw new ApiError(0, ErrorCode.NETWORK_ERROR, 'Refresh lock timeout')
      }
      throw cause
    } finally {
      clearTimeout(timer)
    }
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
  // A file is sent as is, with its own type.
  const file = options.body instanceof Blob ? options.body : null
  if (file) headers['Content-Type'] = file.type
  else if (options.body !== undefined && !form) headers['Content-Type'] = 'application/json'
  if (options.background) headers['X-Background-Request'] = 'true'

  if (options.signal?.aborted) throw new ApiError(0, ErrorCode.NETWORK_ERROR, 'Request aborted')
  if (method !== 'GET') {
    const token = await csrfToken()
    if (token) headers['X-XSRF-TOKEN'] = token
  }
  return boundedFetch(
    withQuery(path, options.query),
    {
      method,
      headers,
      credentials: 'include',
      body: form ?? file ?? (options.body === undefined ? undefined : JSON.stringify(options.body)),
    },
    { timeoutMs: options.timeoutMs ?? requestTimeoutMs, signal: options.signal },
  )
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
