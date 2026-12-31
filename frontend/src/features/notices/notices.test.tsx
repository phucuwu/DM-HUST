import { focusManager } from '@tanstack/react-query'
import { screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { http, HttpResponse } from 'msw'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { APP_REJECTED } from '../../mocks/applications'
import { addPaymentsDemo, INVOICE_OPEN } from '../../mocks/payments'
import { addNoticesDemo, NOTICE_APPROVED, NOTICE_INVOICE, NOTICE_ROOM, noticeData } from '../../mocks/notices'
import { server } from '../../mocks/server'
import { signInAs } from '../../mocks/state'
import { renderApp } from '../../test/renderApp'
import { AN, open, refuse, STAFF } from '../residency/testUtils'

const APPROVED_TEXT = 'Hồ sơ đăng ký của bạn đã được duyệt'
const ROOM_TEXT = 'Bạn đã được xếp phòng'
const INVOICE_TEXT = 'Bạn có hóa đơn mới'

let sent: { method: string; url: URL; background: boolean; body: Promise<string> }[] = []
const collect = ({ request }: { request: Request }) => {
  sent.push({ method: request.method, url: new URL(request.url), background: request.headers.get('X-Background-Request') === 'true', body: request.clone().text() })
}
const of = (method: string, path: string) => sent.filter((r) => r.method === method && r.url.pathname === path)
const counts = () => of('GET', '/api/me/notices').filter((r) => r.url.searchParams.get('size') === '1')

beforeEach(() => {
  addNoticesDemo()
  sent = []
  server.events.on('request:start', collect)
})
afterEach(() => {
  server.events.removeListener('request:start', collect)
  focusManager.setFocused(undefined)
  vi.useRealTimers()
})

const menuEntry = async () => within((await screen.findAllByRole('navigation', { name: 'Điều hướng chính' }))[0]).getByRole('link', { name: /^Thông báo/ })

// The row of the first notice with this text.
const row = async (label: string) => (await screen.findAllByRole('button', { name: new RegExp(label) }))[0].closest('li')!

describe('US-S2-F26-001 see my notices and the unread number', () => {
  it('AC-S2-F26-001-01 lists the notices newest first with kind, time, read state and paging', async () => {
    open('/thong-bao', AN)
    const items = await screen.findAllByRole('listitem')
    expect(items[0]).toHaveTextContent(APPROVED_TEXT)
    expect(items[1]).toHaveTextContent(ROOM_TEXT)
    expect(items[0]).toHaveTextContent('Chưa đọc')
    expect(items[0]).toHaveTextContent(/\d{2}\/\d{2}\/\d{4}/)
    expect(items[3]).not.toHaveTextContent('Chưa đọc')
    expect(screen.getByText('Chưa đọc: 3')).toBeInTheDocument()
    expect(screen.queryByText('Bạn có thông báo mới')).not.toBeInTheDocument()
    expect(of('GET', '/api/me/notices').some((r) => r.url.search === '?page=0&size=20')).toBe(true)

    noticeData.notices = [...noticeData.notices, ...noticeData.notices.filter((n) => n.read).map((n) => ({ ...n, id: crypto.randomUUID() }))]
    await userEvent.click(await screen.findByRole('button', { name: /Đánh dấu đã đọc/, description: APPROVED_TEXT }))
    await userEvent.click(await screen.findByRole('button', { name: /^Trang 2/ }))
    await waitFor(() => expect(of('GET', '/api/me/notices').some((r) => r.url.search === '?page=1&size=20')).toBe(true))
  })

  it('AC-S2-F26-001-01 says when there is no notice', async () => {
    noticeData.notices = []
    open('/thong-bao', AN)
    expect(await screen.findByText('Bạn chưa có thông báo nào.')).toBeInTheDocument()
  })

  it('AC-S2-F26-001-02 asks for the number in the background on load and every 60 seconds while visible', async () => {
    vi.useFakeTimers({ shouldAdvanceTime: true })
    signInAs(AN)
    renderApp('/')
    await waitFor(async () => expect(await menuEntry()).toHaveTextContent('3 thông báo chưa đọc'))
    expect(counts()).toHaveLength(1)
    expect(counts()[0].url.search).toBe('?page=0&size=1')

    noticeData.notices.forEach((n) => (n.read = true))
    await vi.advanceTimersByTimeAsync(60_000)
    await waitFor(async () => expect((await menuEntry()).textContent).toBe('Thông báo'))
    expect(counts()).toHaveLength(2)
    expect(of('GET', '/api/me/notices').every((r) => r.background)).toBe(true)

    focusManager.setFocused(false)
    await vi.advanceTimersByTimeAsync(180_000)
    expect(counts()).toHaveLength(2)
  })

  it('AC-S2-F26-001-03 shows an error with a retry button for a failed list, and no number for a failed count', async () => {
    server.use(http.get('/api/me/notices', () => HttpResponse.error()))
    open('/thong-bao', AN)
    const alert = await screen.findByRole('alert')
    expect(alert).toHaveTextContent('Không tải được dữ liệu')
    expect(screen.queryByText('Bạn chưa có thông báo nào.')).not.toBeInTheDocument()
    expect((await menuEntry()).textContent).toBe('Thông báo')
    expect(screen.getAllByRole('alert')).toHaveLength(1)
    server.resetHandlers()
    await userEvent.click(within(alert).getByRole('button', { name: 'Thử lại' }))
    expect((await screen.findAllByText(APPROVED_TEXT)).length).toBeGreaterThan(0)
  })

  it('AC-S2-F26-001-04 gives staff no entry, no request and the forbidden page', async () => {
    open('/thong-bao', STAFF)
    expect(await screen.findByText('Bạn không có quyền xem trang này')).toBeInTheDocument()
    expect(screen.queryByRole('link', { name: /^Thông báo/ })).not.toBeInTheDocument()
    expect(of('GET', '/api/me/notices')).toHaveLength(0)
  })

  it('AC-S2-F26-001-04 gives a student without an approved profile no entry and no request', async () => {
    const { app } = open('/thong-bao', 'mai.tt225510@sis.hust.edu.vn')
    await waitFor(() => expect(app.location()).toBe('/ho-so'))
    await screen.findAllByRole('navigation', { name: 'Điều hướng chính' })
    expect(screen.queryByRole('link', { name: /^Thông báo/ })).not.toBeInTheDocument()
    expect(of('GET', '/api/me/notices')).toHaveLength(0)
  })
})

describe('US-S2-F26-002 open a notice and mark it read', () => {
  it('AC-S2-F26-002-01 opens the page of the record and reads the number again', async () => {
    const { app, user } = open('/thong-bao', AN)
    await user.click((await screen.findAllByRole('button', { name: new RegExp(`^${APPROVED_TEXT}`) }))[0])
    await waitFor(() => expect(app.location()).toBe(`/ho-so-dang-ky/${APP_REJECTED}`))
    expect(of('POST', `/api/me/notices/${NOTICE_APPROVED}/open`)).toHaveLength(1)
    await waitFor(async () => expect(await menuEntry()).toHaveTextContent('2 thông báo chưa đọc'))
  })

  it('AC-S2-F26-002-01 opens "Phòng của tôi" from a notice about a room', async () => {
    const { app, user } = open('/thong-bao', AN)
    await user.click((await screen.findAllByRole('button', { name: new RegExp(`^${ROOM_TEXT}`) }))[0])
    await waitFor(() => expect(app.location()).toMatch(/^\/phong-cua-toi\//))
    expect(of('POST', `/api/me/notices/${NOTICE_ROOM}/open`)).toHaveLength(1)
  })

  it('AC-S2-F26-002-02 marks a notice as read and updates the number', async () => {
    const { user } = open('/thong-bao', AN)
    const item = await row(APPROVED_TEXT)
    await user.click(within(item).getByRole('button', { name: 'Đánh dấu đã đọc' }))
    await waitFor(() => expect(item).not.toHaveTextContent('Chưa đọc'))
    expect(of('POST', `/api/me/notices/${NOTICE_APPROVED}/read`)).toHaveLength(1)
    expect(screen.getByText('Chưa đọc: 2')).toBeInTheDocument()
    await waitFor(async () => expect(await menuEntry()).toHaveTextContent('2 thông báo chưa đọc'))
  })

  it('AC-S2-F26-002-01 opens the invoice from a notice about an invoice', async () => {
    const { app, user } = open('/thong-bao', AN)
    addPaymentsDemo()
    await user.click((await screen.findAllByRole('button', { name: new RegExp(`^${INVOICE_TEXT}`) }))[0])
    await waitFor(() => expect(app.location()).toBe(`/hoa-don/${INVOICE_OPEN}`))
    expect(of('POST', `/api/me/notices/${NOTICE_INVOICE}/open`)).toHaveLength(1)
  })

  it('AC-S2-F26-002-01 opens the invoice list from a reminder that names the invoice reference', async () => {
    const { app, user } = open('/thong-bao', AN)
    addPaymentsDemo()
    Object.assign(noticeData.notices.find((n) => n.id === NOTICE_INVOICE)!, { recordRef: 'INV-2026-12-0001' })
    await user.click((await screen.findAllByRole('button', { name: new RegExp(`^${INVOICE_TEXT}`) }))[0])
    await waitFor(() => expect(app.location()).toBe('/hoa-don'))
    expect(of('POST', `/api/me/notices/${NOTICE_INVOICE}/open`)).toHaveLength(1)
  })

  const RECORD = '5b1f6f1e-6a40-4c6f-9f0e-1d2c3b4a5968'
  const ROOM = '7c2a7b2f-7b51-4d70-8a1f-2e3d4c5b6a79'
  it.each([
    ['ADJUSTMENT', `/api/me/adjustments/${RECORD}/invoice`, { invoiceId: INVOICE_OPEN }, `/hoa-don/${INVOICE_OPEN}`],
    [
      'PAYMENT_ACTION',
      `/api/me/payment-actions/${RECORD}/invoices`,
      [
        { invoiceId: ROOM, effect: 'REVERSED' },
        { invoiceId: INVOICE_OPEN, effect: 'CREDITED' },
      ],
      `/hoa-don/${INVOICE_OPEN}`,
    ],
    ['RESIDENCY_EVENT', `/api/me/residency-events/${RECORD}/room-assignment`, { id: ROOM }, `/phong-cua-toi/${ROOM}`],
  ])('AC-S2-F26-002-01 finds the page of a notice about %s, and shows a generic result when access is refused', async (recordType, path, data, page) => {
    const { app, user } = open('/thong-bao', AN)
    addPaymentsDemo()
    Object.assign(noticeData.notices.find((n) => n.id === NOTICE_INVOICE)!, { recordType, recordRef: RECORD })
    refuse('get', path, 'NOT_FOUND', 404)
    const label = { name: new RegExp(`^${INVOICE_TEXT}`) }
    await user.click((await screen.findAllByRole('button', label))[0])
    expect(await screen.findByRole('alert')).toHaveTextContent('Bản ghi này không còn tồn tại.')
    expect(screen.queryByText(new RegExp(RECORD))).not.toBeInTheDocument()
    expect(app.location()).toBe('/thong-bao')

    server.use(http.get(path, () => HttpResponse.json({ success: true, data, message: null })))
    await user.click((await screen.findAllByRole('button', label))[0])
    await waitFor(() => expect(app.location()).toBe(page))
  })

  it.each([
    [INVOICE_TEXT, NOTICE_INVOICE, 'Điều chỉnh phí', 'ADJUSTMENT', 'ADJ-2026-12-0001'],
  ])('AC-S2-F26-002-03 keeps the student on the list for "%s" when the record has no page', async (label, id, type, recordType, recordRef) => {
    const { app, user } = open('/thong-bao', AN)
    Object.assign(noticeData.notices.find((n) => n.id === id)!, { recordType, recordRef })
    await user.click((await screen.findAllByRole('button', { name: new RegExp(`^${label}`) }))[0])
    expect(await screen.findByText(`Nội dung này chưa có trang riêng. Mã tham chiếu: ${type} ${recordRef}.`)).toBeInTheDocument()
    expect(of('POST', `/api/me/notices/${id}/open`)).toHaveLength(1)
    expect(app.location()).toBe('/thong-bao')
    await waitFor(() => expect(noticeData.notices.find((n) => n.id === id)!.read).toBe(true))
    expect(await screen.findByText('Chưa đọc: 2')).toBeInTheDocument()
  })

  it.each([
    ['open', new RegExp(`^${APPROVED_TEXT}`)],
    ['read', /^Đánh dấu đã đọc/],
  ])('AC-S2-F26-002-04 says that the notice is gone when %s answers NOT_FOUND, and reads again', async (action, name) => {
    refuse('post', `/api/me/notices/${NOTICE_APPROVED}/${action}`, 'NOT_FOUND', 404)
    const { app, user } = open('/thong-bao', AN)
    const item = await row(APPROVED_TEXT)
    const [lists, numbers] = [of('GET', '/api/me/notices').length - counts().length, counts().length]
    await user.click(within(item).getByRole('button', { name }))
    expect(await screen.findByRole('alert')).toHaveTextContent('Bản ghi này không còn tồn tại.')
    expect(app.location()).toBe('/thong-bao')
    await waitFor(() => expect(counts().length).toBeGreaterThan(numbers))
    expect(of('GET', '/api/me/notices').length - counts().length).toBeGreaterThan(lists)
  })
})

describe('US-S2-F26-003 choose business emails', () => {
  const toggle = () => screen.findByRole('switch', { name: 'Nhận email thông báo' })

  it('AC-S2-F26-003-01 sets the switch from the stored preference and explains what stays', async () => {
    noticeData.businessEmails = false
    open('/thong-bao', AN)
    const input = await toggle()
    await waitFor(() => expect(input).toBeEnabled())
    expect(input).not.toBeChecked()
    expect(screen.getByText(/Thông báo trong hệ thống luôn được giữ lại.*khôi phục mật khẩu, không bị ảnh hưởng/)).toBeInTheDocument()
    expect(of('GET', '/api/me/notification-preference')).toHaveLength(1)
  })

  it('AC-S2-F26-003-02 sends a boolean and shows the returned value with a saved message', async () => {
    const { user } = open('/thong-bao', AN)
    const input = await toggle()
    await waitFor(() => expect(input).toBeChecked())
    await user.click(input)
    expect(await screen.findByText('Đã lưu lựa chọn.')).toBeInTheDocument()
    expect(input).not.toBeChecked()
    const put = of('PUT', '/api/me/notification-preference')
    expect(put).toHaveLength(1)
    expect(JSON.parse(await put[0].body)).toEqual({ businessEmails: false })
  })

  it.each([
    ['VALIDATION_FAILED', 400, 'Thông tin chưa hợp lệ.'],
    ['FORBIDDEN', 403, 'Bạn không có quyền làm việc này.'],
    ['NETWORK_ERROR', 0, 'Không kết nối được tới hệ thống.'],
  ])('AC-S2-F26-003-03 keeps the stored value on %s', async (code, status, message) => {
    server.use(
      http.put('/api/me/notification-preference', () =>
        status ? HttpResponse.json({ success: false, data: null, error: { code, message: 'server text', details: [] } }, { status }) : HttpResponse.error(),
      ),
    )
    const { user } = open('/thong-bao', AN)
    const input = await toggle()
    await waitFor(() => expect(input).toBeEnabled())
    await user.click(input)
    expect(await screen.findByRole('alert')).toHaveTextContent(message)
    expect(input).toBeChecked()
  })

  it('AC-S2-F26-003-03 cannot be used while the preference is not loaded', async () => {
    server.use(http.get('/api/me/notification-preference', () => HttpResponse.error()))
    open('/thong-bao', AN)
    expect(await screen.findByText('Không tải được lựa chọn nhận email.')).toBeInTheDocument()
    expect(await toggle()).toBeDisabled()
  })
})
