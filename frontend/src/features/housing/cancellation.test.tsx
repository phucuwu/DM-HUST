import { QueryClientProvider } from '@tanstack/react-query'
import { renderHook, waitFor } from '@testing-library/react'
import { afterEach, expect, it, vi } from 'vitest'
import { createQueryClient } from '../../app/queryClient'
import { useRoomHistory, useRooms } from './api'

afterEach(() => {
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

it('AC-S1-F10-001-03 reports a dropped connection and allows retrying the current history', async () => {
  const fetch = vi.spyOn(globalThis, 'fetch')
    .mockRejectedValueOnce(new TypeError('Connection lost'))
    .mockResolvedValueOnce(Response.json({ success: true, data: { source: 'UNAVAILABLE', entries: [] } }))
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
