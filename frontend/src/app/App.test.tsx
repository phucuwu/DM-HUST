import { screen, waitFor } from '@testing-library/react'
import { describe, expect, it } from 'vitest'
import { signInAs } from '../mocks/state'
import { renderApp } from '../test/renderApp'

describe('guards', () => {
  it('sends a signed-out user to sign-in and keeps the page', async () => {
    const app = renderApp('/ho-so')
    await waitFor(() => expect(app.location()).toBe('/dang-nhap?returnTo=%2Fho-so'))
  })

  it('keeps a student without an approved profile on the profile page', async () => {
    signInAs('mai.tt225510@sis.hust.edu.vn')
    const app = renderApp('/')
    await waitFor(() => expect(app.location()).toBe('/ho-so'))
  })

  it('keeps an account with a temporary password on change password', async () => {
    signInAs('binh.nt@ktx.hust.edu.vn')
    const app = renderApp('/')
    await waitFor(() => expect(app.location()).toBe('/doi-mat-khau'))
  })

  it('shows the 403 page when the role does not allow the page', async () => {
    signInAs('ha.pt@ktx.hust.edu.vn')
    renderApp('/ho-so')
    expect(await screen.findByText('Bạn không có quyền xem trang này')).toBeInTheDocument()
  })

  it('shows the 404 page for an unknown address', async () => {
    signInAs('an.nv213001@sis.hust.edu.vn')
    renderApp('/khong-co')
    expect(await screen.findByText('Không tìm thấy trang')).toBeInTheDocument()
  })

  it('sends a signed-in user away from sign-in', async () => {
    signInAs('an.nv213001@sis.hust.edu.vn')
    const app = renderApp('/dang-nhap')
    await waitFor(() => expect(app.location()).toBe('/'))
  })
})
