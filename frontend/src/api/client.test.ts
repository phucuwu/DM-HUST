import { http, HttpResponse } from 'msw'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { login, logout } from '../features/auth/api'
import { MOCK_PASSWORD } from '../mocks/fixtures'
import { server } from '../mocks/server'
import { mockState, signInAs } from '../mocks/state'
import { request, requestFile, setApiListener, type ApiEvent } from './client'
import { ApiError } from './errors'

const STUDENT = 'an.nv213001@sis.hust.edu.vn'

interface Seen {
  method: string
  path: string
  headers: Headers
}

let seen: Seen[] = []
const record = ({ request: req }: { request: Request }) => {
  seen.push({ method: req.method, path: new URL(req.url).pathname, headers: req.headers })
}

beforeEach(() => {
  seen = []
  server.events.on('request:start', record)
})

afterEach(() => {
  server.events.removeAllListeners()
  setApiListener(null)
  vi.restoreAllMocks()
})

describe('envelope', () => {
  it('returns data from a success envelope', async () => {
    signInAs(STUDENT)
    const me = await request<{ email: string }>('/api/me')
    expect(me.email).toBe(STUDENT)
  })

  it('throws ApiError with code, details and Retry-After', async () => {
    server.use(
      http.post('/api/auth/register', () =>
        HttpResponse.json(
          { success: false, data: null, error: { code: 'RATE_LIMITED', message: 'x', details: [{ field: 'email', code: 'X', message: 'y' }] } },
          { status: 429, headers: { 'Retry-After': '120' } },
        ),
      ),
    )
    const error = (await request('/api/auth/register', { method: 'POST', body: {}, skipRefresh: true }).catch(
      (e: unknown) => e,
    )) as ApiError
    expect(error).toBeInstanceOf(ApiError)
    expect(error).toMatchObject({ status: 429, code: 'RATE_LIMITED', retryAfterSeconds: 120 })
    expect(error.details).toEqual([{ field: 'email', code: 'X', message: 'y' }])
  })

  it('maps a network failure to NETWORK_ERROR', async () => {
    server.use(http.get('/api/me', () => HttpResponse.error()))
    await expect(request('/api/me')).rejects.toMatchObject({ code: 'NETWORK_ERROR' })
  })
})

describe('CSRF', () => {
  it('AC-S1-F06-002-01 gets a CSRF token before the first unsafe request and sends it on every one', async () => {
    await login(STUDENT, MOCK_PASSWORD)
    await logout()
    const csrfCalls = seen.filter((s) => s.path === '/api/auth/csrf')
    expect(csrfCalls).toHaveLength(1)
    expect(seen.findIndex((s) => s.path === '/api/auth/csrf')).toBeLessThan(seen.findIndex((s) => s.path === '/api/auth/login'))
    for (const s of seen.filter((x) => x.method !== 'GET')) {
      expect(s.headers.get('X-XSRF-TOKEN')).toBe('mock-csrf-token')
    }
  })

  it('AC-S1-F06-002-01 sends cookies with every request', async () => {
    const spy = vi.spyOn(globalThis, 'fetch')
    signInAs(STUDENT)
    await request('/api/me')
    await logout()
    expect(spy.mock.calls.length).toBeGreaterThan(0)
    for (const [, init] of spy.mock.calls) expect(init?.credentials).toBe('include')
  })

  it('AC-S1-F06-002-04 gets a new token after CSRF_INVALID and fails the request', async () => {
    let first = true
    server.use(
      http.post('/api/auth/login', () => {
        if (!first) return undefined
        first = false
        return HttpResponse.json({ success: false, data: null, error: { code: 'CSRF_INVALID', message: 'x' } }, { status: 403 })
      }),
    )
    await expect(login(STUDENT, MOCK_PASSWORD)).rejects.toMatchObject({ code: 'CSRF_INVALID' })
    expect(seen.filter((s) => s.path === '/api/auth/csrf')).toHaveLength(2)
    await expect(login(STUDENT, MOCK_PASSWORD)).resolves.toMatchObject({ email: STUDENT })
  })
})

