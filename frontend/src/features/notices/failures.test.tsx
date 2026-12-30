import { screen, waitFor, within } from '@testing-library/react'
import { delay, http, HttpResponse } from 'msw'
import { afterEach, beforeEach, describe, expect, it } from 'vitest'
import { APP_REJECTED } from '../../mocks/applications'
import { accounts } from '../../mocks/fixtures'
import { addNoticesDemo, FAILURE_APPLICATION, noticeData } from '../../mocks/notices'
import { server } from '../../mocks/server'
import { inDialog, noDialog, open, refuse, rows, STAFF } from '../residency/testUtils'

const FINANCE = 'lan.vt@ktx.hust.edu.vn'
const MANAGER = 'ha.pt@ktx.hust.edu.vn'
const RETRY = `/api/notice-failures/${FAILURE_APPLICATION}/retry`

let sent: { method: string; url: URL }[] = []
const collect = ({ request }: { request: Request }) => sent.push({ method: request.method, url: new URL(request.url) })
const lists = () => sent.filter((r) => r.method === 'GET' && r.url.pathname === '/api/notice-failures').map((r) => r.url.search)
const retries = () => sent.filter((r) => r.method === 'POST' && r.url.pathname === RETRY)

beforeEach(() => {
  addNoticesDemo()
  sent = []
  server.events.on('request:start', collect)
})
afterEach(() => {
  server.events.removeListener('request:start', collect)
})

const both = () => {
  accounts.find((a) => a.me.email === STAFF)!.me.roles = ['ACCOMMODATION_STAFF', 'FINANCE_STAFF']
}

const confirm = async (user: ReturnType<typeof open>['user']) => {
  await user.click(await screen.findByRole('button', { name: 'Gửi lại' }))
  await user.click(inDialog().getByRole('button', { name: 'Gửi lại' }))
}

describe('US-S2-F26-004 see failed notice emails', () => {
  it.each([
    [STAFF, 'ACCOMMODATION', 'Hồ sơ đăng ký của bạn đã được duyệt', `Hồ sơ đăng ký ${APP_REJECTED}`, 'CONNECT'],
    [FINANCE, 'FINANCE', 'Bạn có hóa đơn mới', 'Hóa đơn INV-2026-12-0001', 'TIMEOUT'],
  ])('AC-S2-F26-004-01 lists the failures of the team of %s', async (email, team, kind, record, errorClass) => {
    open('/thu-gui-loi', email)
    expect(await screen.findByRole('heading', { level: 1, name: 'Thư gửi lỗi' })).toBeInTheDocument()
    await screen.findByRole('table')
    expect(rows()).toHaveLength(1)
    const cells = within(rows()[0])
    expect(cells.getByText(kind)).toBeInTheDocument()
    expect(cells.getByText(record.split(' ').pop()!).parentElement).toHaveTextContent(record.slice(0, record.lastIndexOf(' ')))
    expect(cells.getByText('3')).toBeInTheDocument()
    expect(cells.getByText(errorClass)).toBeInTheDocument()
    expect(rows()[0]).toHaveTextContent(/\d{2}\/\d{2}\/\d{4}/)
    expect(screen.getByRole('table')).not.toHaveTextContent('@')
    expect(lists()).toEqual([`?team=${team}&page=0&size=20`])
    expect(screen.queryByRole('group', { name: 'Nhóm phụ trách' })).not.toBeInTheDocument()
  })

  it('AC-S2-F26-004-01 says when the queue is empty', async () => {
    noticeData.failures = []
    open('/thu-gui-loi')
    expect(await screen.findByText('Không có thư nào gửi lỗi.')).toBeInTheDocument()
  })

  it('AC-S2-F26-004-02 requests the other team from page 0', async () => {
    both()
    const extra = noticeData.failures[0]
    noticeData.failures.push(...Array.from({ length: 25 }, () => ({ ...extra, id: crypto.randomUUID() })))
    const { user } = open('/thu-gui-loi')
    await user.click(await screen.findByRole('button', { name: /^Trang 2/ }))
    await waitFor(() => expect(lists()).toContain('?team=ACCOMMODATION&page=1&size=20'))
    await user.click(screen.getByRole('button', { name: 'Tài chính' }))
    expect(await screen.findByText('Bạn có hóa đơn mới')).toBeInTheDocument()
    expect(lists()[lists().length - 1]).toBe('?team=FINANCE&page=0&size=20')
  })

  it('AC-S2-F26-004-03 shows the forbidden page without a request for another role', async () => {
    open('/thu-gui-loi', MANAGER)
    expect(await screen.findByText('Bạn không có quyền xem trang này')).toBeInTheDocument()
    expect(screen.queryByRole('link', { name: 'Thư gửi lỗi' })).not.toBeInTheDocument()
    expect(lists()).toEqual([])
  })

  it.each([
    ['FORBIDDEN', 403, 'Bạn không có quyền làm việc này.'],
    ['VALIDATION_FAILED', 400, 'Thông tin chưa hợp lệ.'],
  ])('AC-S2-F26-004-03 shows the message of %s, not an empty queue', async (code, status, message) => {
    refuse('get', '/api/notice-failures', code, status)
    open('/thu-gui-loi')
    expect(await screen.findByRole('alert')).toHaveTextContent(message)
    expect(screen.queryByText('Không có thư nào gửi lỗi.')).not.toBeInTheDocument()
  })
})

