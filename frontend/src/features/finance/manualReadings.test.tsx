import { screen } from '@testing-library/react'
import { afterAll, afterEach, beforeAll, describe, expect, it, vi } from 'vitest'
import { financeData, METER_E, METER_W } from '../../mocks/finance'
import { server } from '../../mocks/server'
import { json, open, posts, record, rows, stubNativeFiles } from './testUtils'

beforeAll(stubNativeFiles)
afterAll(() => vi.unstubAllGlobals())
afterEach(() => server.events.removeAllListeners())

async function start() {
  const app = open('/tai-chinh/chi-so')
  await app.user.click(await screen.findByRole('button', { name: 'Nhập chỉ số' }))
  await app.user.click(screen.getByRole('button', { name: 'Nhập tay' }))
  await screen.findAllByRole('option', { name: 'DIEN-B5-305' })
  await screen.findAllByRole('option', { name: 'NUOC-B5-305' })
  return app
}

const support = () => new File(['so doc'], 'so-doc.txt', { type: 'text/plain' })

describe('US-S2-F27-005 readings by hand', () => {
  it('AC-S2-F27-005-01 sends the typed rows with their retained JSON source', async () => {
    const sent = record()
    const { user } = await start()
    await user.click(screen.getByRole('button', { name: 'Thêm dòng' }))
    const meters = screen.getAllByLabelText('Công tơ')
    const times = screen.getAllByLabelText('Thời điểm đọc (giờ Việt Nam)')
    await user.selectOptions(meters[0], METER_E)
    await user.selectOptions(meters[1], METER_W)
    await user.type(times[0], '2026-11-30T10:00')
    await user.type(times[1], '2026-11-30T10:05')
    await user.type(screen.getByLabelText('Số đo (kWh)'), '120.5')
    await user.type(screen.getByLabelText('Số đo (m3)'), '33')
    await user.upload(screen.getAllByLabelText('Tệp chứng từ (CSV, TXT, JSON)')[1], support())
    await user.click(screen.getByRole('button', { name: 'Gửi kiểm tra' }))
    expect(await screen.findByRole('heading', { level: 1, name: 'Kết quả kiểm tra chỉ số' })).toBeInTheDocument()
    expect(await screen.findAllByRole('row')).toHaveLength(3)
    expect(rows()).toHaveLength(2)

    const [file, source, stage] = posts(sent)
    expect([file.query.get('kind'), file.type, source.query.get('kind'), source.type]).toEqual(['READING_SOURCE', 'text/plain', 'READING_SOURCE', 'application/json'])
    const evidenceReference = financeData.evidence[0].id
    const expected = [
      { meterId: METER_E, observedAt: '2026-11-30T03:00:00.000Z', registerValue: '120.5', unit: 'kWh', evidenceReference },
      { meterId: METER_W, observedAt: '2026-11-30T03:05:00.000Z', registerValue: '33', unit: 'm3', evidenceReference },
    ]
    expect(JSON.parse(source.body)).toEqual(expected)
    expect(json(stage)).toEqual({ requestId: expect.any(String), sourceReference: financeData.evidence[1].id, rows: expected })
    expect(financeData.imports[0].accepted).toBe(false)
  })

  it('AC-S2-F27-005-02 marks a row with a missing or wrong value and sends nothing', async () => {
    const sent = record()
    const { user } = await start()
    await user.selectOptions(screen.getByLabelText('Công tơ'), METER_E)
    await user.type(screen.getByLabelText('Số đo (kWh)'), '1,5')
    await user.click(screen.getByRole('button', { name: 'Gửi kiểm tra' }))
    expect(screen.getByLabelText('Số đo (kWh)')).toHaveAttribute('aria-invalid', 'true')
    expect(screen.getByLabelText('Thời điểm đọc (giờ Việt Nam)')).toHaveAttribute('aria-invalid', 'true')
    expect(posts(sent)).toEqual([])
  })
})
