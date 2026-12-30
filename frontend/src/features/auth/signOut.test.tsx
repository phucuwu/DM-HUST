import { screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { describe, expect, it } from 'vitest'
import { mockState, signInAs } from '../../mocks/state'
import { reloadLanguage } from '../../shared/language'
import { localize, text } from '../../shared/messages'
import { en } from '../../shared/messages.en'
import { failWith } from '../../test/helpers'
import { renderApp } from '../../test/renderApp'

async function clickSignOut() {
  const user = userEvent.setup()
  await user.click(await screen.findByRole('button', { name: /Nhân viên lưu trú|Sinh viên/ }))
  await user.click(screen.getByRole('menuitem', { name: 'Đăng xuất' }))
}

describe('US-S1-F06-005 sign out and expiry', () => {
  it('AC-S1-F06-005-01 ends the session, clears data and replaces history with sign-in', async () => {
    signInAs('huy.dq@ktx.hust.edu.vn')
    const greeting = text.home.hello('Đỗ Quang Huy')
    localStorage.setItem('dms.lang', 'en')
    reloadLanguage()
    expect(localize(greeting)).toBe(en.text.home.hello('Đỗ Quang Huy'))
    localStorage.setItem('dms.lang', 'vi')
    reloadLanguage()
    const app = renderApp('/')
    await waitFor(() => expect(app.queryClient.getQueryData(['student-profiles', 'pending', 'count'])).toBeDefined())
    await clickSignOut()
    await waitFor(() => expect(app.location()).toBe('/dang-nhap'))
    expect(mockState.session).toBeNull()
    expect(app.queryClient.getQueryData(['student-profiles', 'pending', 'count'])).toBeUndefined()
    expect(screen.queryByText('Đỗ Quang Huy')).not.toBeInTheDocument()
    localStorage.setItem('dms.lang', 'en')
    reloadLanguage()
    expect(localize(greeting)).toBe(greeting)
  })

  it('AC-S1-F06-005-01 treats 401 on logout as signed out', async () => {
    signInAs('an.nv213001@sis.hust.edu.vn')
    failWith('post', '/api/auth/logout', 401, 'AUTH_REQUIRED')
    const app = renderApp('/')
    await screen.findByText('Chưa được xếp phòng')
    await clickSignOut()
    await waitFor(() => expect(app.location()).toBe('/dang-nhap'))
  })

  it('AC-S1-F06-005-02 keeps the user on the page when logout fails', async () => {
    signInAs('an.nv213001@sis.hust.edu.vn')
    mockState.failLogout = true
    const app = renderApp('/')
    await screen.findByText('Chưa được xếp phòng')
    await clickSignOut()
    expect(await screen.findByText('Chưa đăng xuất được. Hãy thử lại.')).toBeInTheDocument()
    expect(app.location()).toBe('/')
  })

  // The home is the default after sign-in, so returnTo is left out for it.
  it('AC-S1-F06-005-04 sends an expired session to sign-in with the notice', async () => {
    signInAs('an.nv213001@sis.hust.edu.vn')
    const app = renderApp('/ho-so')
    await screen.findByText('Đã duyệt')
    mockState.accessValid = false
    mockState.refreshValid = false
    await userEvent.setup().click(screen.getAllByRole('link', { name: 'Trang chủ' })[0])
    await waitFor(() => expect(app.location()).toBe('/dang-nhap?reason=expired'))
    expect(screen.getByText('Phiên đăng nhập đã hết hạn. Hãy đăng nhập lại.')).toBeInTheDocument()
  })
})
