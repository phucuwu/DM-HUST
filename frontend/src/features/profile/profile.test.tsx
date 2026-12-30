import { QueryClient } from '@tanstack/react-query'
import type { CorrectionRequest } from '../../api/types'
import { meQueryKey } from '../auth/api'
import { addCorrection, correctionSubmission, ownRequestsKey } from './api'
import { screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { http, HttpResponse } from 'msw'
import { afterEach, describe, expect, it } from 'vitest'
import { server } from '../../mocks/server'
import { signInAs } from '../../mocks/state'
import { countCalls, failWith } from '../../test/helpers'
import { renderApp } from '../../test/renderApp'

afterEach(() => server.events.removeAllListeners())

function captureBody(method: string, path: string) {
  const box: { body?: unknown } = {}
  server.events.on('request:start', async ({ request }) => {
    if (request.method === method && new URL(request.url).pathname === path) box.body = await request.clone().json()
  })
  return box
}

describe('US-S1-F07-001 submit own profile', () => {
  it('AC-S1-F07-001-01 submits a new profile and shows "Đang chờ duyệt"', async () => {
    signInAs('minhthu.dang@gmail.com')
    renderApp('/ho-so')
    const user = userEvent.setup()
    await user.type(await screen.findByLabelText('Mã sinh viên *'), '20236001')
    await user.type(screen.getByLabelText('Họ và tên *'), 'Đặng Minh Thư')
    await user.selectOptions(screen.getByLabelText('Tình trạng học tập'), 'STUDYING')
    await user.selectOptions(screen.getByLabelText('Giới tính'), 'FEMALE')
    expect(Array.from((screen.getByLabelText('Giới tính') as HTMLSelectElement).options).map((o) => o.text)).toEqual(['Chưa chọn', 'Nam', 'Nữ', 'Khác'])
    await user.click(screen.getByRole('button', { name: 'Nộp hồ sơ' }))
    expect(await screen.findByText('Đang chờ duyệt')).toBeInTheDocument()
  })

  it('AC-S1-F07-001-02 checks required fields and lengths before sending', async () => {
    const calls = countCalls('/api/me/student-profile')
    signInAs('minhthu.dang@gmail.com')
    renderApp('/ho-so')
    const user = userEvent.setup()
    await user.click(await screen.findByRole('button', { name: 'Nộp hồ sơ' }))
    expect(screen.getAllByText('Không được để trống.')).toHaveLength(2)
    await user.type(screen.getByLabelText('Mã sinh viên *'), '2'.repeat(21))
    await user.click(screen.getByRole('button', { name: 'Nộp hồ sơ' }))
    expect(screen.getByText('Tối đa 20 ký tự.')).toBeInTheDocument()
    expect(calls.value).toBe(1) // only the GET that loaded the page
  })

  it('AC-S1-F07-001-02 shows server field errors next to their field', async () => {
    signInAs('minhthu.dang@gmail.com')
    server.use(
      http.put('/api/me/student-profile', () =>
        HttpResponse.json({ success: false, data: null, error: { code: 'VALIDATION_FAILED', message: 'x', details: [{ field: 'phone', code: 'X', message: 'x' }] } }, { status: 400 }),
      ),
    )
    renderApp('/ho-so')
    const user = userEvent.setup()
    await user.type(await screen.findByLabelText('Mã sinh viên *'), '20236001')
    await user.type(screen.getByLabelText('Họ và tên *'), 'Đặng Minh Thư')
    await user.click(screen.getByRole('button', { name: 'Nộp hồ sơ' }))
    expect(await screen.findByText('Giá trị không hợp lệ.')).toBeInTheDocument()
  })

  it('AC-S1-F07-001-03 says the Student ID is taken without naming who has it', async () => {
    signInAs('minhthu.dang@gmail.com')
    renderApp('/ho-so')
    const user = userEvent.setup()
    await user.type(await screen.findByLabelText('Mã sinh viên *'), '20225510')
    await user.type(screen.getByLabelText('Họ và tên *'), 'Đặng Minh Thư')
    await user.click(screen.getByRole('button', { name: 'Nộp hồ sơ' }))
    expect(await screen.findByText('Mã sinh viên này đã được dùng.')).toBeInTheDocument()
    expect(screen.queryByText(/Trần Thị Mai/)).not.toBeInTheDocument()
  })

  it('AC-S1-F07-001-04 shows the rejection reason, fills the form and resubmits', async () => {
    signInAs('khoa.pd226133@sis.hust.edu.vn')
    renderApp('/ho-so')
    expect(await screen.findByText('Mã sinh viên không khớp với thẻ sinh viên. Hãy kiểm tra lại.')).toBeInTheDocument()
    expect(screen.getByLabelText('Mã sinh viên *')).toHaveValue('20226133')
    const user = userEvent.setup()
    await user.clear(screen.getByLabelText('Mã sinh viên *'))
    await user.type(screen.getByLabelText('Mã sinh viên *'), '20226134')
    await user.click(screen.getByRole('button', { name: 'Nộp lại hồ sơ' }))
    expect(await screen.findByText('Đang chờ duyệt')).toBeInTheDocument()
  })
})

describe('US-S1-F07-002 approved profile', () => {
  it('AC-S1-F07-002-01 shows the approved profile read-only except the phone', async () => {
    signInAs('an.nv213001@sis.hust.edu.vn')
    renderApp('/ho-so')
    expect(await screen.findByText('Khoa học Máy tính')).toBeInTheDocument()
    expect(screen.queryByLabelText('Mã sinh viên *')).not.toBeInTheDocument()
    expect(screen.getByLabelText('Số điện thoại')).toHaveValue('0912345678')
    expect(screen.getByRole('link', { name: 'Gửi yêu cầu sửa' })).toBeInTheDocument()
    expect(screen.getByRole('link', { name: 'Xem lịch sử thay đổi' })).toBeInTheDocument()
  })

  it('AC-S1-F07-002-02 saves a new phone with every other field unchanged', async () => {
    signInAs('an.nv213001@sis.hust.edu.vn')
    const box = captureBody('PUT', '/api/me/student-profile')
    renderApp('/ho-so')
    const user = userEvent.setup()
    const phone = await screen.findByLabelText('Số điện thoại')
    await user.clear(phone)
    await user.type(phone, '0900000001')
    await user.click(screen.getByRole('button', { name: 'Lưu số điện thoại' }))
    expect(await screen.findByText('Đã lưu số điện thoại.')).toBeInTheDocument()
    expect(box.body).toMatchObject({ studentId: '20213001', fullName: 'Nguyễn Văn An', phone: '0900000001', academicProgram: 'Khoa học Máy tính' })
    expect(screen.getByText('Đã duyệt')).toBeInTheDocument()
  })
})

describe('US-S1-F07-003 correction requests', () => {
  const row = (requestId: string, submittedAt = '2026-01-01T00:00:00Z'): CorrectionRequest => ({
    requestId, submittedAt, status: 'OPEN', changes: { faculty: 'IT' }, reason: 'Change', decidedAt: null, decisionReason: null,
  })
  const page = { items: [row('b')], page: 0, size: 100, totalElements: 1, totalPages: 1 }

  it('AC-S1-F07-003-04 orders ties by ID, caps history and counts a request once', () => {
    const items = Array.from({ length: 100 }, (_, i) => row(String(i + 100)))
    const full = { ...page, items, totalElements: 100 }
    const newer = row('z', '2026-01-01T00:00:00.000001Z')
    expect(addCorrection(page, newer).items[0]).toEqual(newer)
    const updated = addCorrection(full, row('100a'))
    expect(updated.items.map((item) => item.requestId)).toEqual(['100', '100a', ...items.slice(1, 99).map((item) => item.requestId)])
    expect(updated).toMatchObject({ totalElements: 101, totalPages: 2 })
    expect(addCorrection(updated, row('100a'))).toBe(updated)
    expect(addCorrection(page, row('a', '2025-01-01T00:00:00Z')).items[0]).toEqual(row('b'))
  })

  it('AC-S1-F07-003-01 prevents a stale history read from replacing the accepted row', async () => {
    const client = new QueryClient()
    client.setQueryData(meQueryKey, { accountId: 'student' })
    client.setQueryData(ownRequestsKey, page)
    let resolve!: (data: typeof page) => void
    const pending = new Promise<typeof page>((done) => { resolve = done })
    const read = client.prefetchQuery({ queryKey: ownRequestsKey, queryFn: () => pending })
    await correctionSubmission(client).accept(row('a'))
    resolve(page)
    await read
    expect(client.getQueryData(ownRequestsKey)).toMatchObject({ items: [row('a'), row('b')] })
  })

  it('AC-S1-F07-003-01 ignores responses after logout, login or a page change', async () => {
    const client = new QueryClient()
    client.setQueryData(meQueryKey, { accountId: 'student' })
    client.setQueryData(ownRequestsKey, page)
    const submission = correctionSubmission(client)
    client.clear()
    await submission.accept(row('a'))
    expect(client.getQueryData(ownRequestsKey)).toBeUndefined()
    client.setQueryData(meQueryKey, { accountId: 'student' })
    client.setQueryData(ownRequestsKey, page)
    await submission.accept(row('a'))
    expect(client.getQueryData(ownRequestsKey)).toEqual(page)
    const next = correctionSubmission(client)
    client.setQueryData(ownRequestsKey, { ...page, page: 1 })
    await next.accept(row('a'))
    expect(client.getQueryData(ownRequestsKey)).toEqual({ ...page, page: 1 })
  })

  it('AC-S1-F07-003-01 sends only the chosen fields and lists the open request', async () => {
    signInAs('an.nv213001@sis.hust.edu.vn')
    const calls = countCalls('/api/me/student-profile/correction-requests')
    const box = captureBody('POST', '/api/me/student-profile/correction-requests')
    renderApp('/ho-so/yeu-cau-sua')
    const user = userEvent.setup()
    await user.click(await screen.findByRole('checkbox', { name: 'Ngành học' }))
    expect(screen.queryByRole('checkbox', { name: 'Mã sinh viên' })).not.toBeInTheDocument()
    expect(screen.queryByRole('checkbox', { name: 'Số điện thoại' })).not.toBeInTheDocument()
    await user.type(screen.getByRole('textbox', { name: 'Ngành học' }), 'Kỹ thuật Phần mềm')
    await user.type(screen.getByRole('textbox', { name: 'Lý do' }), 'Đã chuyển ngành từ kỳ 2.')
    await user.click(screen.getByRole('button', { name: 'Gửi yêu cầu' }))
    expect(await screen.findByText('Đang chờ xử lý')).toBeInTheDocument()
    expect(calls.value).toBe(2) // Initial GET and POST
    expect(box.body).toEqual({ changes: { academicProgram: 'Kỹ thuật Phần mềm' }, reason: 'Đã chuyển ngành từ kỳ 2.' })
  })

  it('AC-S1-F07-003-02 needs a field and a reason before sending', async () => {
    const calls = countCalls('/api/me/student-profile/correction-requests')
    signInAs('an.nv213001@sis.hust.edu.vn')
    renderApp('/ho-so/yeu-cau-sua')
    await userEvent.setup().click(await screen.findByRole('button', { name: 'Gửi yêu cầu' }))
    expect(screen.getByText('Hãy chọn ít nhất một thông tin cần sửa.')).toBeInTheDocument()
    expect(screen.getByText('Hãy nhập lý do.')).toBeInTheDocument()
    expect(calls.value).toBe(1) // the GET only
  })

  it('AC-S1-F07-003-02 keeps an overlong reason for editing and trims the retry', async () => {
    signInAs('an.nv213001@sis.hust.edu.vn')
    const box = captureBody('POST', '/api/me/student-profile/correction-requests')
    renderApp('/ho-so/yeu-cau-sua')
    const user = userEvent.setup()
    const reason = await screen.findByRole('textbox', { name: 'Lý do' })
    await user.click(reason)
    await user.paste('a'.repeat(501))
    await user.click(screen.getByRole('checkbox', { name: 'Ngành học' }))
    await user.type(screen.getByRole('textbox', { name: 'Ngành học' }), 'Tin học')
    const send = screen.getByRole('button', { name: 'Gửi yêu cầu' })
    await user.click(send)
    expect(screen.getByText('Lý do tối đa 500 ký tự.')).toBeInTheDocument()
    expect(box.body).toBeUndefined()
    expect(reason).toHaveValue('a'.repeat(501))
    await user.clear(reason)
    await user.paste(`  ${'b'.repeat(500)}  `)
    await user.click(send)
    expect(await screen.findByText('Đang chờ xử lý')).toBeInTheDocument()
    expect(box.body).toMatchObject({ reason: 'b'.repeat(500) })
  })

  it('AC-S1-F07-003-03 replaces the form when a request is open, and on 409', async () => {
    signInAs('chau.lm214502@sis.hust.edu.vn')
    const first = renderApp('/ho-so/yeu-cau-sua')
    expect(await screen.findByText('Bạn đang có một yêu cầu chờ xử lý. Mỗi lúc chỉ được có một yêu cầu.')).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Gửi yêu cầu' })).not.toBeInTheDocument()
    first.unmount()

    signInAs('an.nv213001@sis.hust.edu.vn')
    const calls = countCalls('/api/me/student-profile/correction-requests')
    failWith('post', '/api/me/student-profile/correction-requests', 409, 'CORRECTION_REQUEST_ALREADY_OPEN')
    renderApp('/ho-so/yeu-cau-sua')
    const user = userEvent.setup()
    await user.click(await screen.findByRole('checkbox', { name: 'Họ và tên' }))
    await user.type(screen.getByRole('textbox', { name: 'Họ và tên' }), 'Nguyễn Văn Ân')
    await user.type(screen.getByRole('textbox', { name: 'Lý do' }), 'Sai dấu.')
    await user.click(screen.getByRole('button', { name: 'Gửi yêu cầu' }))
    expect(await screen.findByText('Bạn đang có một yêu cầu chờ xử lý. Mỗi lúc chỉ được có một yêu cầu.')).toBeInTheDocument()
    await waitFor(() => expect(calls.value).toBe(3)) // Initial GET, conflicting POST and refresh
  })

  it('AC-S1-F07-003-04 keeps an older open request visible and expands in server order', async () => {
    signInAs('chau.lm214502@sis.hust.edu.vn')
    const items = Array.from({ length: 5 }, (_, i) => ({
      requestId: String(i),
      submittedAt: `2026-10-0${5 - i}T08:00:00Z`,
      status: i === 4 ? 'OPEN' : 'REJECTED',
      changes: { faculty: `Faculty ${i}` },
      reason: 'Transfer',
      decisionReason: i === 4 ? null : `Decision ${i}`,
    }))
    server.use(http.get('/api/me/student-profile/correction-requests', () =>
      HttpResponse.json({ success: true, data: { items, totalElements: items.length, totalPages: 1 }, message: null }),
    ))
    const user = userEvent.setup()
    renderApp('/ho-so/yeu-cau-sua')
    const toggle = await screen.findByRole('button', { name: 'Xem tất cả 5 yêu cầu', expanded: false })
    const values = () => screen.getAllByText(/^Faculty /).map((node) => node.textContent)
    expect(values()).toEqual(['Faculty 0', 'Faculty 1', 'Faculty 2', 'Faculty 4'])
    toggle.focus()
    await user.keyboard('{Enter}')
    expect(toggle).toHaveAttribute('aria-expanded', 'true')
    expect(values()).toEqual(items.map((item) => item.changes.faculty))
    expect(screen.getByText('Decision 3')).toBeInTheDocument()
    await user.click(toggle)
    expect(screen.queryByText('Decision 3')).not.toBeInTheDocument()
    expect(screen.getByText('Faculty 4')).toBeInTheDocument()
  })

  it('AC-S1-F07-003-04 lists own requests with status, values and reasons', async () => {
    signInAs('chau.lm214502@sis.hust.edu.vn')
    renderApp('/ho-so/yeu-cau-sua')
    const item = (await screen.findByText('Lê Minh Châu Anh')).closest('li')!
    expect(screen.queryByRole('button', { name: /Xem tất cả/ })).not.toBeInTheDocument()
    expect(within(item).getByText('Đang chờ xử lý')).toBeInTheDocument()
    expect(within(item).getByText('Em đã đổi tên trong giấy khai sinh, có quyết định kèm theo.')).toBeInTheDocument()
  })
})

describe('US-S1-F07-004 history', () => {
  it('AC-S1-F07-004-01 shows events newest first with role, changes and no staff name', async () => {
    signInAs('chau.lm214502@sis.hust.edu.vn')
    renderApp('/ho-so/lich-su')
    const items = await screen.findAllByRole('listitem')
    const entries = items.filter((li) => li.closest('ol'))
    expect(within(entries[0]).getByText('Ban quản lý sửa hồ sơ')).toBeInTheDocument()
    expect(within(entries[0]).getByText('Thực hiện: Quản trị hệ thống')).toBeInTheDocument()
    expect(within(entries[0]).getByText(/Cơ điện tử → Kỹ thuật Cơ điện tử/)).toBeInTheDocument()
    expect(within(entries[entries.length - 1]).getByText('Nộp hồ sơ')).toBeInTheDocument()
    expect(screen.queryByText(/Bùi Đức Long/)).not.toBeInTheDocument()
  })

  it('AC-S1-F07-004-01 names Accommodation Staff as the reviewer', async () => {
    server.use(
      http.get('/api/me/student-profile/history', () =>
        HttpResponse.json({
          success: true,
          data: { items: [{ occurredAt: '2026-12-29T10:00:00+07:00', event: 'PROFILE_APPROVED', actorRole: 'ACCOMMODATION_STAFF', changes: [], reason: null }], page: 0, size: 20, totalElements: 1, totalPages: 1 },
          message: null,
        }),
      ),
    )
    signInAs('chau.lm214502@sis.hust.edu.vn')
    renderApp('/ho-so/lich-su')
    expect(await screen.findByText('Thực hiện: Nhân viên lưu trú')).toBeInTheDocument()
  })

  it('AC-S1-F07-004-02 shows an empty message for a student with no history', async () => {
    signInAs('minhthu.dang@gmail.com')
    renderApp('/ho-so/lich-su')
    expect(await screen.findByText('Chưa có thay đổi nào.')).toBeInTheDocument()
  })

  it('AC-S1-F07-004-03 clears the home notice after the history is opened from it', async () => {
    signInAs('chau.lm214502@sis.hust.edu.vn')
    const app = renderApp('/')
    const user = userEvent.setup()
    await screen.findByText(/Ban quản lý đã cập nhật hồ sơ của bạn/)
    await user.click(screen.getByRole('link', { name: 'Xem lịch sử thay đổi' }))
    await screen.findByText('Ban quản lý sửa hồ sơ')
    await user.click(screen.getAllByRole('link', { name: 'Trang chủ' })[0])
    await waitFor(() => expect(app.location()).toBe('/'))
    await screen.findByText('Chưa được xếp phòng')
    await waitFor(() => expect(screen.queryByText(/Ban quản lý đã cập nhật hồ sơ của bạn/)).not.toBeInTheDocument())
  })
})
