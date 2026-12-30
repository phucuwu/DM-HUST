import { screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, describe, expect, it } from 'vitest'
import { server } from '../../mocks/server'
import { signInAs } from '../../mocks/state'
import { failWith } from '../../test/helpers'
import { renderApp } from '../../test/renderApp'

afterEach(() => server.events.removeAllListeners())

function captureBody(path: RegExp) {
  const box: { body?: unknown } = {}
  server.events.on('request:start', async ({ request }) => {
    if (request.method === 'POST' && path.test(new URL(request.url).pathname)) box.body = await request.clone().json().catch(() => null)
  })
  return box
}

async function openPending() {
  signInAs('huy.dq@ktx.hust.edu.vn')
  renderApp('/duyet-ho-so')
  const user = userEvent.setup()
  await user.click(await screen.findByRole('button', { name: /Trần Thị Mai/ }))
  return user
}

// The mobile menu is also a dialog; the confirm dialog is the one with aria-modal and a title.
const dialog = () => screen.getAllByRole('dialog').find((d) => d.hasAttribute('aria-labelledby'))!

describe('US-S1-F07-005 Accommodation Staff review', () => {
  it('AC-S1-F07-005-01 lists pending profiles and opens one with every field', async () => {
    await openPending()
    expect(screen.getByText('Quản trị Kinh doanh')).toBeInTheDocument()
    expect(screen.getByText('0934567890')).toBeInTheDocument()
    expect(screen.getAllByRole('link', { name: 'Duyệt hồ sơ' }).length).toBeGreaterThan(0)
  })

  it.each(['long.bd@ktx.hust.edu.vn', 'ha.pt@ktx.hust.edu.vn'])('AC-S1-F07-005-01 is closed to other roles: %s', async (email) => {
    signInAs(email)
    renderApp('/duyet-ho-so')
    expect(await screen.findByText('Bạn không có quyền xem trang này')).toBeInTheDocument()
    expect(screen.queryByRole('link', { name: 'Duyệt hồ sơ' })).not.toBeInTheDocument()
  })

  it('AC-S1-F07-005-02 approves with the version and removes it from the list', async () => {
    const box = captureBody(/approve$/)
    const user = await openPending()
    await user.click(screen.getByRole('button', { name: 'Duyệt' }))
    await user.click(within(dialog()).getByRole('button', { name: 'Duyệt' }))
    expect(await screen.findByText('Đã duyệt hồ sơ.')).toBeInTheDocument()
    expect(await screen.findByText('Không có hồ sơ nào chờ duyệt.')).toBeInTheDocument()
    expect(box.body).toEqual({ version: 1 })
  })

  it('AC-S1-F07-005-03 needs a reason to reject', async () => {
    const box = captureBody(/reject$/)
    const user = await openPending()
    await user.click(screen.getByRole('button', { name: 'Từ chối' }))
    await user.click(within(dialog()).getByRole('button', { name: 'Từ chối' }))
    expect(within(dialog()).getByText('Hãy nhập lý do.')).toBeInTheDocument()
    await user.type(within(dialog()).getByRole('textbox', { name: 'Lý do' }), 'Ảnh thẻ không rõ.')
    await user.click(within(dialog()).getByRole('button', { name: 'Từ chối' }))
    expect(await screen.findByText('Đã từ chối hồ sơ.')).toBeInTheDocument()
    expect(box.body).toEqual({ version: 1, reason: 'Ảnh thẻ không rõ.' })
  })

  it('AC-S1-F07-005-04 reports a changed or decided profile and reloads', async () => {
    failWith('post', '/api/student-profiles/:accountId/approve', 409, 'PROFILE_VERSION_CONFLICT')
    const user = await openPending()
    await user.click(screen.getByRole('button', { name: 'Duyệt' }))
    await user.click(within(dialog()).getByRole('button', { name: 'Duyệt' }))
    expect(await screen.findByText('Hồ sơ vừa được thay đổi hoặc đã được xử lý. Danh sách đã được tải lại.')).toBeInTheDocument()
  })
})

async function openCorrections() {
  signInAs('long.bd@ktx.hust.edu.vn')
  renderApp('/yeu-cau-sua-ho-so')
  await screen.findByText('Lê Minh Châu Anh')
  return userEvent.setup()
}

describe('US-S1-F07-006 System Administrator correction queue', () => {
  it('AC-S1-F07-006-01 lists open requests with student, changes and reason', async () => {
    await openCorrections()
    expect(screen.getByText(/20214502/)).toBeInTheDocument()
    expect(screen.getByText('Em đã đổi tên trong giấy khai sinh, có quyết định kèm theo.')).toBeInTheDocument()
  })

  it('AC-S1-F07-006-01 is closed to other roles', async () => {
    signInAs('ha.pt@ktx.hust.edu.vn')
    renderApp('/yeu-cau-sua-ho-so')
    expect(await screen.findByText('Bạn không có quyền xem trang này')).toBeInTheDocument()
  })

  it('AC-S1-F07-006-02 approves a request', async () => {
    const user = await openCorrections()
    await user.click(screen.getByRole('button', { name: 'Chấp nhận' }))
    await user.click(within(dialog()).getByRole('button', { name: 'Chấp nhận' }))
    expect(await screen.findByText('Đã chấp nhận và cập nhật hồ sơ.')).toBeInTheDocument()
    expect(await screen.findByText('Không có yêu cầu nào chờ xử lý.')).toBeInTheDocument()
  })

  it('AC-S1-F07-006-02 keeps the request open when the email is used', async () => {
    failWith('post', '/api/correction-requests/:requestId/approve', 409, 'EMAIL_ALREADY_USED')
    const user = await openCorrections()
    await user.click(screen.getByRole('button', { name: 'Chấp nhận' }))
    await user.click(within(dialog()).getByRole('button', { name: 'Chấp nhận' }))
    expect(await screen.findByText('Email đề nghị đang được tài khoản khác dùng. Yêu cầu vẫn chờ xử lý.')).toBeInTheDocument()
    expect(screen.getByText('Lê Minh Châu Anh')).toBeInTheDocument()
  })

  it('AC-S1-F07-006-03 needs a reason to reject', async () => {
    const user = await openCorrections()
    await user.click(screen.getByRole('button', { name: 'Từ chối' }))
    await user.click(within(dialog()).getByRole('button', { name: 'Từ chối' }))
    expect(within(dialog()).getByText('Hãy nhập lý do.')).toBeInTheDocument()
    await user.type(within(dialog()).getByRole('textbox', { name: 'Lý do' }), 'Chưa có quyết định đổi tên.')
    await user.click(within(dialog()).getByRole('button', { name: 'Từ chối' }))
    expect(await screen.findByText('Đã từ chối yêu cầu.')).toBeInTheDocument()
  })

  it('AC-S1-F07-006-04 reports a request already decided', async () => {
    failWith('post', '/api/correction-requests/:requestId/reject', 409, 'CORRECTION_REQUEST_STATE_CONFLICT')
    const user = await openCorrections()
    await user.click(screen.getByRole('button', { name: 'Từ chối' }))
    await user.type(within(dialog()).getByRole('textbox', { name: 'Lý do' }), 'x')
    await user.click(within(dialog()).getByRole('button', { name: 'Từ chối' }))
    expect(await screen.findByText('Yêu cầu này đã được xử lý. Danh sách đã được tải lại.')).toBeInTheDocument()
  })
})