describe('refresh and session', () => {
  it('AC-S1-F06-005-03 skips a cancelled replay without cancelling the shared refresh', async () => {
    signInAs(STUDENT)
    mockState.accessValid = false
    const controller = new AbortController()
    server.use(http.post('/api/auth/refresh', () => {
      controller.abort()
      // Let the normal refresh handler rotate the session for the other caller.
    }))
    const cancelled = request('/api/me/home', { signal: controller.signal })
    const active = request('/api/me')
    await expect(cancelled).rejects.toMatchObject({ name: 'AbortError' })
    await expect(active).resolves.toMatchObject({ email: STUDENT })
    expect(mockState.refreshCalls).toBe(1)
    expect(seen.filter((s) => s.path === '/api/me/home')).toHaveLength(1)
  })

  it('AC-S1-F06-005-03 refreshes once for parallel 401s and repeats each request', async () => {
    signInAs(STUDENT)
    mockState.accessValid = false
    const results = await Promise.all([request('/api/me'), request('/api/me'), request('/api/me/home')])
    expect(results).toHaveLength(3)
    expect(mockState.refreshCalls).toBe(1)
  })

  it('AC-S1-F06-005-03 never refreshes for login, register or logout', async () => {
    await expect(login(STUDENT, 'sai-mat-khau')).rejects.toMatchObject({ code: 'AUTH_INVALID_CREDENTIALS' })
    await logout()
    expect(mockState.refreshCalls).toBe(0)
  })

  it('AC-S1-F06-005-04 reports session-expired when refresh fails', async () => {
    const events: ApiEvent[] = []
    setApiListener((e) => events.push(e))
    signInAs(STUDENT)
    mockState.accessValid = false
    mockState.refreshValid = false
    await expect(request('/api/me')).rejects.toMatchObject({ status: 401 })
    expect(events).toEqual([{ type: 'session-expired' }])
  })

  it('AC-S1-F06-005-04 reports a failed refresh even if its only caller leaves', async () => {
    const events: ApiEvent[] = []
    setApiListener((event) => events.push(event))
    signInAs(STUDENT)
    mockState.accessValid = false
    mockState.refreshValid = false
    const controller = new AbortController()
    server.use(http.post('/api/auth/refresh', () => {
      controller.abort()
    }))
    await expect(request('/api/me', { signal: controller.signal })).rejects.toMatchObject({ name: 'AbortError' })
    expect(events).toEqual([{ type: 'session-expired' }])
  })

  it('AC-S1-F06-005-05 marks background requests', async () => {
    signInAs(STUDENT)
    await request('/api/me', { background: true })
    await request('/api/me/home')
    expect(seen[0].headers.get('X-Background-Request')).toBe('true')
    expect(seen[1].headers.get('X-Background-Request')).toBeNull()
  })

  it('AC-S1-F06-005-06 runs the refresh under a cross-tab lock and skips it when another tab already refreshed', async () => {
    const lock = vi.fn((_name: string, task: () => Promise<unknown>) => task())
    Object.defineProperty(navigator, 'locks', { value: { request: lock }, configurable: true })
    signInAs(STUDENT)
    mockState.accessValid = false
    let calls = 0
    server.use(
      http.get('/api/me', () => {
        calls += 1
        if (calls > 1) return undefined
        // Another tab refreshes while this request is on its way.
        localStorage.setItem('dms.lastRefreshAt', String(Date.now() + 5))
        mockState.accessValid = true
        return HttpResponse.json({ success: false, data: null, error: { code: 'AUTH_REQUIRED', message: 'x' } }, { status: 401 })
      }),
    )
    await expect(request('/api/me')).resolves.toMatchObject({ email: STUDENT })
    expect(lock).toHaveBeenCalledWith('dms-refresh', expect.any(Function))
    expect(mockState.refreshCalls).toBe(0)
    Reflect.deleteProperty(navigator, 'locks')
  })

  it('FR-002 keeps no credential in browser storage', async () => {
    signInAs(STUDENT)
    mockState.accessValid = false
    await request('/api/me')
    await logout()
    expect(Object.keys(localStorage)).toEqual(['dms.lastRefreshAt'])
    expect(sessionStorage.length).toBe(0)
  })
})

describe('files', () => {
  const PATH = '/api/applications/x/evidence/y'

  it('returns the bytes after refreshing an expired session', async () => {
    signInAs('huy.dq@ktx.hust.edu.vn')
    mockState.accessValid = false
    server.use(
      http.get(PATH, () =>
        mockState.accessValid
          ? new HttpResponse('pdf bytes', { headers: { 'Content-Type': 'application/pdf' } })
          : HttpResponse.json({ success: false, data: null, error: { code: 'AUTH_REQUIRED', message: '', details: [] } }, { status: 401 }),
      ),
    )
    const file = await requestFile(PATH)
    expect(file.size).toBe('pdf bytes'.length)
    expect(seen.filter((r) => r.path === '/api/auth/refresh')).toHaveLength(1)
  })

  it('throws the backend code when the file is refused', async () => {
    signInAs('huy.dq@ktx.hust.edu.vn')
    await expect(requestFile(PATH)).rejects.toMatchObject({ status: 404, code: 'NOT_FOUND' })
  })
})
