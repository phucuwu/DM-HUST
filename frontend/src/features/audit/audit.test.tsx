import { fireEvent, screen, waitFor, within } from '@testing-library/react'
import { http, HttpResponse } from 'msw'
import { afterEach, beforeEach, describe, expect, it } from 'vitest'
import { accounts } from '../../mocks/fixtures'
import { addNoticesDemo, noticeData } from '../../mocks/notices'
import { server } from '../../mocks/server'
import { open, refuse, rows, STAFF } from '../residency/testUtils'

const FINANCE = 'lan.vt@ktx.hust.edu.vn'
const PATH = '/api/audit-history'
const ACTOR = 'b2e1d3c5-0002-4000-8000-000000000102'

let sent: URL[] = []
const collect = ({ request }: { request: Request }) => sent.push(new URL(request.url))
const searches = () => sent.filter((u) => u.pathname === PATH).map((u) => Object.fromEntries(u.searchParams))

beforeEach(() => {
  addNoticesDemo()
  sent = []
  server.events.on('request:start', collect)
})
afterEach(() => {
  server.events.removeListener('request:start', collect)
})

const openHistory = async (path = '/lich-su-thay-doi', email = FINANCE) => {
  const app = open(path, email)
  await screen.findByRole('table')
  return app
}
const search = () => screen.getByRole('button', { name: 'Tìm' })
const type = (label: string, value: string) => fireEvent.change(screen.getByLabelText(label), { target: { value } })

