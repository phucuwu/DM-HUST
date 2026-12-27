import '@testing-library/jest-dom/vitest'
import { cleanup, configure } from '@testing-library/react'
import { afterAll, afterEach, beforeAll } from 'vitest'
import { server } from '../mocks/server'
import { resetMockState } from '../mocks/state'
import { reloadLanguage } from '../shared/language'
import { clearLocalizedMessages } from '../shared/messages'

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
