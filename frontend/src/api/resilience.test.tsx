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
  setApiListener,
  type ApiEvent,
} from './client'
import { DEFAULT_CSRF_TIMEOUT_MS } from './csrf'

// S3-F20 DEF-04: a stalled server must end in an error the user can act on, never a hang or a
// forced sign-out.

const MANAGER = 'ha.pt@ktx.hust.edu.vn'

function stallUntilAborted(signal: AbortSignal) {
  return new Promise<Response>((resolve) => {
    signal.addEventListener('abort', () => resolve(new HttpResponse(null, { status: 204 })), { once: true })
  })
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
})
