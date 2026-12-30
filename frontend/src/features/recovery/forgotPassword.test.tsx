import { screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { http, HttpResponse } from 'msw'
import { afterEach, describe, expect, it } from 'vitest'
import { COMMON_PASSWORD, DEAD_LINK_TOKEN, LINK_TOKEN, RATE_LIMITED_EMAIL } from '../../mocks/accounts'
import { server } from '../../mocks/server'
import { signInAs } from '../../mocks/state'
import { countCalls, failWith } from '../../test/helpers'
import { renderApp } from '../../test/renderApp'

afterEach(() => server.events.removeAllListeners())

const ACK = /Nếu tài khoản này dùng được chức năng này/

function bodies(path: string) {
  const sent: unknown[] = []
  server.events.on('request:start', async ({ request }) => {
    if (new URL(request.url).pathname === path) sent.push(await request.clone().json())
  })
  return sent
}

async function ask(email: string) {
  const user = userEvent.setup()
  if (email) await user.type(await screen.findByLabelText('Email'), email)
  await user.click(await screen.findByRole('button', { name: 'Gửi' }))
}

async function reset(next: string, confirm = next) {
  const user = userEvent.setup()
  const field = await screen.findByLabelText('Mật khẩu mới')
  await user.clear(field)
  await user.type(field, next)
  const again = screen.getByLabelText('Nhập lại mật khẩu mới')
  await user.clear(again)
  await user.type(again, confirm)
  await user.click(screen.getByRole('button', { name: 'Đặt lại mật khẩu' }))
}

describe('US-S2-F25-001 forgotten password', () => {
  it('AC-S2-F25-001-01 sends the email from sign-in and shows one fixed answer', async () => {
    const sent = bodies('/api/auth/password-reset-requests')
    const app = renderApp('/dang-nhap')
    await userEvent.setup().click(await screen.findByRole('link', { name: 'Quên mật khẩu?' }))
    expect(app.location()).toBe('/quen-mat-khau')
    await ask('an.nv213001@sis.hust.edu.vn')
    expect(await screen.findByText(ACK)).toBeInTheDocument()
    expect(sent).toEqual([{ email: 'an.nv213001@sis.hust.edu.vn' }])
    expect(screen.queryByText(/Liên hệ Ban quản lý ký túc xá để được cấp/)).not.toBeInTheDocument()
  })

  it.each([
    ['', 'Hãy nhập email.'],
    ['khong-phai-email', 'Email không đúng định dạng.'],
  ])('AC-S2-F25-001-02 refuses "%s" at the field and sends nothing', async (email, message) => {
    const calls = countCalls('/api/auth/password-reset-requests')
    renderApp('/quen-mat-khau')
    await ask(email)
    expect(screen.getByText(message)).toBeInTheDocument()
    expect(calls.value).toBe(0)
  })

  it('AC-S2-F25-001-02 gives an unknown email the same answer', async () => {
    renderApp('/quen-mat-khau')
    await ask('khong.co@sis.hust.edu.vn')
    expect(await screen.findByText(ACK)).toBeInTheDocument()
  })

  it('AC-S2-F25-001-02 says how long to wait after too many requests', async () => {
    renderApp('/quen-mat-khau')
    await ask(RATE_LIMITED_EMAIL)
    expect(await screen.findByText('Bạn thử quá nhiều lần. Hãy thử lại sau 42 giây.')).toBeInTheDocument()
    expect(screen.getByLabelText('Email')).toHaveValue(RATE_LIMITED_EMAIL)
  })

  it('AC-S2-F25-001-03 resets the password, drops the token from the address and signs out', async () => {
    const sent = bodies('/api/auth/password-resets')
    signInAs('an.nv213001@sis.hust.edu.vn')
    const app = renderApp(`/reset-password?token=${LINK_TOKEN}`)
    await waitFor(() => expect(app.location()).toBe('/reset-password'))
    await reset('mat-khau-moi-2026')
    expect(await screen.findByText('Đã đổi mật khẩu. Mọi thiết bị đã bị đăng xuất.')).toBeInTheDocument()
    expect(sent).toEqual([{ token: LINK_TOKEN, newPassword: 'mat-khau-moi-2026' }])
    expect(app.queryClient.getQueryData(['me'])).toBeNull()
    await userEvent.setup().click(screen.getByRole('link', { name: 'Về trang đăng nhập' }))
    expect(await screen.findByRole('button', { name: 'Đăng nhập' })).toBeInTheDocument()
  })

  it.each([['/reset-password'], [`/reset-password?token=${DEAD_LINK_TOKEN}`]])(
    'AC-S2-F25-001-04 says the link of %s can no longer be used',
    async (path) => {
      renderApp(path)
      if (path.includes('token')) await reset('mat-khau-moi-2026')
      expect(await screen.findByText(/Liên kết này không dùng được nữa/)).toBeInTheDocument()
      expect(screen.getByRole('link', { name: 'Yêu cầu liên kết mới' })).toHaveAttribute('href', '/quen-mat-khau')
    },
  )

  it('AC-S2-F25-001-04 checks length and match before sending', async () => {
    const calls = countCalls('/api/auth/password-resets')
    renderApp(`/reset-password?token=${LINK_TOKEN}`)
    await reset('ngan', 'khac')
    expect(screen.getByText('Mật khẩu phải có từ 8 đến 64 ký tự.')).toBeInTheDocument()
    expect(screen.getByText('Hai mật khẩu không giống nhau.')).toBeInTheDocument()
    expect(calls.value).toBe(0)
  })

  it.each([
    ['TOO_SHORT', 'Giá trị quá ngắn.'],
    ['TOO_LONG', 'Giá trị quá dài.'],
  ])('AC-S2-F25-001-04 shows %s of the server on the field', async (code, message) => {
    server.use(
      http.post('/api/auth/password-resets', () =>
        HttpResponse.json(
          { success: false, data: null, error: { code: 'VALIDATION_FAILED', message: 'x', details: [{ field: 'newPassword', code, message: 'x' }] } },
          { status: 400 },
        ),
      ),
    )
    renderApp(`/reset-password?token=${LINK_TOKEN}`)
    await reset('mat-khau-moi-2026')
    expect(await screen.findByText(message)).toBeInTheDocument()
  })

  it('AC-S2-F25-001-04 sends the same token again after a common password', async () => {
    const sent = bodies('/api/auth/password-resets')
    renderApp(`/reset-password?token=${LINK_TOKEN}`)
    await reset(COMMON_PASSWORD)
    expect(await screen.findByText('Mật khẩu này quá phổ biến. Hãy chọn mật khẩu khác.')).toBeInTheDocument()
    await reset('mat-khau-moi-2026')
    expect(await screen.findByText('Đã đổi mật khẩu. Mọi thiết bị đã bị đăng xuất.')).toBeInTheDocument()
    expect(sent.map((b) => (b as { token: string }).token)).toEqual([LINK_TOKEN, LINK_TOKEN])
    expect(JSON.stringify({ ...localStorage })).not.toContain(LINK_TOKEN)
    expect(sessionStorage.length).toBe(0)
  })

  it('AC-S2-F25-001-04 keeps the form after a server error', async () => {
    failWith('post', '/api/auth/password-resets', 500, 'INTERNAL_ERROR')
    renderApp(`/reset-password?token=${LINK_TOKEN}`)
    await reset('mat-khau-moi-2026')
    expect(await screen.findByText('Hệ thống đang gặp lỗi. Hãy thử lại.')).toBeInTheDocument()
    expect(screen.getByLabelText('Mật khẩu mới')).toHaveValue('mat-khau-moi-2026')
  })
})
