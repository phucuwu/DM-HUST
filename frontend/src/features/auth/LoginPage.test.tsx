import { screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { http, HttpResponse } from 'msw'
import { afterEach, describe, expect, it } from 'vitest'
import { MOCK_PASSWORD } from '../../mocks/fixtures'
import { server } from '../../mocks/server'
import { countCalls, failWith } from '../../test/helpers'
import { renderApp } from '../../test/renderApp'

afterEach(() => server.events.removeAllListeners())

async function signIn(email: string, password = MOCK_PASSWORD, path = '/dang-nhap') {
  const app = renderApp(path)
  const user = userEvent.setup()
  await user.type(await screen.findByLabelText('Email'), email)
  await user.type(screen.getByLabelText('Mật khẩu'), password)
  await user.click(screen.getByRole('button', { name: 'Đăng nhập' }))
  return { app, user }
}

describe('US-S1-F06-002 sign in', () => {
  it('AC-S1-F06-002-02 sends an approved student to the home', async () => {
    const { app } = await signIn('an.nv213001@sis.hust.edu.vn')
    await waitFor(() => expect(app.location()).toBe('/'))
  })

  it('AC-S1-F06-002-02 sends a student without an approved profile to the profile page', async () => {
    const { app } = await signIn('mai.tt225510@sis.hust.edu.vn', MOCK_PASSWORD, '/dang-nhap?returnTo=%2F')
    await waitFor(() => expect(app.location()).toBe('/ho-so'))
  })

  it('AC-S1-F06-002-02 sends a temporary password to change password before returnTo', async () => {
    const { app } = await signIn('binh.nt@ktx.hust.edu.vn', MOCK_PASSWORD, '/dang-nhap?returnTo=%2Fho-so')
    await waitFor(() => expect(app.location()).toBe('/doi-mat-khau'))
  })

  it('AC-S1-F06-002-02 goes to an allowed returnTo', async () => {
    const { app } = await signIn('an.nv213001@sis.hust.edu.vn', MOCK_PASSWORD, '/dang-nhap?returnTo=%2Fho-so')
    await waitFor(() => expect(app.location()).toBe('/ho-so'))
  })

  it('AC-S1-F06-002-03 shows one message for a wrong password and clears it', async () => {
    await signIn('an.nv213001@sis.hust.edu.vn', 'sai-mat-khau')
    expect(await screen.findByText('Email hoặc mật khẩu không đúng.')).toBeInTheDocument()
    expect(screen.getByLabelText('Mật khẩu')).toHaveValue('')
  })

  it('AC-S1-F06-002-03 shows the same message for an unknown email', async () => {
    await signIn('khong-ton-tai@gmail.com')
    expect(await screen.findByText('Email hoặc mật khẩu không đúng.')).toBeInTheDocument()
  })

  it('AC-S1-F06-002-04 explains ACCOUNT_NOT_ELIGIBLE without the server text', async () => {
    failWith('post', '/api/auth/login', 403, 'ACCOUNT_NOT_ELIGIBLE')
    await signIn('an.nv213001@sis.hust.edu.vn')
    expect(await screen.findByText('Tài khoản này không dùng được. Hãy liên hệ Ban quản lý ký túc xá.')).toBeInTheDocument()
    expect(screen.queryByText('server text')).not.toBeInTheDocument()
  })

  it('AC-S1-F06-002-05 says the system is not reachable on 5xx', async () => {
    failWith('post', '/api/auth/login', 503, 'INTERNAL_ERROR')
    await signIn('an.nv213001@sis.hust.edu.vn')
    expect(await screen.findByText('Không kết nối được tới hệ thống. Hãy thử lại.')).toBeInTheDocument()
  })

  it('AC-S1-F06-002-05 says the system is not reachable on a network failure', async () => {
    server.use(http.post('/api/auth/login', () => HttpResponse.error()))
    await signIn('an.nv213001@sis.hust.edu.vn')
    expect(await screen.findByText('Không kết nối được tới hệ thống. Hãy thử lại.')).toBeInTheDocument()
  })

  it('AC-S1-F06-002-05 sends one request on double submit', async () => {
    const calls = countCalls('/api/auth/login')
    renderApp('/dang-nhap')
    const user = userEvent.setup()
    await user.type(await screen.findByLabelText('Email'), 'an.nv213001@sis.hust.edu.vn')
    await user.type(screen.getByLabelText('Mật khẩu'), MOCK_PASSWORD)
    const button = screen.getByRole('button', { name: 'Đăng nhập' })
    await user.dblClick(button)
    await waitFor(() => expect(calls.value).toBe(1))
  })

  it('AC-S1-F06-002-08 offers the reset request instead of the old line (replaced by AC-S2-F25-001-01)', async () => {
    renderApp('/dang-nhap')
    expect(await screen.findByRole('link', { name: 'Quên mật khẩu?' })).toHaveAttribute('href', '/quen-mat-khau')
    expect(screen.queryByText(/Liên hệ Ban quản lý ký túc xá để được cấp mật khẩu tạm/)).not.toBeInTheDocument()
  })
})
