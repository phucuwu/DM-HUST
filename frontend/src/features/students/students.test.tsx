import { screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { http, HttpResponse } from 'msw'
import { afterEach, describe, expect, it } from 'vitest'
import { students } from '../../mocks/profiles'
import { server } from '../../mocks/server'
import { signInAs } from '../../mocks/state'
import { failWith } from '../../test/helpers'
import { renderApp } from '../../test/renderApp'

afterEach(() => server.events.removeAllListeners())

const AN = 'a1f0c2d4-0001-4000-8000-000000000001'
const CHAU = 'a1f0c2d4-0005-4000-8000-000000000005'
const MAI = 'a1f0c2d4-0003-4000-8000-000000000003'
const KHOA = 'a1f0c2d4-0004-4000-8000-000000000004'

const rows = () => within(screen.getByRole('table')).getAllByRole('row').slice(1)
const dialog = () => screen.getAllByRole('dialog').find((d) => d.hasAttribute('aria-labelledby'))!

function lastRequest(path: string, method: 'GET' | 'PATCH') {
  const box: { url?: URL; body?: unknown } = {}
  server.events.on('request:start', async ({ request }) => {
    const url = new URL(request.url)
    if (url.pathname === path && request.method === method) {
      box.url = url
      if (request.method !== 'GET') box.body = await request.clone().json().catch(() => null)
    }
  })
  return box
}

describe('US-S1-F08-001 search', () => {
  it('AC-S1-F08-001-01 searches by name with filters and shows the full columns', async () => {
    const box = lastRequest('/api/students', 'GET')
    signInAs('ha.pt@ktx.hust.edu.vn')
    renderApp('/sinh-vien')
    await waitFor(() => expect(rows()).toHaveLength(4))
    expect(screen.getByRole('columnheader', { name: 'Trạng thái hồ sơ' })).toBeInTheDocument()
    const user = userEvent.setup()
    await user.type(screen.getByLabelText('Từ khóa'), 'nguyen van an')
    await user.click(screen.getByRole('button', { name: 'Tìm' }))
    await waitFor(() => expect(rows()).toHaveLength(1))
    expect(within(rows()[0]).getByText('Nguyễn Văn An')).toBeInTheDocument()
    await user.selectOptions(screen.getByLabelText('Giới tính'), 'MALE')
    await waitFor(() => expect(box.url?.searchParams.get('gender')).toBe('MALE'))
    expect(box.url?.searchParams.get('name')).toBe('nguyen van an')
  })

  it('AC-S1-F08-001-01 keeps a draft out of filter requests until Enter and clears unsent edits', async () => {
    const box = lastRequest('/api/students', 'GET')
    signInAs('ha.pt@ktx.hust.edu.vn')
    renderApp('/sinh-vien?name=nguyen')
    const user = userEvent.setup()
    const input = await screen.findByLabelText('Từ khóa')
    expect(input).toHaveValue('nguyen')
    await user.type(input, ' van an  ')
    await user.selectOptions(screen.getByLabelText('Giới tính'), 'MALE')
    await waitFor(() => expect(box.url?.searchParams.get('gender')).toBe('MALE'))
    expect(box.url?.searchParams.get('name')).toBe('nguyen')
    expect(input).toHaveValue('nguyen van an  ')
    await user.type(input, '{Enter}')
    await waitFor(() => expect(box.url?.searchParams.get('name')).toBe('nguyen van an'))
    await user.type(input, ' draft')
    await user.click(screen.getByRole('button', { name: 'Xóa bộ lọc' }))
    expect(input).toHaveValue('')
    await waitFor(() => expect(rows()).toHaveLength(4))
  })

  it('AC-S1-F08-001-02 gives Finance only Student ID, name and email', async () => {
    signInAs('lan.vt@ktx.hust.edu.vn')
    renderApp('/sinh-vien')
    await waitFor(() => expect(rows()).toHaveLength(2))
    expect(screen.queryByLabelText('Giới tính')).not.toBeInTheDocument()
    expect(screen.queryByLabelText('Trạng thái tài khoản')).not.toBeInTheDocument()
    expect(screen.getAllByRole('columnheader').map((h) => h.textContent)).toEqual(['Mã sinh viên', 'Họ tên', 'Email'])
  })

  it('AC-S1-F08-001-03 shows an empty message with a way to clear', async () => {
    signInAs('ha.pt@ktx.hust.edu.vn')
    renderApp('/sinh-vien?name=khong%20ai')
    expect(await screen.findByText('Không tìm thấy sinh viên nào.')).toBeInTheDocument()
    await userEvent.setup().click(screen.getAllByRole('button', { name: 'Xóa bộ lọc' }).slice(-1)[0])
    expect(screen.getByLabelText('Từ khóa')).toHaveValue('')
    await waitFor(() => expect(rows()).toHaveLength(4))
  })

  it('AC-S1-F08-001-04 shows archived students only with the account-status filter', async () => {
    students.get(CHAU)!.accountStatus = 'INACTIVE'
    signInAs('long.bd@ktx.hust.edu.vn')
    renderApp('/sinh-vien')
    await waitFor(() => expect(rows()).toHaveLength(3))
    expect(screen.queryByText('Lê Minh Châu')).not.toBeInTheDocument()
    await userEvent.setup().selectOptions(screen.getByLabelText('Trạng thái tài khoản'), 'INACTIVE')
    expect(await screen.findByText('Lê Minh Châu')).toBeInTheDocument()
  })

  it('AC-S1-F08-001-05 is closed to students', async () => {
    signInAs('an.nv213001@sis.hust.edu.vn')
    renderApp('/sinh-vien')
    expect(await screen.findByText('Bạn không có quyền xem trang này')).toBeInTheDocument()
    expect(screen.queryByRole('link', { name: 'Sinh viên' })).not.toBeInTheDocument()
  })
})

describe('US-S1-F08-002 profile page', () => {
  it('AC-S1-F08-002-01 shows only the fields the role receives', async () => {
    signInAs('lan.vt@ktx.hust.edu.vn')
    const first = renderApp(`/sinh-vien/${AN}`)
    expect(await screen.findByText('20213001')).toBeInTheDocument()
    expect(screen.queryByText('Số điện thoại')).not.toBeInTheDocument()
    expect(screen.queryByText('Khoa / Viện')).not.toBeInTheDocument()
    first.unmount()

    signInAs('ha.pt@ktx.hust.edu.vn')
    renderApp(`/sinh-vien/${KHOA}`)
    const program = (await screen.findByText('Ngành học')).parentElement!
    expect(within(program).getByText('Chưa cập nhật')).toBeInTheDocument()
    expect(screen.getByText('Trạng thái hồ sơ')).toBeInTheDocument()
  })

  it('AC-S1-F08-002-02 says not found for a profile the role may not see', async () => {
    signInAs('huy.dq@ktx.hust.edu.vn')
    renderApp(`/sinh-vien/${MAI}`)
    expect(await screen.findByText('Không tìm thấy sinh viên')).toBeInTheDocument()
  })
})

async function confirmWithReason(user: ReturnType<typeof userEvent.setup>, button: string) {
  await user.type(within(dialog()).getByLabelText('Lý do'), 'Theo yêu cầu')
  await user.click(within(dialog()).getByRole('button', { name: button }))
}

async function openAsAdmin(id = AN) {
  signInAs('long.bd@ktx.hust.edu.vn')
  renderApp(`/sinh-vien/${id}`)
  await screen.findByText('Trạng thái tài khoản')
  return userEvent.setup()
}

describe('US-S1-F08-003 correction', () => {
  it('AC-S1-F08-003-01 sends only changed fields with the version', async () => {
    const box = lastRequest(`/api/students/${AN}`, 'PATCH')
    const user = await openAsAdmin()
    await user.click(screen.getByRole('button', { name: 'Sửa hồ sơ' }))
    expect(screen.getByLabelText('Mã sinh viên')).toBeDisabled()
    expect(screen.getByLabelText('Số điện thoại')).toBeDisabled()
    const faculty = screen.getByLabelText('Khoa / Viện')
    await user.clear(faculty)
    await user.type(faculty, 'Trường Toán – Tin')
    await user.click(screen.getByRole('button', { name: 'Lưu thay đổi' }))
    expect(await screen.findByText('Đã lưu thay đổi.')).toBeInTheDocument()
    expect(box.body).toEqual({ version: 1, faculty: 'Trường Toán – Tin' })
    expect(screen.getByText('Trường Toán – Tin')).toBeInTheDocument()
  })

  it('AC-S1-F08-003-02 says the email is used by another account', async () => {
    const user = await openAsAdmin()
    await user.click(screen.getByRole('button', { name: 'Sửa hồ sơ' }))
    const email = screen.getByLabelText('Email *')
    await user.clear(email)
    await user.type(email, 'ha.pt@ktx.hust.edu.vn')
    await user.click(screen.getByRole('button', { name: 'Lưu thay đổi' }))
    expect(await screen.findByText('Email này đang được tài khoản khác dùng.')).toBeInTheDocument()
  })

  it('AC-S1-F08-003-03 reloads on a version conflict', async () => {
    server.use(
      http.patch(`/api/students/${AN}`, () =>
        HttpResponse.json({ success: false, data: null, error: { code: 'PROFILE_VERSION_CONFLICT', message: 'x' } }, { status: 409 }),
      ),
    )
    const user = await openAsAdmin()
    await user.click(screen.getByRole('button', { name: 'Sửa hồ sơ' }))
    await user.type(screen.getByLabelText('Ngành học'), ' (CLC)')
    await user.click(screen.getByRole('button', { name: 'Lưu thay đổi' }))
    expect(await screen.findByText('Hồ sơ vừa được người khác thay đổi. Trang đã được tải lại, hãy sửa lại.')).toBeInTheDocument()
  })

  it('AC-S1-F08-003-04 offers no edit for a profile that is not approved or to other roles', async () => {
    await openAsAdmin(MAI)
    expect(screen.queryByRole('button', { name: 'Sửa hồ sơ' })).not.toBeInTheDocument()
  })
})

describe('US-S1-F08-004 archive and reactivate', () => {
  it('AC-S1-F08-004-01 archives after confirmation', async () => {
    const user = await openAsAdmin()
    await user.click(screen.getByRole('button', { name: 'Lưu trữ' }))
    await confirmWithReason(user, 'Lưu trữ')
    expect(await screen.findByText('Đã lưu trữ tài khoản.')).toBeInTheDocument()
    expect(screen.getAllByText('Đã lưu trữ').length).toBeGreaterThan(0)
  })

  it('AC-S1-F08-004-01 says when the account was already archived', async () => {
    server.use(
      http.post(`/api/accounts/${AN}/deactivate`, () =>
        HttpResponse.json({ success: true, data: { accountId: AN, accountStatus: 'INACTIVE', changed: false }, message: null }),
      ),
    )
    const user = await openAsAdmin()
    await user.click(screen.getByRole('button', { name: 'Lưu trữ' }))
    await confirmWithReason(user, 'Lưu trữ')
    expect(await screen.findByText('Tài khoản đã được lưu trữ từ trước.')).toBeInTheDocument()
  })

  it('AC-S1-F08-004-02 reactivates an archived account', async () => {
    students.get(AN)!.accountStatus = 'INACTIVE'
    const user = await openAsAdmin()
    await user.click(screen.getByRole('button', { name: 'Kích hoạt lại' }))
    await confirmWithReason(user, 'Kích hoạt lại')
    expect(await screen.findByText('Đã kích hoạt lại tài khoản.')).toBeInTheDocument()
  })

  it('AC-S1-F08-004-03 offers no account action to other staff roles', async () => {
    signInAs('ha.pt@ktx.hust.edu.vn')
    renderApp(`/sinh-vien/${AN}`)
    await screen.findByText('Trạng thái tài khoản')
    for (const name of ['Sửa hồ sơ', 'Lưu trữ', 'Kích hoạt lại', 'Đặt lại mật khẩu']) {
      expect(screen.queryByRole('button', { name })).not.toBeInTheDocument()
    }
  })
})

describe('US-S1-F08-005 password reset', () => {
  it('AC-S1-F08-005-01 shows the temporary password once and keeps it nowhere else', async () => {
    const user = await openAsAdmin()
    await user.click(screen.getByRole('button', { name: 'Đặt lại mật khẩu' }))
    await confirmWithReason(user, 'Đặt lại mật khẩu')
    expect(await screen.findByText('Tm7#kQ2v9Lx4Pz8w')).toBeInTheDocument()
    expect(screen.getByText(/chỉ hiện một lần/)).toBeInTheDocument()
    await user.click(screen.getByRole('button', { name: 'Đóng' }))
    expect(screen.queryByText('Tm7#kQ2v9Lx4Pz8w')).not.toBeInTheDocument()
    expect(JSON.stringify({ ...localStorage })).not.toContain('Tm7#')
    expect(sessionStorage.length).toBe(0)
    expect(window.location.href).not.toContain('Tm7')
  })

  it('AC-S1-F08-005-02 explains that an administrator cannot reset their own password', async () => {
    failWith('post', `/api/accounts/${AN}/password-reset`, 403, 'FORBIDDEN')
    const user = await openAsAdmin()
    await user.click(screen.getByRole('button', { name: 'Đặt lại mật khẩu' }))
    await confirmWithReason(user, 'Đặt lại mật khẩu')
    expect(await screen.findByText('Quản trị viên không tự đặt lại mật khẩu của mình. Hãy dùng chức năng đổi mật khẩu.')).toBeInTheDocument()
  })
})

describe('US-S2-F25-008 account actions with a reason', () => {
  it('AC-S2-F25-008-02 asks for a reason and sends it with archive, reactivate and reset', async () => {
    const sent: unknown[] = []
    server.events.on('request:start', async ({ request }) => {
      if (new URL(request.url).pathname.startsWith(`/api/accounts/${AN}/`)) sent.push(await request.clone().json())
    })
    const user = await openAsAdmin()

    await user.click(screen.getByRole('button', { name: 'Lưu trữ' }))
    await user.click(within(dialog()).getByRole('button', { name: 'Lưu trữ' }))
    expect(within(dialog()).getByText('Hãy nhập lý do.')).toBeInTheDocument()
    expect(sent).toHaveLength(0)
    await confirmWithReason(user, 'Lưu trữ')
    expect(await screen.findByText('Đã lưu trữ tài khoản.')).toBeInTheDocument()

    await user.click(screen.getByRole('button', { name: 'Kích hoạt lại' }))
    await confirmWithReason(user, 'Kích hoạt lại')
    expect(await screen.findByText('Đã kích hoạt lại tài khoản.')).toBeInTheDocument()

    await user.click(screen.getByRole('button', { name: 'Đặt lại mật khẩu' }))
    await confirmWithReason(user, 'Đặt lại mật khẩu')
    expect(await screen.findByText('Tm7#kQ2v9Lx4Pz8w')).toBeInTheDocument()
    expect(screen.getByText(/đã được gửi qua email/)).toBeInTheDocument()
    expect(screen.getByText(/Hết hạn lúc .*01\/01\/2027/)).toBeInTheDocument()
    expect(sent).toEqual([{ reason: 'Theo yêu cầu' }, { reason: 'Theo yêu cầu' }, { reason: 'Theo yêu cầu' }])
  })
})

describe('US-S2-F25-008 refusals on the student page', () => {
  it('AC-S2-F25-008-03 shows the refusal and reads the account again', async () => {
    failWith('post', `/api/accounts/${AN}/deactivate`, 409, 'LAST_ADMINISTRATOR')
    let reads = 0
    server.events.on('request:start', ({ request }) => {
      if (new URL(request.url).pathname === `/api/students/${AN}`) reads += 1
    })
    const user = await openAsAdmin()
    await user.click(screen.getByRole('button', { name: 'Lưu trữ' }))
    await confirmWithReason(user, 'Lưu trữ')
    expect(await screen.findByText('Phải còn ít nhất một quản trị viên đang hoạt động.')).toBeInTheDocument()
    await waitFor(() => expect(reads).toBe(2))
  })
})
