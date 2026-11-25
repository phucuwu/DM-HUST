import { screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, describe, expect, it } from 'vitest'
import { BUILDING_B5 } from '../../mocks/housing'
import { server } from '../../mocks/server'
import { signInAs } from '../../mocks/state'
import { renderApp } from '../../test/renderApp'
import { capture } from './testUtils'

afterEach(() => server.events.removeAllListeners())

const rows = () => within(screen.getByRole('table')).getAllByRole('row').slice(1)
const navLinks = async () =>
  within((await screen.findAllByRole('navigation', { name: 'Điều hướng chính' }))[0])
    .getAllByRole('link')
    .map((a) => a.textContent)

describe('US-S1-F09-001 read buildings, room types and rooms', () => {
  it('AC-S1-F09-001-01 lists buildings with a status filter and opens one', async () => {
    signInAs('ha.pt@ktx.hust.edu.vn')
    renderApp('/toa-nha')
    await waitFor(() => expect(rows()).toHaveLength(3))
    const user = userEvent.setup()
    await user.selectOptions(screen.getByLabelText('Trạng thái'), 'INACTIVE')
    await waitFor(() => expect(rows()).toHaveLength(1))
    expect(within(rows()[0]).getByText('D9')).toBeInTheDocument()
    await user.selectOptions(screen.getByLabelText('Trạng thái'), '')
    await waitFor(() => expect(rows()).toHaveLength(3))
    await user.click(screen.getByRole('link', { name: 'B5' }))
    expect((await screen.findAllByText('Số 1 Đại Cồ Việt, Hai Bà Trưng, Hà Nội')).length).toBeGreaterThan(0)
  })

  it('AC-S1-F09-001-01 lists room types and rooms, with an empty message', async () => {
    signInAs('ha.pt@ktx.hust.edu.vn')
    const first = renderApp('/loai-phong')
    await waitFor(() => expect(rows()).toHaveLength(3))
    first.unmount()
    const second = renderApp('/phong')
    await waitFor(() => expect(rows()).toHaveLength(3))
    second.unmount()
    renderApp(`/phong?buildingId=${BUILDING_B5}&status=INACTIVE`)
    expect(await screen.findByText('Không có dữ liệu.')).toBeInTheDocument()
  })

  it('AC-S1-F09-001-02 hides room types and rent from Maintenance Staff', async () => {
    signInAs('tung.hv@ktx.hust.edu.vn')
    const first = renderApp('/phong')
    await waitFor(() => expect(rows()).toHaveLength(3))
    expect(await navLinks()).not.toContain('Loại phòng')
    expect(screen.queryByRole('columnheader', { name: 'Giá thuê / tháng (đồng)' })).not.toBeInTheDocument()
    expect(screen.queryByText(/350\.000/)).not.toBeInTheDocument()
    first.unmount()
    renderApp('/loai-phong')
    expect(await screen.findByText('Bạn không có quyền xem trang này')).toBeInTheDocument()
  })

  it('AC-S1-F09-001-02 shows rent to roles with CURRENT_RENT_READ', async () => {
    signInAs('huy.dq@ktx.hust.edu.vn')
    renderApp('/phong')
    expect(await screen.findByRole('columnheader', { name: 'Giá thuê / tháng (đồng)' })).toBeInTheDocument()
    expect(screen.getAllByText(/350\.000\s?đ/).length).toBeGreaterThan(0)
  })

  it('AC-S1-F09-001-03 filters rooms by building, floor from 1 to the floor count, and status', async () => {
    const box = capture('GET', /^\/api\/rooms$/)
    signInAs('ha.pt@ktx.hust.edu.vn')
    renderApp('/phong')
    await waitFor(() => expect(rows()).toHaveLength(3))
    const user = userEvent.setup()
    await user.selectOptions(screen.getByLabelText('Tòa'), BUILDING_B5)
    const floors = Array.from((screen.getByLabelText('Tầng') as HTMLSelectElement).options).map((o) => o.value)
    expect(floors).toEqual(['', '1', '2', '3', '4', '5'])
    await user.selectOptions(screen.getByLabelText('Tầng'), '3')
    await user.selectOptions(screen.getByLabelText('Trạng thái'), 'UNDER_MAINTENANCE')
    await waitFor(() => expect(rows()).toHaveLength(1))
    expect(box.url?.searchParams.get('buildingId')).toBe(BUILDING_B5)
    expect(box.url?.searchParams.get('floor')).toBe('3')
    expect(box.url?.searchParams.get('status')).toBe('UNDER_MAINTENANCE')
  })

  it('AC-S1-F09-001-04 gives System Administrator and Student no housing pages', async () => {
    signInAs('long.bd@ktx.hust.edu.vn')
    const first = renderApp('/toa-nha')
    expect(await screen.findByText('Bạn không có quyền xem trang này')).toBeInTheDocument()
    expect(await navLinks()).not.toContain('Tòa nhà')
    first.unmount()
    signInAs('an.nv213001@sis.hust.edu.vn')
    renderApp('/phong')
    expect(await screen.findByText('Bạn không có quyền xem trang này')).toBeInTheDocument()
  })
})
