import { screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { http, HttpResponse } from 'msw'
import { afterEach, describe, expect, it } from 'vitest'
import { accounts } from '../../mocks/fixtures'
import { signInAs } from '../../mocks/state'
import { server } from '../../mocks/server'
import { renderApp } from '../../test/renderApp'

const navLinks = () => within(screen.getAllByRole('navigation', { name: 'Điều hướng chính' })[0]).getAllByRole('link')

afterEach(() => {
  const an = accounts.find((a) => a.me.email === 'an.nv213001@sis.hust.edu.vn')!
  an.me.profileStatus = 'APPROVED'
})

describe('AC-S1-F06-002-07 profile gate', () => {
  it.each([
    ['minhthu.dang@gmail.com', 'Chưa nộp hồ sơ'],
    ['mai.tt225510@sis.hust.edu.vn', 'Đang chờ duyệt'],
    ['khoa.pd226133@sis.hust.edu.vn', 'Bị từ chối'],
  ])('AC-S1-F06-002-07 %s sees only the profile page, change password and sign out', async (email, status) => {
    signInAs(email)
    const app = renderApp('/')
    await waitFor(() => expect(app.location()).toBe('/ho-so'))
    expect(await screen.findByText(status)).toBeInTheDocument()
    expect(navLinks().map((a) => a.textContent)).toEqual(['Hồ sơ của tôi'])
    await userEvent.setup().click(screen.getByRole('button', { name: /Sinh viên/ }))
    expect(screen.getByRole('menuitem', { name: 'Đổi mật khẩu' })).toBeInTheDocument()
    expect(screen.getByRole('menuitem', { name: 'Đăng xuất' })).toBeInTheDocument()
  })

  it('AC-S1-F06-002-07 reloads Me and closes the app on 403 PROFILE_NOT_APPROVED', async () => {
    signInAs('an.nv213001@sis.hust.edu.vn')
    const an = accounts.find((a) => a.me.email === 'an.nv213001@sis.hust.edu.vn')!
    server.use(
      http.get('/api/me/home', () => {
        an.me.profileStatus = 'PENDING'
        return HttpResponse.json({ success: false, data: null, error: { code: 'PROFILE_NOT_APPROVED', message: 'x' } }, { status: 403 })
      }),
    )
    const app = renderApp('/')
    await waitFor(() => expect(app.location()).toBe('/ho-so'))
  })
})
