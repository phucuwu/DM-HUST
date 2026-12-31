import { act, fireEvent, screen, waitFor, within } from '@testing-library/react'
import { http } from 'msw'
import { afterAll, afterEach, beforeAll, describe, expect, it, vi } from 'vitest'
import { financeData, METER_E, METER_W } from '../../mocks/finance'
import { server } from '../../mocks/server'
import { setLanguage } from '../../shared/language'
import { countOptionBuilds, failWith } from '../../test/helpers'
import { inDialog, json, noDialog, open, posts, record, rows, stubNativeFiles } from './testUtils'

beforeAll(stubNativeFiles)
afterAll(() => vi.unstubAllGlobals())
afterEach(() => server.events.removeAllListeners())

const READING = 'f4000000-0000-4000-8000-000000000001'
const CORRECT = '/api/finance/readings/:id/corrections'

function seed() {
  const base = { recordedAt: '2026-12-01T03:00:00Z', supersedesRevision: null, sourceCorrectionId: null, reason: null, revision: '1' }
  financeData.readings.push(
    { ...base, id: crypto.randomUUID(), readingId: READING, meterId: METER_E, observedAt: '2026-11-30T03:00:42Z', registerValue: '120', unit: 'kWh' },
    { ...base, id: crypto.randomUUID(), readingId: crypto.randomUUID(), meterId: METER_W, observedAt: '2026-10-31T03:00:00Z', registerValue: '33', unit: 'm3' },
  )
}

async function correct(value = '125') {
  const app = open(`/tai-chinh/chi-so/${READING}`)
  await app.user.click(await screen.findByRole('button', { name: 'Đính chính' }))
  await app.user.type(inDialog().getByLabelText('Số đo mới (kWh)'), value)
  await app.user.type(inDialog().getByLabelText('Lý do'), 'Đọc nhầm số')
  await app.user.upload(inDialog().getByLabelText('Tệp chứng từ (CSV, TXT, JSON)'), new File(['bien ban'], 'bb.txt', { type: 'text/plain' }))
  return app
}

const confirm = (user: ReturnType<typeof open>['user'], name = 'Đính chính') => user.click(inDialog().getByRole('button', { name }))

describe('US-S2-F27-010 readings', () => {
  it('AC-S2-F27-010-01 keeps the meter list while another filter changes and names it in the new language', async () => {
    seed()
    open('/tai-chinh/chi-so')
    await screen.findByRole('option', { name: 'DIEN-B5-305' })
    await screen.findByRole('table')
    const builds = countOptionBuilds(METER_E)
    fireEvent.change(screen.getByLabelText('Từ thời điểm'), { target: { value: '2026-11-01T00:00' } })
    await waitFor(() => expect(rows()).toHaveLength(1))
    expect(builds()).toBe(0)
    vi.restoreAllMocks()
    act(() => setLanguage('en'))
    expect(within(screen.getByLabelText('Filter by meter')).getAllByRole('option').map((o) => o.textContent)).toEqual(expect.arrayContaining(['All', 'DIEN-B5-305']))
  })

  it('AC-S2-F27-010-01 lists readings by meter and time and opens a history', async () => {
    seed()
    const sent = record()
    const { user } = open('/tai-chinh/chi-so')
    await screen.findByRole('table')
    await screen.findAllByText('DIEN-B5-305')
    expect(rows()).toHaveLength(2)
    expect(sent.find((s) => s.path === '/readings')!.query.toString()).toBe('page=0&size=20&sort=observedAt%2Cdesc')
    fireEvent.change(screen.getByLabelText('Từ thời điểm'), { target: { value: '2026-11-01T00:00' } })
    await waitFor(() => expect(rows()).toHaveLength(1))
    expect(sent[sent.length - 1].query.get('from')).toBe('2026-10-31T17:00:00.000Z')
    await user.selectOptions(screen.getByLabelText('Lọc theo công tơ'), METER_E)
    await waitFor(() => expect(sent[sent.length - 1].query.get('meterId')).toBe(METER_E))
    await user.click(await screen.findByRole('link', { name: '10:00 30/11/2026' }))
    expect(await screen.findByRole('heading', { level: 1, name: 'Lịch sử chỉ số' })).toBeInTheDocument()
    expect(await screen.findByRole('columnheader', { name: 'Ghi lúc' })).toBeInTheDocument()
    expect(sent.map((s) => s.path)).toContain(`/readings/${READING}/history`)
  })

  it('AC-S2-F27-010-02 uploads the evidence, posts the correction and reads again', async () => {
    seed()
    const sent = record()
    const { user } = await correct()
    expect(inDialog().getByText(/có thể làm thay đổi khoản phải thu/)).toBeInTheDocument()
    await confirm(user)
    await noDialog()
    const [upload, command] = posts(sent)
    expect(upload.query.get('kind')).toBe('CORRECTION')
    expect(command.path).toBe(`/readings/${READING}/corrections`)
    expect(json(command)).toEqual({
      requestId: expect.any(String),
      sourceCorrectionId: expect.any(String),
      expectedRevision: '1',
      registerValue: '125',
      observedAt: '2026-11-30T03:00:42Z',
      unit: 'kWh',
      evidenceReference: financeData.evidence[0].id,
      reason: 'Đọc nhầm số',
      rolloverEvidenceReference: null,
    })
    await waitFor(() => expect(rows(screen.getByRole('table'))).toHaveLength(2))
    expect(within(screen.getByRole('table')).getByText('125 kWh')).toBeInTheDocument()
  })

  it.each([
    ['REVISION_CONFLICT', /Dữ liệu vừa thay đổi/],
    ['CORRECTION_CONFLICT', /Chưa có gì thay đổi/],
  ])('AC-S2-F27-010-03 shows %s and reloads the history', async (code, message) => {
    seed()
    failWith('post', CORRECT, 409, code)
    const sent = record()
    const { user } = await correct()
    await confirm(user)
    expect(await inDialog().findByText(message)).toBeInTheDocument()
    await waitFor(() => expect(sent.filter((s) => s.path.endsWith('/history'))).toHaveLength(2))
    expect(financeData.readings).toHaveLength(2)
  })

  it('AC-S2-F27-010-03 offers the same request again on CONCURRENT_RETRY', async () => {
    seed()
    server.use(http.post(CORRECT, () => Response.json({ success: false, data: null, error: { code: 'CONCURRENT_RETRY', message: 'x', details: [] } }, { status: 409 }), { once: true }))
    const sent = record()
    const { user } = await correct()
    await confirm(user)
    await user.click(await inDialog().findByRole('button', { name: 'Thử lại' }))
    await noDialog()
    const commands = posts(sent).filter((s) => s.path.endsWith('/corrections'))
    expect(commands[1].body).toBe(commands[0].body)
  })
})
