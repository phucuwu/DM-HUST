import { screen } from '@testing-library/react'
import { http, HttpResponse } from 'msw'
import { afterEach, describe, expect, it } from 'vitest'
import { server } from '../mocks/server'
import { mockState, signInAs } from '../mocks/state'
import { renderApp } from '../test/renderApp'
import {
  configureApiTimeouts,
  DEFAULT_AUTH_TIMEOUT_MS,
  DEFAULT_REQUEST_TIMEOUT_MS,
  request,
  requestFile,
  setApiListener,
  type ApiEvent,
} from './client'
import { DEFAULT_CSRF_TIMEOUT_MS, fetchCsrfToken } from './csrf'
import { login } from '../features/auth/api'
import { MOCK_PASSWORD } from '../mocks/fixtures'

// S3-F20 DEF-04: a stalled server must end in an error the user can act on, never a hang or a
// forced sign-out.

const MANAGER = 'ha.pt@ktx.hust.edu.vn'

function stallUntilAborted(signal: AbortSignal) {
  return new Promise<Response>((resolve) => {
    signal.addEventListener('abort', () => resolve(new HttpResponse(null, { status: 204 })), { once: true })
  })
}

// Sends the status and headers, one byte of body, then nothing more until the request is aborted.
function stalledBody(signal: AbortSignal, status = 200, type = 'application/json') {
  const body = new ReadableStream<Uint8Array>({
    start(stream) {
      stream.enqueue(new TextEncoder().encode('{'))
      signal.addEventListener('abort', () => stream.error(new DOMException('aborted', 'AbortError')), { once: true })
    },
  })
  return new HttpResponse(body, { status, headers: { 'Content-Type': type } })
}

afterEach(() => {
  configureApiTimeouts({
    requestMs: DEFAULT_REQUEST_TIMEOUT_MS,
    authMs: DEFAULT_AUTH_TIMEOUT_MS,
    csrfMs: DEFAULT_CSRF_TIMEOUT_MS,
  })
  setApiListener(null)
  Reflect.deleteProperty(navigator, 'locks')
})

