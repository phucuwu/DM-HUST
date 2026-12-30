import { screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { http } from 'msw'
import { describe, expect, it } from 'vitest'
import { server } from '../../mocks/server'
import { currentAccount, signInAs } from '../../mocks/state'
import { failWith } from '../../test/helpers'
import { renderApp } from '../../test/renderApp'

describe('US-S1-F06-004 student home', () => {
  it('AC-S1-F06-004-03 shows the student ID, name and "Chưa được xếp phòng"', async () => {
    signInAs('an.nv213001@sis.hust.edu.vn')
    renderApp('/')
    expect(await screen.findByText('Chưa được xếp phòng')).toBeInTheDocument()
    expect(screen.getByText('Mã sinh viên 20213001')).toBeInTheDocument()
    expect(screen.getAllByText('Nguyễn Văn An').length).toBeGreaterThan(0)
    expect(screen.queryByText(/Ban quản lý đã cập nhật/)).not.toBeInTheDocument()
  })

  it('AC-S1-F06-004-03 says that the student has a room and links to it', async () => {
    signInAs('an.nv213001@sis.hust.edu.vn')
    currentAccount()!.home!.room = { state: 'ASSIGNED' }
    renderApp('/')
    expect(await screen.findByText('Bạn đang có phòng')).toBeInTheDocument()
    expect(screen.queryByText('Chưa được xếp phòng')).not.toBeInTheDocument()
    expect(screen.getByRole('link', { name: 'Xem phòng của tôi' })).toHaveAttribute('href', '/phong-cua-toi')
  })

  it('AC-S1-F06-004-03 shows the change notice with its date', async () => {
    signInAs('chau.lm214502@sis.hust.edu.vn')
    renderApp('/')
    expect(await screen.findByText('Ban quản lý đã cập nhật hồ sơ của bạn ngày 20/11/2026.')).toBeInTheDocument()
  })

  it('AC-S1-F06-004-05 shows a skeleton while loading', async () => {
    signInAs('an.nv213001@sis.hust.edu.vn')
    server.use(http.get('/api/me/home', () => new Promise(() => {})))
    renderApp('/')
    expect(await screen.findByText('Đang tải')).toBeInTheDocument()
  })

  it('AC-S1-F06-004-05 shows an error with retry and keeps the user signed in', async () => {
    signInAs('an.nv213001@sis.hust.edu.vn')
    failWith('get', '/api/me/home', 500, 'INTERNAL_ERROR')
    const app = renderApp('/')
    expect(await screen.findByText('Không tải được trang chủ')).toBeInTheDocument()
    server.resetHandlers()
    await userEvent.setup().click(screen.getByRole('button', { name: 'Thử lại' }))
    expect(await screen.findByText('Chưa được xếp phòng')).toBeInTheDocument()
    expect(app.location()).toBe('/')
  })
})

