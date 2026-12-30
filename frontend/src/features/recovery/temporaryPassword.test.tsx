import { screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, describe, expect, it } from 'vitest'
import { DEAD_LINK_TOKEN, LINK_TOKEN, RATE_LIMITED_EMAIL } from '../../mocks/accounts'
import { server } from '../../mocks/server'
import { countCalls, failWith } from '../../test/helpers'
import { renderApp } from '../../test/renderApp'

afterEach(() => server.events.removeAllListeners())

const REQUEST = '/api/auth/temporary-password/replacement-requests'
const CONFIRM = '/api/auth/temporary-password/confirmations'

async function ask(email: string) {
  const user = userEvent.setup()
  await user.type(await screen.findByLabelText('Email'), email)
  await user.click(screen.getByRole('button', { name: 'Gửi' }))
}

const press = async () => userEvent.setup().click(await screen.findByRole('button', { name: 'Xác nhận' }))

describe('US-S2-F25-002 new temporary password', () => {
  it.each([['an.nv213001@sis.hust.edu.vn'], ['khong.co@sis.hust.edu.vn']])(
    'AC-S2-F25-002-01 gives %s the same fixed answer',
    async (email) => {
      const calls = countCalls(REQUEST)
      renderApp('/yeu-cau-mat-khau-tam')
      await ask(email)
      expect(await screen.findByText(/Nếu tài khoản này dùng được chức năng này/)).toBeInTheDocument()
      expect(calls.value).toBe(1)
    },
  )

  it('AC-S2-F25-002-02 removes the token and sends it only on the button', async () => {
    const calls = countCalls(CONFIRM)
    const app = renderApp(`/temporary-password/confirm?token=${LINK_TOKEN}`)
    await waitFor(() => expect(app.location()).toBe('/temporary-password/confirm'))
    expect(await screen.findByRole('button', { name: 'Xác nhận' })).toBeInTheDocument()
    expect(calls.value).toBe(0)
    await press()
    expect(await screen.findByText('Mật khẩu tạm mới đã được gửi tới email của bạn.')).toBeInTheDocument()
    expect(screen.getByRole('link', { name: 'Về trang đăng nhập' })).toHaveAttribute('href', '/dang-nhap')
    expect(calls.value).toBe(1)
  })

  it.each([['/temporary-password/confirm'], [`/temporary-password/confirm?token=${DEAD_LINK_TOKEN}`]])(
    'AC-S2-F25-002-03 offers a new request for %s',
    async (path) => {
      renderApp(path)
      if (path.includes('token')) await press()
      expect(await screen.findByText(/Liên kết này không dùng được nữa/)).toBeInTheDocument()
      expect(screen.getByRole('link', { name: 'Xin mật khẩu tạm mới' })).toHaveAttribute('href', '/yeu-cau-mat-khau-tam')
    },
  )

  it('AC-S2-F25-002-03 says to try later when the confirmation is rate limited', async () => {
    failWith('post', CONFIRM, 429, 'RATE_LIMITED', { 'Retry-After': '30' })
    renderApp(`/temporary-password/confirm?token=${LINK_TOKEN}`)
    await press()
    expect(await screen.findByText('Bạn thử quá nhiều lần. Hãy thử lại sau 30 giây.')).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Xác nhận' })).toBeEnabled()
  })

  it('AC-S2-F25-002-03 says to try later when the request is rate limited', async () => {
    renderApp('/yeu-cau-mat-khau-tam')
    await ask(RATE_LIMITED_EMAIL)
    expect(await screen.findByText('Bạn thử quá nhiều lần. Hãy thử lại sau 42 giây.')).toBeInTheDocument()
  })

  it('AC-S2-F25-002-03 refuses an invalid email before sending', async () => {
    const calls = countCalls(REQUEST)
    renderApp('/yeu-cau-mat-khau-tam')
    await ask('sai')
    expect(screen.getByText('Email không đúng định dạng.')).toBeInTheDocument()
    expect(calls.value).toBe(0)
  })
})
