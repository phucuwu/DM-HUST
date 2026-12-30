import { screen, within } from '@testing-library/react'
import { describe, expect, it } from 'vitest'
import { signInAs } from '../../mocks/state'
import { renderApp } from '../../test/renderApp'

const navLinks = async () =>
  within((await screen.findAllByRole('navigation', { name: 'Điều hướng chính' }))[0])
    .getAllByRole('link')
    .map((a) => a.textContent)

describe('US-S1-F06-004 shell', () => {
  it('AC-S1-F06-004-01 shows the full name and role names on every page', async () => {
    signInAs('ha.pt@ktx.hust.edu.vn')
    renderApp('/doi-mat-khau')
    expect((await screen.findAllByText('Phạm Thu Hà')).length).toBeGreaterThan(0)
    expect(screen.getAllByText('Quản lý nhà ở').length).toBeGreaterThan(0)
    expect(screen.getByRole('menuitem', { name: 'Đăng xuất', hidden: true })).toBeInTheDocument()
  })

  it('AC-S1-F06-004-01 shows the email when the full name is not known yet', async () => {
    signInAs('minhthu.dang@gmail.com')
    renderApp('/ho-so')
    expect((await screen.findAllByText('minhthu.dang@gmail.com')).length).toBeGreaterThan(0)
  })

  it('AC-S1-F06-004-02 shows only the entries the roles allow', async () => {
    signInAs('an.nv213001@sis.hust.edu.vn')
    const student = renderApp('/')
    expect(await navLinks()).toEqual(['Trang chủ', 'Hồ sơ của tôi', 'Đợt đăng ký', 'Hồ sơ đăng ký của tôi', 'Phòng của tôi', 'Hóa đơn của tôi', 'Thông báo'])
    student.unmount()

    signInAs('long.bd@ktx.hust.edu.vn')
    renderApp('/')
    expect(await navLinks()).toEqual(['Trang chủ', 'Sinh viên', 'Yêu cầu sửa hồ sơ', 'Tài khoản cán bộ'])
  })

  it('AC-S1-F06-004-02 shows 403 for a page of another role and 404 for an unknown address', async () => {
    signInAs('lan.vt@ktx.hust.edu.vn')
    const first = renderApp('/ho-so')
    expect(await screen.findByText('Bạn không có quyền xem trang này')).toBeInTheDocument()
    first.unmount()
    renderApp('/khong-co-trang-nay')
    expect(await screen.findByText('Không tìm thấy trang')).toBeInTheDocument()
  })
})