describe('US-S2-F26-008 review the history of sensitive changes', () => {
  it('AC-S2-F26-008-01 lists the entries of the team, newest first, with values and corrections', async () => {
    const { user } = await openHistory()
    expect(searches()).toEqual([{ domain: 'FINANCE' }])
    expect(rows()).toHaveLength(2)
    const [first, second] = rows()
    for (const value of ['CHARGE_ADJUSTED', 'Điều chỉnh phí', 'ADJ-1', 'FINANCE_STAFF', ACTOR, 'Tính sai tiền phòng', 'Sửa một bản ghi trước đó', 'Ghi lúc', 'Hiệu lực']) {
      expect(first).toHaveTextContent(value)
    }
    expect(second).toHaveTextContent('INVOICE_ISSUED')
    expect(second).toHaveTextContent('Đã được bản ghi khác sửa')
    await user.click(within(first).getByRole('button', { name: 'Xem giá trị' }))
    expect(screen.getByText('Trước').nextElementSibling).toHaveTextContent('amount: 400000')
    expect(screen.getByText('Sau').nextElementSibling).toHaveTextContent('amount: 350000')
  })

  it('AC-S2-F26-008-01 lets an account with both roles choose the area', async () => {
    accounts.find((a) => a.me.email === STAFF)!.me.roles = ['ACCOMMODATION_STAFF', 'FINANCE_STAFF']
    const { user } = await openHistory('/lich-su-thay-doi', STAFF)
    expect(searches()).toEqual([{ domain: 'ACCOMMODATION' }])
    await user.click(screen.getByRole('button', { name: 'Tài chính' }))
    expect(await screen.findByText('CHARGE_ADJUSTED')).toBeInTheDocument()
    expect(searches().pop()).toEqual({ domain: 'FINANCE' })
  })

  it('AC-S2-F26-008-02 sends the filters without a cursor', async () => {
    const { user } = await openHistory()
    await user.selectOptions(screen.getByLabelText('Loại bản ghi'), 'INVOICE')
    type('Mã bản ghi', 'INV-2026-12-0001')
    type('Loại sự kiện', 'INVOICE_ISSUED')
    type('Mã người thực hiện', ACTOR)
    type('Từ thời điểm', '2020-01-01T07:00')
    type('Đến thời điểm', '2099-01-01T07:00')
    await user.click(search())
    await waitFor(() =>
      expect(searches().pop()).toEqual({
        domain: 'FINANCE',
        recordType: 'INVOICE',
        recordRef: 'INV-2026-12-0001',
        eventType: 'INVOICE_ISSUED',
        actorId: ACTOR,
        from: '2020-01-01T00:00:00.000Z',
        to: '2099-01-01T00:00:00.000Z',
      }),
    )
  })

  it('AC-S2-F26-008-02 appends the next entries with "Xem thêm", even after an empty page', async () => {
    const cursors: (string | null)[] = []
    server.use(
      http.get(PATH, ({ request }) => {
        const cursor = new URL(request.url).searchParams.get('cursor')
        cursors.push(cursor)
        const [items, next] = cursor === null ? [[], 'a'] : cursor === 'a' ? [[noticeData.audit[0]], 'b'] : [[noticeData.audit[1]], null]
        return HttpResponse.json({ success: true, data: { items, gaps: [], size: 20, hasMore: next !== null, nextCursor: next }, message: null })
      }),
    )
    const { user } = open('/lich-su-thay-doi', FINANCE)
    await user.click(await screen.findByRole('button', { name: 'Xem thêm' }))
    expect(await screen.findByText('CHARGE_ADJUSTED')).toBeInTheDocument()
    await user.click(screen.getByRole('button', { name: 'Xem thêm' }))
    expect(await screen.findByText('INVOICE_ISSUED')).toBeInTheDocument()
    expect(rows()).toHaveLength(2)
    expect(screen.queryByRole('button', { name: 'Xem thêm' })).not.toBeInTheDocument()
    expect(cursors).toEqual([null, 'a', 'b'])
  })

  it('AC-S2-F26-008-02 says when nothing matches', async () => {
    noticeData.audit = []
    open('/lich-su-thay-doi', FINANCE)
    expect(await screen.findByText('Không có thay đổi nào khớp.')).toBeInTheDocument()
  })

  it('AC-S2-F26-008-03 shows each gap of a searched record once', async () => {
    noticeData.auditPageSize = 1
    noticeData.audit = noticeData.audit.map((a) => ({ ...a, recordType: 'PAYMENT_ACTION', recordRef: 'PAY-1' }))
    const { user } = await openHistory('/lich-su-thay-doi?recordType=PAYMENT_ACTION&recordRef=PAY-1')
    const gap = /Kết quả “Khoản thanh toán của bạn đã được xác nhận” lúc 09:00 20\/12\/2026 không có bản ghi lịch sử/
    expect(screen.getByText(gap)).toBeInTheDocument()
    await user.click(screen.getByRole('button', { name: 'Xem thêm' }))
    await waitFor(() => expect(rows()).toHaveLength(2))
    expect(screen.getAllByText(gap)).toHaveLength(1)
  })

  it.each([
    ['VALIDATION_FAILED', 400, 'Thông tin chưa hợp lệ.'],
    ['FORBIDDEN', 403, 'Bạn không có quyền làm việc này.'],
    ['NETWORK_ERROR', 0, 'Kiểm tra kết nối mạng rồi thử lại.'],
  ])('AC-S2-F26-008-04 shows %s without an earlier result', async (code, status, message) => {
    const { user } = await openHistory()
    if (status) refuse('get', PATH, code, status)
    else server.use(http.get(PATH, () => HttpResponse.error()))
    await user.click(search())
    expect(await screen.findByRole('alert')).toHaveTextContent(message)
    expect(screen.queryByRole('table')).not.toBeInTheDocument()
  })

  it('AC-S2-F26-008-04 gives an account with neither role no entry and the forbidden page', async () => {
    open('/lich-su-thay-doi', 'ha.pt@ktx.hust.edu.vn')
    expect(await screen.findByText('Bạn không có quyền xem trang này')).toBeInTheDocument()
    expect(screen.queryByRole('link', { name: 'Lịch sử thay đổi' })).not.toBeInTheDocument()
    expect(searches()).toEqual([])
  })
})
