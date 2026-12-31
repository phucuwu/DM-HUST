import '@testing-library/jest-dom/vitest'
import { transferableAbortController } from 'node:util'
import { cleanup, configure } from '@testing-library/react'
import { afterAll, afterEach, beforeAll } from 'vitest'
import { server } from '../mocks/server'
import { resetMockState } from '../mocks/state'
import { reloadLanguage } from '../shared/language'
import { clearLocalizedMessages } from '../shared/messages'

// Vitest pairs jsdom's AbortSignal with Node's fetch, which requires a native signal.
const controller = transferableAbortController()
Object.assign(globalThis, { AbortController: controller.constructor, AbortSignal: controller.signal.constructor })

// findBy/waitFor wait up to 5 s instead of 1 s so cold lazy-route imports on a busy machine do not flake.
configure({ asyncUtilTimeout: 5000 })

beforeAll(() => server.listen({ onUnhandledRequest: 'error' }))

afterEach(() => {
  cleanup()
  server.resetHandlers()
  resetMockState()
  document.cookie = 'XSRF-TOKEN=; expires=Thu, 01 Jan 1970 00:00:00 GMT; path=/'
  localStorage.clear()
  sessionStorage.clear()
  clearLocalizedMessages()
  reloadLanguage()
})

afterAll(() => server.close())