describe('US-S3-F20-003 keep the web client usable when the network or server fails', () => {
  it('AC-S3-F20-003-01 uses 15 s for data requests and 10 s for CSRF and refresh', () => {
    expect(DEFAULT_REQUEST_TIMEOUT_MS).toBe(15_000)
    expect(DEFAULT_AUTH_TIMEOUT_MS).toBe(10_000)
    expect(DEFAULT_CSRF_TIMEOUT_MS).toBe(10_000)
  })

  it('AC-S3-F20-003-01 shows the error card with "Thử lại" when a list never answers, and keeps the user signed in', async () => {
    configureApiTimeouts({ requestMs: 50 })
    server.use(http.get('/api/buildings', ({ request: req }) => stallUntilAborted(req.signal)))
    signInAs(MANAGER)
    renderApp('/toa-nha')

    expect(await screen.findByRole('button', { name: 'Thử lại' })).toBeInTheDocument()
    expect(mockState.session).not.toBeNull()
    expect(window.location.pathname).not.toBe('/dang-nhap')
  })

  it('AC-S3-F20-003-04 gives up waiting for a refresh lock that another tab never releases, without ending the session', async () => {
    configureApiTimeouts({ authMs: 30 })
    const events: ApiEvent[] = []
    setApiListener((event) => events.push(event))
    Object.defineProperty(navigator, 'locks', {
      value: {
        // Another tab holds the lock forever: the request waits until its signal aborts.
        request: (_name: string, options: LockOptions) =>
          new Promise((_resolve, reject) => {
            options.signal?.addEventListener(
              'abort',
              () => reject(Object.assign(new Error('aborted'), { name: 'AbortError' })),
              { once: true },
            )
          }),
      },
      configurable: true,
    })
    signInAs(MANAGER)
    mockState.accessValid = false

    const started = performance.now()
    await expect(request('/api/me')).rejects.toMatchObject({ status: 0, code: 'NETWORK_ERROR' })
    expect(performance.now() - started).toBeLessThan(1500)
    expect(events).toEqual([])
    expect(mockState.session).not.toBeNull()
  })

  it('AC-S3-F20-003-04 runs one refresh for two requests that expire together', async () => {
    signInAs(MANAGER)
    mockState.accessValid = false
    let refreshes = 0
    server.events.on('request:start', ({ request: req }) => {
      if (new URL(req.url).pathname === '/api/auth/refresh') refreshes += 1
    })

    await Promise.all([request('/api/me'), request('/api/me')])

    expect(refreshes).toBe(1)
    server.events.removeAllListeners()
  })

  it('AC-S3-F20-003-01 stops a response whose headers arrived but whose JSON body stalls', async () => {
    configureApiTimeouts({ requestMs: 50 })
    server.use(http.get('/api/buildings', ({ request: req }) => stalledBody(req.signal)))
    signInAs(MANAGER)
    const started = performance.now()
    await expect(request('/api/buildings')).rejects.toMatchObject({ status: 0, code: 'NETWORK_ERROR' })
    expect(performance.now() - started).toBeLessThan(1500)
  })

  it('AC-S3-F20-003-01 stops a stalled error body and a stalled file body', async () => {
    configureApiTimeouts({ requestMs: 50 })
    server.use(
      http.get('/api/buildings', ({ request: req }) => stalledBody(req.signal, 409)),
      http.get('/api/files/x', ({ request: req }) => stalledBody(req.signal, 200, 'application/pdf')),
    )
    signInAs(MANAGER)
    await expect(request('/api/buildings')).rejects.toMatchObject({ status: 0, code: 'NETWORK_ERROR' })
    await expect(requestFile('/api/files/x')).rejects.toMatchObject({ status: 0, code: 'NETWORK_ERROR' })
  })

  it('AC-S3-F20-003-01 lets the caller cancel while the body is still arriving', async () => {
    server.use(http.get('/api/buildings', ({ request: req }) => stalledBody(req.signal)))
    signInAs(MANAGER)
    const caller = new AbortController()
    const pending = request('/api/buildings', { signal: caller.signal })
    setTimeout(() => caller.abort(), 50)
    await expect(pending).rejects.toMatchObject({ status: 0, code: 'NETWORK_ERROR' })
  })

  it('AC-S3-F20-003-04 releases the refresh lock when the refresh body stalls', async () => {
    configureApiTimeouts({ authMs: 50 })
    const events: ApiEvent[] = []
    setApiListener((event) => events.push(event))
    let released = false
    Object.defineProperty(navigator, 'locks', {
      value: {
        request: async (_name: string, _options: LockOptions, task: () => Promise<unknown>) => {
          try {
            return await task()
          } finally {
            released = true
          }
        },
      },
      configurable: true,
    })
    server.use(http.post('/api/auth/refresh', ({ request: req }) => stalledBody(req.signal, 500)))
    signInAs(MANAGER)
    mockState.accessValid = false
    await expect(request('/api/me')).rejects.toMatchObject({ status: 0, code: 'NETWORK_ERROR' })
    expect(released).toBe(true)
    expect(events).toEqual([])
  })

  it('AC-S3-F20-003-02 settles the shared CSRF fetch when its error body stalls, and the next unsafe request fetches again', async () => {
    configureApiTimeouts({ csrfMs: 50 })
    let attempt = 0
    server.use(
      http.get('/api/auth/csrf', ({ request: req }) => {
        attempt += 1
        return attempt === 1 ? stalledBody(req.signal, 500) : undefined
      }),
    )
    const started = performance.now()
    await expect(fetchCsrfToken()).rejects.toMatchObject({ status: 0, code: 'NETWORK_ERROR' })
    expect(performance.now() - started).toBeLessThan(1500)
    await expect(login('an.nv213001@sis.hust.edu.vn', MOCK_PASSWORD)).resolves.toMatchObject({ email: 'an.nv213001@sis.hust.edu.vn' })
    expect(attempt).toBe(2)
  })
})
