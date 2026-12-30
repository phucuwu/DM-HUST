import { QueryClientProvider } from '@tanstack/react-query'
import { renderHook, waitFor } from '@testing-library/react'
import { afterEach, expect, it, vi } from 'vitest'
import { setApiListener } from '../../api/client'
import { createQueryClient } from '../../app/queryClient'
import { useRoomHistory, useRooms } from './api'

afterEach(() => {
  setApiListener(null)
  vi.restoreAllMocks()
})

function pendingRequests() {
  return vi.spyOn(globalThis, 'fetch').mockImplementation((_url, init) =>
    new Promise<Response>((_, reject) => {
      init?.signal?.addEventListener('abort', () => reject(init.signal?.reason))
    }),
  )
}

it('AC-S1-F09-001-03 cancels the old room list when the building changes and the current list on exit', () => {
  const fetch = pendingRequests()
  const client = createQueryClient()
  const hook = renderHook((buildingId) => useRooms({ page: 0, buildingId }), {
    initialProps: 'B5',
    wrapper: ({ children }) => <QueryClientProvider client={client}>{children}</QueryClientProvider>,
  })
  hook.rerender('B6')
  const [old, current] = fetch.mock.calls.map(([, init]) => init?.signal)
  expect(old?.aborted).toBe(true)
  expect(current?.aborted).toBe(false)
  hook.unmount()
  expect(current?.aborted).toBe(true)
  client.clear()
})

it('AC-S1-F10-001-03 keeps the shared building options alive until the last history observer leaves', async () => {
  const fetch = pendingRequests()
  const client = createQueryClient()
  const hook = renderHook((building: string) => {
    useRoomHistory('rent')
    useRoomHistory('rent', building || undefined)
  }, {
    initialProps: '',
    wrapper: ({ children }) => <QueryClientProvider client={client}>{children}</QueryClientProvider>,
  })
  hook.rerender('B5')
  hook.rerender('B6')
  expect(fetch).toHaveBeenCalledTimes(3)
  const [options, old, current] = fetch.mock.calls.map(([, init]) => init?.signal)
  expect(options?.aborted).toBe(false)
  expect(old?.aborted).toBe(true)
  expect(current?.aborted).toBe(false)
  hook.unmount()
  expect(options?.aborted).toBe(true)
  expect(current?.aborted).toBe(true)
  await waitFor(() => expect(client.getQueryCache().getAll()).toHaveLength(0))
})

it('AC-S1-F09-001-03 ignores a late 401 after the user returns to the same filter', async () => {
  const listener = vi.fn()
  setApiListener(listener)
  const stale = Response.json({ success: false, error: { code: 'AUTH_REQUIRED' } }, { status: 401 })
  let finish!: () => void
  const body = new Promise<void>((resolve) => { finish = resolve })
  const read = stale.arrayBuffer.bind(stale)
  const readBody = vi.spyOn(stale, 'arrayBuffer').mockImplementation(() => body.then(read))
  const fetch = vi.spyOn(globalThis, 'fetch')
    .mockResolvedValueOnce(stale)
    .mockResolvedValueOnce(Response.json({ success: true, data: { items: [] } }))
    .mockResolvedValueOnce(Response.json({ success: true, data: { items: [{ id: 'current' }] } }))
    .mockRejectedValue(new Error('Unexpected refresh'))
  const client = createQueryClient()
  const hook = renderHook((buildingId) => useRooms({ page: 0, buildingId }), {
    initialProps: 'B5',
    wrapper: ({ children }) => <QueryClientProvider client={client}>{children}</QueryClientProvider>,
  })
  await waitFor(() => expect(readBody).toHaveBeenCalled())
  hook.rerender('B6')
  hook.rerender('B5')
  await waitFor(() => expect(hook.result.current.isSuccess).toBe(true))
  finish()
  await readBody.mock.results[0].value
  await new Promise((resolve) => setTimeout(resolve, 0))
  expect(fetch).toHaveBeenCalledTimes(3)
  expect(listener).not.toHaveBeenCalled()
  expect(hook.result.current.data?.items).toEqual([{ id: 'current' }])
  hook.unmount()
  client.clear()
})

it.each(['before headers', 'during body'])('AC-S1-F10-001-03 retries a dropped connection %s', async (stage) => {
  const fetch = vi.spyOn(globalThis, 'fetch')
  const error = new TypeError('Connection lost')
  if (stage === 'before headers') {
    fetch.mockRejectedValueOnce(error)
  } else {
    const response = Response.json({})
    vi.spyOn(response, 'arrayBuffer').mockRejectedValueOnce(error)
    fetch.mockResolvedValueOnce(response)
  }
  fetch.mockResolvedValueOnce(Response.json({ success: true, data: { source: 'UNAVAILABLE', entries: [] } }))
  const client = createQueryClient()
  const hook = renderHook(() => useRoomHistory('capacity', 'B5'), {
    wrapper: ({ children }) => <QueryClientProvider client={client}>{children}</QueryClientProvider>,
  })
  await waitFor(() => expect(hook.result.current.error).toMatchObject({ code: 'NETWORK_ERROR' }))
  expect(fetch).toHaveBeenCalledTimes(1)
  await hook.result.current.refetch()
  await waitFor(() => expect(hook.result.current.isSuccess).toBe(true))
  expect(fetch).toHaveBeenCalledTimes(2)
})
