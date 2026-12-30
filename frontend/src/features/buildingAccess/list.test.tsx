import { screen, waitFor, within } from '@testing-library/react'
import { afterEach, describe, expect, it } from 'vitest'
import { BUILDING_B6 } from '../../mocks/housing'
import { server } from '../../mocks/server'
import { countCalls, failWith } from '../../test/helpers'
import { tableRows } from '../staffAccounts/testUtils'
import { openAccess, rowOf } from './testUtils'

afterEach(() => server.events.removeAllListeners())

const LIST = '/api/staff-building-access'

describe('US-S2-F25-009 who works in which building', () => {
  it('AC-S2-F25-009-01 lists the members with their buildings and filters them', async () => {
    let params = new URLSearchParams()
    server.events.on('request:start', ({ request }) => {
      const url = new URL(request.url)
      if (url.pathname === LIST) params = url.searchParams
    })
    const { user } = openAccess()
    expect(await screen.findByText('2 cán bộ')).toBeInTheDocument()
    expect(within(rowOf('Ngô Thanh Bình')).getByText('B5, B6')).toBeInTheDocument()
    expect(within(rowOf('Đỗ Quang Huy')).getByText('huy.dq@ktx.hust.edu.vn')).toBeInTheDocument()
    expect(params.get('size')).toBe('20')

    await user.type(screen.getByLabelText('Họ tên'), 'binh')
    await user.type(screen.getByLabelText('Email'), 'ktx')
    await user.click(screen.getByRole('button', { name: 'Tìm' }))
    await waitFor(() => expect(tableRows()).toHaveLength(1))
    await user.selectOptions(screen.getByLabelText('Trạng thái'), 'ACTIVE')
    await user.selectOptions(screen.getByLabelText('Tòa nhà'), BUILDING_B6)
    await waitFor(() => expect(params.get('building')).toBe(BUILDING_B6))
    expect([params.get('fullName'), params.get('email'), params.get('status'), params.get('page')]).toEqual(['binh', 'ktx', 'ACTIVE', '0'])
  })

  it('AC-S2-F25-009-01 shows the empty and the error state', async () => {
    const first = openAccess('/phan-cong-toa-nha?fullName=khong%20ai')
    expect(await screen.findByText('Không tìm thấy cán bộ nào.')).toBeInTheDocument()
    first.app.unmount()
    failWith('get', LIST, 500, 'INTERNAL_ERROR')
    openAccess()
    expect(await screen.findByText('Không tải được dữ liệu')).toBeInTheDocument()
  })

  it.each([['ha.pt@ktx.hust.edu.vn'], ['long.bd@ktx.hust.edu.vn']])('AC-S2-F25-009-02 is closed to %s', async (email) => {
    const calls = countCalls(LIST)
    openAccess('/phan-cong-toa-nha', email)
    expect(await screen.findByText('Bạn không có quyền xem trang này')).toBeInTheDocument()
    expect(screen.queryByRole('link', { name: 'Phân công tòa nhà' })).not.toBeInTheDocument()
    expect(calls.value).toBe(0)
  })

  it('AC-S2-F25-009-02 offers no edit on the own row', async () => {
    openAccess()
    await screen.findByText('2 cán bộ')
    expect(within(rowOf('Đỗ Quang Huy')).queryByRole('button', { name: 'Sửa tòa nhà' })).not.toBeInTheDocument()
    expect(within(rowOf('Ngô Thanh Bình')).getByRole('button', { name: 'Sửa tòa nhà' })).toBeInTheDocument()
  })
})
