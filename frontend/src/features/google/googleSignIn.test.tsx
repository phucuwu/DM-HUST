import { screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { accountData, GOOGLE_AUTH_URL } from '../../mocks/accounts'
import { MOCK_PASSWORD } from '../../mocks/fixtures'
import { signInAs } from '../../mocks/state'
import { countCalls, failWith } from '../../test/helpers'
import { renderApp } from '../../test/renderApp'
import { redirect } from './redirect'

afterEach(() => vi.restoreAllMocks())

const START = '/api/auth/google/sign-in-requests'
const BUTTON = 'Đăng nhập bằng Google'

describe('US-S2-F25-003 sign in with Google', () => {
  it('AC-S2-F25-003-01 asks once and leaves for the returned address', async () => {
    const to = vi.spyOn(redirect, 'to').mockImplementation(() => {})
    const calls = countCalls(START)
    renderApp('/dang-nhap')
    await userEvent.setup().dblClick(await screen.findByRole('button', { name: BUTTON }))
    await waitFor(() => expect(to).toHaveBeenCalledWith(GOOGLE_AUTH_URL))
    expect(to).toHaveBeenCalledTimes(1)
    expect(calls.value).toBe(1)
  })

  it.each([
    ['an.nv213001@sis.hust.edu.vn', '/'],
    ['minhthu.dang@gmail.com', '/ho-so'],
    ['binh.nt@ktx.hust.edu.vn', '/doi-mat-khau'],
  ])('AC-S2-F25-003-02 takes %s to %s after the callback', async (email, path) => {
    signInAs(email)
    const app = renderApp('/google/result?outcome=signed-in')
    await waitFor(() => expect(app.location()).toBe(path))
  })

  it('AC-S2-F25-003-02 says sign-in failed without a session', async () => {
    const app = renderApp('/google/result?outcome=signed-in')
    expect(await screen.findByText('Đăng nhập bằng Google không thành công.')).toBeInTheDocument()
    await waitFor(() => expect(app.location()).toBe('/google/result'))
  })

  it.each([
    ['NOT_LINKED', /chưa được liên kết/],
    ['NOT_ELIGIBLE', /hiện không đăng nhập được/],
    ['CANCELLED', /Bạn đã hủy/],
    ['GOOGLE_FAILED', /Google không hoàn tất được yêu cầu/],
    ['REQUEST_INVALID', /đã hết hạn hoặc không hợp lệ/],
    ['<b>xyz</b>', /Không hoàn tất được với Google/],
    ['toString', /Không hoàn tất được với Google/],
  ])('AC-S2-F25-003-03 shows a fixed text for %s', async (reason, message) => {
    const app = renderApp(`/google/result?outcome=failed&reason=${encodeURIComponent(reason)}`)
    expect(await screen.findByText(message)).toBeInTheDocument()
    await waitFor(() => expect(app.location()).toBe('/google/result'))
    expect(document.body.textContent).not.toContain(reason)
    expect(screen.getByRole('link', { name: 'Về trang đăng nhập' })).toHaveAttribute('href', '/dang-nhap')
    expect(app.queryClient.getQueryData(['me'])).toBeNull()
  })

  it('AC-S2-F25-003-04 hides the button when Google is not set up, and the password still works', async () => {
    accountData.google.available = false
    const app = renderApp('/dang-nhap')
    const user = userEvent.setup()
    await user.click(await screen.findByRole('button', { name: BUTTON }))
    expect(await screen.findByText('Đăng nhập bằng Google hiện chưa dùng được.')).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: BUTTON })).not.toBeInTheDocument()
    await user.type(screen.getByLabelText('Email'), 'an.nv213001@sis.hust.edu.vn')
    await user.type(screen.getByLabelText('Mật khẩu'), MOCK_PASSWORD)
    await user.click(screen.getByRole('button', { name: 'Đăng nhập' }))
    await waitFor(() => expect(app.location()).toBe('/'))
  })

  it('AC-S2-F25-003-04 says to try later when rate limited', async () => {
    failWith('post', START, 429, 'RATE_LIMITED', { 'Retry-After': '15' })
    renderApp('/dang-nhap')
    await userEvent.setup().click(await screen.findByRole('button', { name: BUTTON }))
    expect(await screen.findByText('Bạn thử quá nhiều lần. Hãy thử lại sau 15 giây.')).toBeInTheDocument()
    expect(screen.getByRole('button', { name: BUTTON })).toBeEnabled()
  })
})
