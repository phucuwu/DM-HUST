import { screen, waitFor } from '@testing-library/react'
import { http } from 'msw'
import { afterAll, afterEach, beforeAll, describe, expect, it, vi } from 'vitest'
import { financeData, METER_E, METER_SPARE } from '../../mocks/finance'
import { ROOM_B5_305 } from '../../mocks/housing'
import { server } from '../../mocks/server'
import { failWith } from '../../test/helpers'
import { inDialog, json, noDialog, open, posts, record, rows, stubNativeFiles } from './testUtils'

beforeAll(stubNativeFiles)
afterAll(() => vi.unstubAllGlobals())
afterEach(() => server.events.removeAllListeners())

const file = () => new File(['bien ban lap dat'], 'bien-ban.txt', { type: 'text/plain' })

async function fillAssignment(user: ReturnType<typeof open>['user'], roomId = ROOM_B5_305) {
  await user.click(await screen.findByRole('button', { name: 'Gán phòng' }))
  await inDialog().findByRole('option', { name: 'B5' })
  await user.selectOptions(inDialog().getByLabelText('Tòa nhà'), 'B5')
  await inDialog().findByRole('option', { name: '305' })
  await user.selectOptions(inDialog().getByLabelText('Phòng'), roomId)
  await user.type(inDialog().getByLabelText('Từ lúc (giờ Việt Nam)'), '2027-01-01T08:00')
  await user.upload(inDialog().getByLabelText('Tệp chứng từ (CSV, TXT, JSON)'), file())
}

