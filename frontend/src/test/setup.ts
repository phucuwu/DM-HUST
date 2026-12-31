import '@testing-library/jest-dom/vitest'
import { transferableAbortController } from 'node:util'
import { cleanup, configure } from '@testing-library/react'
import { afterAll, afterEach, beforeAll } from 'vitest'
import { server } from '../mocks/server'
import { resetMockState } from '../mocks/state'
import { reloadLanguage } from '../shared/language'
import { addEnglish, clearLocalizedMessages } from '../shared/messages'
import { en } from '../shared/messages.en'

// Vitest pairs jsdom's AbortSignal with Node's fetch, which requires a native signal.
const controller = transferableAbortController()
Object.assign(globalThis, { AbortController: controller.constructor, AbortSignal: controller.signal.constructor })

// Tests switch language in one step; src/shared/lateEnglish.test.tsx covers the separate download.
addEnglish(en)

// findBy/waitFor wait up to 3 s instead of 1 s, so a busy machine does not fail a correct test.
configure({ asyncUtilTimeout: 3000 })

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
