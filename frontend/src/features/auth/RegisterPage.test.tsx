import { screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { http, HttpResponse } from 'msw'
import { afterEach, describe, expect, it } from 'vitest'
import { server } from '../../mocks/server'
import { mockState } from '../../mocks/state'
import { countCalls, failWith } from '../../test/helpers'
import { renderApp } from '../../test/renderApp'

afterEach(() => server.events.removeAllListeners())

async function fill(email: string, password: string, confirm = password) {
  const app = renderApp('/dang-ky')
  const user = userEvent.setup()
  if (email) await user.type(await screen.findByLabelText('Email'), email)
  else await screen.findByLabelText('Email')
  if (password) await user.type(screen.getByLabelText('Mật khẩu'), password)
  if (confirm) await user.type(screen.getByLabelText('Nhập lại mật khẩu'), confirm)
  await user.click(screen.getByRole('button', { name: 'Tạo tài khoản' }))
  return app
}

describe('US-S1-F06-001 register', () => {
  it('AC-S1-F06-001-01 creates the account and opens sign-in with the email and a notice, signed out', async () => {
    const app = await fill('tuan.lm@gmail.com', 'phong-ktx-2026')
    await waitFor(() => expect(app.location()).toBe('/dang-nhap'))
    expect(screen.getByText('Đã tạo tài khoản. Hãy đăng nhập.')).toBeInTheDocument()
    expect(screen.getByLabelText('Email')).toHaveValue('tuan.lm@gmail.com')
    expect(mockState.session).toBeNull()
  })

  it.each([
    ['', 'phong-ktx-2026', 'phong-ktx-2026', 'Hãy nhập email.'],
    ['tuan.lm@', 'phong-ktx-2026', 'phong-ktx-2026', 'Email không đúng định dạng.'],
    ['tuan.lm@gmail.com', 'ngan', 'ngan', 'Mật khẩu phải có từ 8 đến 64 ký tự.'],
    ['tuan.lm@gmail.com', 'phong-ktx-2026', 'phong-ktx-2025', 'Hai mật khẩu không giống nhau.'],
  ])('AC-S1-F06-001-02 shows the field error and sends nothing (%s)', async (email, password, confirm, message) => {
    const calls = countCalls('/api/auth/register')
    await fill(email, password, confirm)
    expect(await screen.findByText(message)).toBeInTheDocument()
    expect(calls.value).toBe(0)
  })

  it('AC-S1-F06-001-02 rejects a password over 64 characters', async () => {
    const calls = countCalls('/api/auth/register')
    renderApp('/dang-ky')
    const user = userEvent.setup()
    await user.type(await screen.findByLabelText('Email'), 'tuan.lm@gmail.com')
    const long = 'a'.repeat(65)
    const input = screen.getByLabelText('Mật khẩu')
    input.removeAttribute('maxlength')
    await user.type(input, long)
    await user.type(screen.getByLabelText('Nhập lại mật khẩu'), 'a')
    await user.click(screen.getByRole('button', { name: 'Tạo tài khoản' }))
    expect(await screen.findByText('Mật khẩu phải có từ 8 đến 64 ký tự.')).toBeInTheDocument()
    expect(calls.value).toBe(0)
  })

  it('AC-S1-F06-001-03 shows EMAIL_ALREADY_USED on the email field', async () => {
    await fill('an.nv213001@sis.hust.edu.vn', 'phong-ktx-2026')
    expect(await screen.findByText('Email này đã được dùng.')).toBeInTheDocument()
  })

  it('AC-S1-F06-001-03 shows VALIDATION_FAILED details next to their fields', async () => {
    server.use(
      http.post('/api/auth/register', () =>
        HttpResponse.json(
          { success: false, data: null, error: { code: 'VALIDATION_FAILED', message: 'x', details: [{ field: 'password', code: 'COMMON', message: 'x' }] } },
          { status: 400 },
        ),
      ),
    )
    await fill('tuan.lm@gmail.com', 'password123')
    expect(await screen.findByText(/Mật khẩu này không dùng được/)).toBeInTheDocument()
  })

  it('AC-S1-F06-001-04 says when to try again on RATE_LIMITED', async () => {
    failWith('post', '/api/auth/register', 429, 'RATE_LIMITED', { 'Retry-After': '600' })
    await fill('tuan.lm@gmail.com', 'phong-ktx-2026')
    expect(await screen.findByText('Bạn thử quá nhiều lần. Hãy thử lại sau khoảng 10 phút.')).toBeInTheDocument()
  })

  it('AC-S1-F06-001-05 asks for email and passwords only and sends only email and password', async () => {
    let body: unknown
    server.events.on('request:start', async ({ request }) => {
      if (new URL(request.url).pathname === '/api/auth/register') body = await request.clone().json()
    })
    renderApp('/dang-ky')
    const user = userEvent.setup()
    await user.type(await screen.findByLabelText('Email'), 'tuan.lm@gmail.com')
    expect(document.querySelectorAll('input')).toHaveLength(3)
    await user.type(screen.getByLabelText('Mật khẩu'), 'phong-ktx-2026')
    await user.type(screen.getByLabelText('Nhập lại mật khẩu'), 'phong-ktx-2026')
    await user.click(screen.getByRole('button', { name: 'Tạo tài khoản' }))
    await waitFor(() => expect(body).toEqual({ email: 'tuan.lm@gmail.com', password: 'phong-ktx-2026' }))
  })
})
