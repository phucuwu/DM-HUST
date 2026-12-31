import { QueryClientProvider } from '@tanstack/react-query'
import { act, renderHook, screen, waitFor } from '@testing-library/react'
import { http } from 'msw'
import type { ReactNode } from 'react'
import { afterEach, beforeEach, describe, expect, it } from 'vitest'
import { createQueryClient } from '../../app/queryClient'
import { financeData, METER_E } from '../../mocks/finance'
import { paged } from '../../mocks/financeHandlers'
import { server } from '../../mocks/server'
import { signInAs } from '../../mocks/state'
import { financeKeys } from './api'
import { useAllMeters } from './queries'
import { FINANCE, open, record } from './testUtils'

afterEach(() => server.events.removeAllListeners())

const PATH = '/api/finance/meters'
const newMeter = (identifier: string) => ({ id: crypto.randomUUID(), utility: 'ELECTRICITY' as const, unit: 'kWh', identifier, revision: '0', registerLimit: null })
const pageOf = (request: Request) => Number(new URL(request.url).searchParams.get('page'))
const answer = (request: Request) => Response.json({ success: true, data: paged(financeData.meters, request), message: null })
const refuse = () => Response.json({ success: false, data: null, error: { code: 'INTERNAL_ERROR', message: 'x', details: [] } }, { status: 500 })
const pause = (ms: number) => new Promise((resolve) => setTimeout(resolve, ms))

function gate() {
  let release = () => {}
  const opened = new Promise<void>((resolve) => (release = resolve))
  return { opened, release }
}

function readDirectory(client = createQueryClient()) {
  signInAs(FINANCE)
  const wrapper = ({ children }: { children: ReactNode }) => <QueryClientProvider client={client}>{children}</QueryClientProvider>
  return renderHook(() => useAllMeters(), { wrapper })
}

describe('US-S2-F27-010 the meter directory', () => {
  beforeEach(() => {
    while (financeData.meters.length < 950) financeData.meters.push(newMeter(`M-${financeData.meters.length}`))
  })

  it('AC-S2-F27-010-01 keeps the order of the pages, reads each once and at most three at a time', async () => {
    const asked: number[] = []
    let running = 0
    let most = 0
    server.use(
      http.get(PATH, async ({ request }) => {
        const page = pageOf(request)
        asked.push(page)
        most = Math.max(most, ++running)
        // Later pages answer first.
        await pause(20 - 2 * page)
        running--
        return answer(request)
      }),
    )
    const { result } = readDirectory()
    await waitFor(() => expect(result.current.isSuccess).toBe(true))
    expect(result.current.data).toEqual(financeData.meters)
    expect([...asked].sort((a, b) => a - b)).toEqual([0, 1, 2, 3, 4, 5, 6, 7, 8, 9])
    expect(most).toBe(3)
  })

  it('AC-S2-F27-010-01 asks once when one page holds every meter', async () => {
    financeData.meters.length = 3
    const sent = record()
    const { result } = readDirectory()
    await waitFor(() => expect(result.current.data).toEqual(financeData.meters))
    expect(sent).toHaveLength(1)
  })

  it('AC-S2-F27-010-01 misses no meter when one is added while the pages are read', async () => {
    const before = [...financeData.meters]
    const added = gate()
    let first = true
    server.use(
      http.get(PATH, async ({ request }) => {
        if (first && pageOf(request) === 1) await added.opened
        const response = answer(request)
        if (first && pageOf(request) === 2) {
          // The last meter of page 1 moves to page 2, which was already answered.
          financeData.meters.unshift(newMeter('M-NEW'))
          first = false
          added.release()
        }
        return response
      }),
    )
    const { result } = readDirectory()
    await waitFor(() => expect(result.current.isSuccess).toBe(true))
    expect(result.current.data).toEqual(financeData.meters)
    expect(result.current.data).toEqual(expect.arrayContaining(before))
  })

  it('AC-S2-F27-010-01 fails the whole read on one failed page and asks for no further page', async () => {
    const asked: number[] = []
    const failed = gate()
    server.use(
      http.get(PATH, async ({ request }) => {
        const page = pageOf(request)
        asked.push(page)
        if (page === 2) return refuse()
        if (page > 0) await failed.opened
        return answer(request)
      }),
    )
    const { result } = readDirectory()
    await waitFor(() => expect(result.current.isError).toBe(true))
    failed.release()
    await pause(50)
    expect(result.current.data).toBeUndefined()
    expect(asked).toHaveLength(4)
  })

  it('AC-S2-F27-010-01 stops reading when the screen is left', async () => {
    const asked: number[] = []
    const left = gate()
    server.use(
      http.get(PATH, async ({ request }) => {
        asked.push(pageOf(request))
        if (pageOf(request) > 0) await left.opened
        return answer(request)
      }),
    )
    const { unmount } = readDirectory()
    await waitFor(() => expect(asked).toHaveLength(4))
    unmount()
    left.release()
    await pause(50)
    expect(asked).toHaveLength(4)
  })

  it('AC-S2-F27-010-01 checks a known directory with one page and keeps the same list', async () => {
    const client = createQueryClient()
    const { result } = readDirectory(client)
    await waitFor(() => expect(result.current.isSuccess).toBe(true))
    const known = result.current.data
    const sent = record()
    await act(() => client.invalidateQueries({ queryKey: financeKeys.all }))
    expect(sent.map((s) => s.query.get('page'))).toEqual(['0'])
    expect(result.current.data).toBe(known)
  })

  it('AC-S2-F27-010-01 shows a meter another user added on the next visit', async () => {
    const client = createQueryClient()
    const visit = readDirectory(client)
    await waitFor(() => expect(visit.result.current.isSuccess).toBe(true))
    visit.unmount()
    financeData.meters.splice(420, 0, newMeter('M-NEW'))
    const { result } = readDirectory(client)
    await waitFor(() => expect(result.current.data).toEqual(financeData.meters))
  })

  it('AC-S2-F27-010-01 names the meter of one reading without the directory', async () => {
    const readingId = 'f4000000-0000-4000-8000-000000000001'
    financeData.readings.push({
      id: crypto.randomUUID(), readingId, meterId: METER_E, observedAt: '2026-11-30T03:00:42Z', recordedAt: '2026-12-01T03:00:00Z',
      registerValue: '120', unit: 'kWh', revision: '1', supersedesRevision: null, sourceCorrectionId: null, reason: null,
    })
    const sent = record()
    open(`/tai-chinh/chi-so/${readingId}`)
    expect(await screen.findByText('DIEN-B5-305')).toBeInTheDocument()
    expect(sent.map((s) => s.path)).toEqual([`/readings/${readingId}/history`, `/meters/${METER_E}`])
  })
})
