import { screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { describe, expect, it } from 'vitest'
import { http, HttpResponse } from 'msw'
import { accounts, MOCK_PASSWORD } from '../../mocks/fixtures'
import { server } from '../../mocks/server'
import { signInAs } from '../../mocks/state'
import { renderApp } from '../../test/renderApp'

async function change(current: string, next: string, confirm = next) {
  const user = userEvent.setup()
  await user.type(await screen.findByLabelText('Mật khẩu hiện tại'), current)
  await user.type(screen.getByLabelText('Mật khẩu mới'), next)
  await user.type(screen.getByLabelText('Nhập lại mật khẩu mới'), confirm)
  await user.click(screen.getByRole('button', { name: 'Đổi mật khẩu' }))
}

describe('US-S1-F06-003 change password', () => {
  it('AC-S1-F06-003-01 changes the password and stays signed in', async () => {
    signInAs('ha.pt@ktx.hust.edu.vn')
    const app = renderApp('/doi-mat-khau')
    await change(MOCK_PASSWORD, 'mat-khau-moi-2026')
    expect(await screen.findByText('Đã đổi mật khẩu. Các thiết bị khác đã bị đăng xuất.')).toBeInTheDocument()
    expect(app.location()).toBe('/doi-mat-khau')
  })

  it('AC-S1-F06-003-02 shows a wrong current password on its field', async () => {
    signInAs('ha.pt@ktx.hust.edu.vn')
    renderApp('/doi-mat-khau')
    await change('sai-mat-khau', 'mat-khau-moi-2026')
    expect(await screen.findByText('Mật khẩu hiện tại không đúng.')).toBeInTheDocument()
  })

  it('AC-S1-F06-003-02 shows a rejected new password and checks length before sending', async () => {
    signInAs('ha.pt@ktx.hust.edu.vn')
    renderApp('/doi-mat-khau')
    await change(MOCK_PASSWORD, 'ngan')
    expect(await screen.findByText('Mật khẩu phải có từ 8 đến 64 ký tự.')).toBeInTheDocument()
  })

  it('AC-S1-F06-003-03 keeps a temporary password on this page until it is changed, then goes home', async () => {
    signInAs('binh.nt@ktx.hust.edu.vn')
    const app = renderApp('/')
    await waitFor(() => expect(app.location()).toBe('/doi-mat-khau'))
    expect(screen.getByText('Bạn đang dùng mật khẩu tạm. Hãy đổi mật khẩu trước khi tiếp tục.')).toBeInTheDocument()
    await change(MOCK_PASSWORD, 'mat-khau-moi-2026')
    await waitFor(() => expect(app.location()).toBe('/'))
  })

  it('AC-S1-F06-003-03 after a reload, when GET /api/me answers 403, shows change password and sign out only', async () => {
    signInAs('binh.nt@ktx.hust.edu.vn')
    const app = renderApp('/sinh-vien')
    await waitFor(() => expect(app.location()).toBe('/doi-mat-khau'))
    expect(screen.getByText('Bạn đang dùng mật khẩu tạm. Hãy đổi mật khẩu trước khi tiếp tục.')).toBeInTheDocument()
    expect(screen.queryByRole('navigation', { name: 'Điều hướng chính' })).not.toBeInTheDocument()
    await userEvent.setup().click(screen.getByRole('button', { name: 'Đăng xuất' }))
    await waitFor(() => expect(app.location()).toBe('/dang-nhap'))
  })

  it('AC-S1-F06-003-03 goes to change password on 403 PASSWORD_CHANGE_REQUIRED', async () => {
    signInAs('huy.dq@ktx.hust.edu.vn')
    const huy = accounts.find((a) => a.me.email === 'huy.dq@ktx.hust.edu.vn')!
    server.use(
      http.get('/api/student-profiles', () => {
        huy.me.mustChangePassword = true
        return HttpResponse.json({ success: false, data: null, error: { code: 'PASSWORD_CHANGE_REQUIRED', message: 'x' } }, { status: 403 })
      }),
    )
    const app = renderApp('/')
    await waitFor(() => expect(app.location()).toBe('/doi-mat-khau'))
    huy.me.mustChangePassword = false
  })
})
