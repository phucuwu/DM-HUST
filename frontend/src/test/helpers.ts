import { vi } from 'vitest'
import { http, HttpResponse } from 'msw'
import { server } from '../mocks/server'

// Replace one operation with a fixed error envelope.
export function failWith(method: 'get' | 'post', path: string, status: number, code: string, headers?: Record<string, string>) {
  server.use(
    http[method](path, () =>
      HttpResponse.json({ success: false, data: null, error: { code, message: 'server text', details: [] } }, { status, headers }),
    ),
  )
}

// Count calls to one operation without changing its answer.
export function countCalls(path: string) {
  const counter = { value: 0 }
  server.events.on('request:start', ({ request }) => {
    if (new URL(request.url).pathname === path) counter.value += 1
  })
  return counter
}

// How often a select built its options from a list that has this value, from here on.
export function countOptionBuilds(value: string) {
  const entries = vi.spyOn(Object, 'entries')
  return () => entries.mock.calls.filter(([list]) => value in list).length
}
