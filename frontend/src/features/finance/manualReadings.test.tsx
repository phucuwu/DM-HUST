import { act, fireEvent, screen, within } from '@testing-library/react'
import { afterAll, afterEach, beforeAll, describe, expect, it, vi } from 'vitest'
import { financeData, METER_E, METER_W } from '../../mocks/finance'
import { server } from '../../mocks/server'
import { setLanguage } from '../../shared/language'
import { finance, pages } from '../../shared/messages'
import { countOptionBuilds } from '../../test/helpers'
import { json, open, posts, record, rows, stubNativeFiles } from './testUtils'

beforeAll(stubNativeFiles)
afterAll(() => vi.unstubAllGlobals())
afterEach(() => {
  server.events.removeAllListeners()
  vi.restoreAllMocks()
})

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

  it('AC-S2-F27-005-01 draws only the row being typed in and builds no meter list again', async () => {
    const { user } = await start()
    await user.click(screen.getByRole('button', { name: 'Thêm dòng' }))
    const value = screen.getAllByLabelText('Số đo')[1] as HTMLInputElement
    await user.click(value)
    const builds = countOptionBuilds(METER_E)
    const drawn = vi.spyOn(finance.reading, 'row')
    await user.keyboard('15')
    await user.keyboard('{ArrowLeft}2')
    expect(value).toHaveValue('125')
    expect(value).toHaveFocus()
    expect(value.selectionStart).toBe(2)
    expect(new Set(drawn.mock.calls.map(([n]) => n))).toEqual(new Set([2]))
    expect(builds()).toBe(0)
  })

  it('AC-S2-F27-005-01 sends the last values after a row is removed and two rows change together', async () => {
    const sent = record()
    const { user } = await start()
    await user.click(screen.getByRole('button', { name: 'Thêm dòng' }))
    await user.click(screen.getByRole('button', { name: 'Thêm dòng' }))
    await user.selectOptions(screen.getAllByLabelText('Công tơ')[0], METER_E)
    await user.selectOptions(screen.getAllByLabelText('Công tơ')[2], METER_W)
    await user.click(screen.getByRole('button', { name: 'Xóa dòng 2' }))
    expect(screen.getAllByRole('group', { name: /^Chỉ số \d/ }).map((g) => within(g).getByRole('button').getAttribute('aria-label'))).toEqual(['Xóa dòng 1', 'Xóa dòng 2'])
    for (const time of screen.getAllByLabelText('Thời điểm đọc (giờ Việt Nam)')) fireEvent.change(time, { target: { value: '2026-11-30T10:00' } })
    await user.upload(screen.getAllByLabelText('Tệp chứng từ (CSV, TXT, JSON)')[1], support())
    // One batch: neither change may start from the rows before the other.
    act(() => {
      fireEvent.change(screen.getByLabelText('Số đo (kWh)'), { target: { value: '7' } })
      fireEvent.change(screen.getByLabelText('Số đo (m3)'), { target: { value: '8' } })
    })
    fireEvent.change(screen.getByLabelText('Số đo (m3)'), { target: { value: '89' } })
    fireEvent.click(screen.getByRole('button', { name: 'Gửi kiểm tra' }))
    await screen.findByRole('heading', { level: 1, name: 'Kết quả kiểm tra chỉ số' })
    const sentRows = json(posts(sent)[2]).rows as { meterId: string; registerValue: string; unit: string }[]
    expect(sentRows.map((r) => [r.meterId, r.registerValue, r.unit])).toEqual([
      [METER_E, '7', 'kWh'],
      [METER_W, '89', 'm3'],
    ])
  })

  it('AC-S2-F27-005-02 shows every row and its messages in the new language and keeps the values', async () => {
    const { user } = await start()
    await user.click(screen.getByRole('button', { name: 'Thêm dòng' }))
    await user.selectOptions(screen.getAllByLabelText('Công tơ')[0], METER_E)
    await user.type(screen.getByLabelText('Số đo (kWh)'), '1,5')
    await user.click(screen.getByRole('button', { name: 'Gửi kiểm tra' }))
    act(() => setLanguage('en'))
    const groups = [1, 2].map((n) => within(screen.getByRole('group', { name: `Reading ${n}` })))
    groups.forEach((row, i) => {
      expect(row.getByRole('button', { name: `Remove row ${i + 1}` })).toBeInTheDocument()
      expect(row.getAllByRole('option')[0]).toHaveTextContent(pages.common.notSet)
      expect(row.getByText(finance.decimal)).toBeInTheDocument()
      expect(row.getAllByText(finance.required)).toHaveLength(i + 1)
    })
    expect(groups[0].getByRole('combobox')).toHaveValue(METER_E)
    expect(groups[0].getByRole('textbox')).toHaveValue('1,5')
    expect(screen.queryByText(/Chỉ số \d/)).not.toBeInTheDocument()
  })
})