describe('US-S2-F26-005 retry a failed email', () => {
  it('AC-S2-F26-005-01 sends the retry once, says the email waits and reads the queue again', async () => {
    const { user } = open('/thu-gui-loi')
    await confirm(user)
    expect(await screen.findByText('Thư đang chờ lượt gửi tiếp theo.')).toBeInTheDocument()
    await noDialog()
    expect(await screen.findByText('Không có thư nào gửi lỗi.')).toBeInTheDocument()
    expect(retries()).toHaveLength(1)
    expect(lists()).toHaveLength(2)
  })

  it.each([
    ['SENT', 'Thư này đã được gửi.'],
    ['PENDING', 'Thư đang chờ lượt gửi tiếp theo.'],
    ['SUPPRESSED', 'Thư này không được gửi vì đã bị chặn gửi email.'],
    ['FAILED', 'Thư vẫn đang ở trạng thái gửi lỗi.'],
  ])('AC-S2-F26-005-02 shows the message of status %s and reads the queue again', async (status, message) => {
    server.use(http.post(RETRY, () => HttpResponse.json({ success: true, data: { id: FAILURE_APPLICATION, status }, message: null })))
    const { user } = open('/thu-gui-loi')
    await confirm(user)
    expect(await screen.findByText(new RegExp(message))).toBeInTheDocument()
    await waitFor(() => expect(lists()).toHaveLength(2))
  })

  it.each([
    ['NOT_FOUND', 404, 'Bản ghi này không còn tồn tại.'],
    ['FORBIDDEN', 403, 'Bạn không có quyền làm việc này.'],
    ['NETWORK_ERROR', 0, 'Không kết nối được tới hệ thống.'],
  ])('AC-S2-F26-005-03 shows %s, reads the queue again and does not retry by itself', async (code, status, message) => {
    if (status) refuse('post', RETRY, code, status)
    else server.use(http.post(RETRY, () => HttpResponse.error()))
    const { user } = open('/thu-gui-loi')
    await confirm(user)
    expect(await screen.findByRole('alert')).toHaveTextContent(message)
    await noDialog()
    await waitFor(() => expect(lists()).toHaveLength(2))
    expect(retries()).toHaveLength(1)
  })

  it('AC-S2-F26-005-03 cannot be pressed again while the retry runs', async () => {
    server.use(
      http.post(RETRY, async () => {
        await delay(200)
        return HttpResponse.json({ success: true, data: { id: FAILURE_APPLICATION, status: 'PENDING' }, message: null })
      }),
    )
    const { user } = open('/thu-gui-loi')
    await confirm(user)
    const button = inDialog().getByRole('button', { name: 'Gửi lại' })
    expect(button).toBeDisabled()
    await user.click(button)
    await noDialog()
    expect(retries()).toHaveLength(1)
  })
})