describe('US-S2-F27-002 meters', () => {
  it('AC-S2-F27-002-01 lists meters, filters by utility and opens one with its rooms', async () => {
    const sent = record()
    const { user } = open('/tai-chinh/cong-to')
    await screen.findByRole('table')
    expect(rows()).toHaveLength(3)
    expect(screen.getAllByText('Chưa cấu hình')).toHaveLength(2)
    expect(sent[0].query.toString()).toBe('page=0&size=20&sort=id%2Casc')
    await user.click(screen.getByRole('button', { name: 'Nước' }))
    await waitFor(() => expect(rows()).toHaveLength(1))
    expect(sent[sent.length - 1].query.get('utility')).toBe('WATER')
    await user.click(screen.getByRole('button', { name: 'Tất cả' }))
    await user.click(await screen.findByRole('link', { name: 'DIEN-B5-305' }))
    expect(await screen.findByText('B5 – phòng 305')).toBeInTheDocument()
    expect(screen.getByText(METER_E)).toBeInTheDocument() // what the CSV needs
    expect(screen.getByText('00:00 01/01/2026')).toBeInTheDocument()
    expect(sent.map((s) => s.path)).toContain(`/meters/${METER_E}/assignments`)
  })

  it('AC-S2-F27-002-02 adds a meter with the unit of its utility and opens it', async () => {
    const sent = record()
    const { app, user } = open('/tai-chinh/cong-to')
    await user.click(await screen.findByRole('button', { name: 'Thêm công tơ' }))
    await user.selectOptions(inDialog().getByLabelText('Loại'), 'WATER')
    await user.type(inDialog().getByLabelText('Mã công tơ'), 'NUOC-B6-101')
    await user.click(inDialog().getByRole('button', { name: 'Lưu' }))
    expect(await screen.findByRole('heading', { level: 1, name: 'NUOC-B6-101' })).toBeInTheDocument()
    expect(app.location()).toMatch(/\/tai-chinh\/cong-to\/.+/)
    expect(json(posts(sent)[0])).toEqual({ requestId: expect.any(String), utility: 'WATER', unit: 'm3', identifier: 'NUOC-B6-101', registerLimit: null })
  })

  it('AC-S2-F27-002-03 keeps the input when the meter exists or a field is refused', async () => {
    const sent = record()
    const { user } = open('/tai-chinh/cong-to')
    await user.click(await screen.findByRole('button', { name: 'Thêm công tơ' }))
    await user.type(inDialog().getByLabelText('Mã công tơ'), 'DIEN-B5-305')
    await user.click(inDialog().getByRole('button', { name: 'Lưu' }))
    expect(await inDialog().findByText('Công tơ này đã có.')).toBeInTheDocument()
    expect(inDialog().getByLabelText('Mã công tơ')).toHaveValue('DIEN-B5-305')
    expect(posts(sent)).toHaveLength(1)
    await user.type(inDialog().getByLabelText('Giới hạn số đo (không bắt buộc)'), 'abc')
    await user.click(inDialog().getByRole('button', { name: 'Lưu' }))
    expect(await inDialog().findByText('Thông tin chưa hợp lệ. Hãy kiểm tra lại.')).toBeInTheDocument()
    expect(inDialog().getByLabelText('Giới hạn số đo (không bắt buộc)')).toHaveAttribute('aria-invalid', 'true')
  })

  it('AC-S2-F27-002-04 uploads the evidence, assigns the room and reads the list again', async () => {
    const sent = record()
    const { user } = open(`/tai-chinh/cong-to/${METER_SPARE}`)
    // the spare electricity meter has no room yet; B5 305 already has one, so free it first
    financeData.assignments = financeData.assignments.filter((a) => a.meterId !== METER_E)
    await fillAssignment(user)
    await user.click(inDialog().getByRole('button', { name: 'Gán phòng' }))
    await noDialog()
    const [upload, assign] = posts(sent)
    expect([upload.path, upload.query.get('kind'), upload.type]).toEqual(['/evidence', 'REPLACEMENT', 'text/plain'])
    expect(json(assign)).toEqual({
      requestId: expect.any(String),
      roomId: ROOM_B5_305,
      effectiveFrom: '2027-01-01T01:00:00.000Z',
      effectiveTo: null,
      evidenceReference: financeData.evidence[0].id,
      expectedRevision: '0',
    })
    expect(await screen.findByText('08:00 01/01/2027')).toBeInTheDocument()
  })

  it('AC-S2-F27-002-05 shows an overlap, reads the meter again and retries nothing', async () => {
    const sent = record()
    const { user } = open(`/tai-chinh/cong-to/${METER_SPARE}`)
    await fillAssignment(user)
    const before = sent.filter((s) => s.path === `/meters/${METER_SPARE}`).length
    await user.click(inDialog().getByRole('button', { name: 'Gán phòng' }))
    expect(await inDialog().findByText('Phòng hoặc công tơ đã được gán trong khoảng thời gian đó, hoặc vừa thay đổi.')).toBeInTheDocument()
    await waitFor(() => expect(sent.filter((s) => s.path === `/meters/${METER_SPARE}`).length).toBeGreaterThan(before))
    expect(sent.filter((s) => s.path === `/meters/${METER_SPARE}/assignments` && s.method === 'GET').length).toBeGreaterThan(1)
    expect(posts(sent).filter((s) => s.path.endsWith('/assignments'))).toHaveLength(1)
  })

  it('AC-S2-F27-002-05 sends the same request again only after a lost answer', async () => {
    const sent = record()
    server.use(http.post('/api/finance/meters/:id/assignments', () => Response.error(), { once: true }))
    financeData.assignments = []
    const { user } = open(`/tai-chinh/cong-to/${METER_SPARE}`)
    await fillAssignment(user)
    await user.click(inDialog().getByRole('button', { name: 'Gán phòng' }))
    await user.click(await inDialog().findByRole('button', { name: 'Thử lại' }))
    await noDialog()
    const assigns = posts(sent).filter((s) => s.path.endsWith('/assignments'))
    expect(assigns).toHaveLength(2)
    expect(assigns[1].body).toBe(assigns[0].body)
    expect(posts(sent).filter((s) => s.path === '/evidence')).toHaveLength(1)
  })

  it('AC-S2-F27-001-02 shows the forbidden page when a finance route answers FORBIDDEN', async () => {
    failWith('get', '/api/finance/meters', 403, 'FORBIDDEN')
    open('/tai-chinh/cong-to')
    expect(await screen.findByText('Bạn không có quyền xem trang này')).toBeInTheDocument()
  })
})
