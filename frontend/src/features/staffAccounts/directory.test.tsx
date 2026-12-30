import { screen, waitFor } from '@testing-library/react'
import { afterEach, describe, expect, it } from 'vitest'
import { server } from '../../mocks/server'
import { countCalls, failWith } from '../../test/helpers'
import { modal, openStaff, tableRows } from './testUtils'

afterEach(() => server.events.removeAllListeners())

const LIST = '/api/staff-accounts'

function lastQuery() {
  const box: { params?: URLSearchParams } = {}
  server.events.on('request:start', ({ request }) => {
    const url = new URL(request.url)
    if (url.pathname === LIST) box.params = url.searchParams
  })
  return box
}

describe('US-S2-F25-005 find staff accounts', () => {
  it('AC-S2-F25-005-01 lists, filters and keeps the filters in the address', async () => {
    const box = lastQuery()
    const { app, user } = openStaff()
    expect(await screen.findByText('6 tài khoản')).toBeInTheDocument()
    expect(screen.getAllByRole('columnheader').map((h) => h.textContent)).toEqual(['Họ tên', 'Email', 'Vai trò', 'Trạng thái'])
    expect(box.params?.get('size')).toBe('20')
    expect(box.params?.get('page')).toBe('0')

    await user.type(screen.getByLabelText('Họ tên'), 'thu ha')
    await user.type(screen.getByLabelText('Email'), 'ktx')
    await user.click(screen.getByRole('button', { name: 'Tìm' }))
    await waitFor(() => expect(tableRows()).toHaveLength(1))
    await user.selectOptions(screen.getByLabelText('Vai trò'), 'HOUSING_MANAGER')
    await user.selectOptions(screen.getByLabelText('Trạng thái'), 'ACTIVE')
    await waitFor(() => expect(box.params?.get('status')).toBe('ACTIVE'))
    expect(box.params?.get('fullName')).toBe('thu ha')
    expect(box.params?.get('email')).toBe('ktx')
    expect(box.params?.get('role')).toBe('HOUSING_MANAGER')
    expect(app.location()).toBe('/tai-khoan-can-bo?fullName=thu+ha&email=ktx&role=HOUSING_MANAGER&status=ACTIVE')
  })

  it('AC-S2-F25-005-01 shows the empty and the error state', async () => {
    const first = openStaff('/tai-khoan-can-bo?fullName=khong%20ai')
    expect(await screen.findByText('Không tìm thấy tài khoản nào.')).toBeInTheDocument()
    first.app.unmount()
    failWith('get', LIST, 500, 'INTERNAL_ERROR')
    openStaff()
    expect(await screen.findByText('Không tải được dữ liệu')).toBeInTheDocument()
  })

  it.each([['ha.pt@ktx.hust.edu.vn'], ['huy.dq@ktx.hust.edu.vn']])('AC-S2-F25-005-02 is closed to %s', async (email) => {
    const calls = countCalls(LIST)
    openStaff('/tai-khoan-can-bo', email)
    expect(await screen.findByText('Bạn không có quyền xem trang này')).toBeInTheDocument()
    expect(screen.queryByRole('link', { name: 'Tài khoản cán bộ' })).not.toBeInTheDocument()
    expect(calls.value).toBe(0)
  })

  it('AC-S2-F25-005-03 opens a row and returns to the same filtered page', async () => {
    const { app, user } = openStaff('/tai-khoan-can-bo?role=FINANCE_STAFF')
    await user.click(await screen.findByRole('button', { name: 'Vũ Thị Lan' }))
    const panel = modal()
    for (const value of ['Vũ Thị Lan', 'lan.vt@ktx.hust.edu.vn', 'Nhân viên tài chính', 'Đang hoạt động']) {
      expect(panel.getByText(value)).toBeInTheDocument()
    }
    await user.click(panel.getByRole('button', { name: 'Đóng' }))
    expect(app.location()).toBe('/tai-khoan-can-bo?role=FINANCE_STAFF')
  })
})
