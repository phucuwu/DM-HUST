import { screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { http, HttpResponse } from 'msw'
import { afterEach, describe, expect, it } from 'vitest'
import { MOCK_PASSWORD, occupancy } from '../../mocks/fixtures'
import { server } from '../../mocks/server'
import { signInAs } from '../../mocks/state'
import { renderApp } from '../../test/renderApp'
import { capture } from './testUtils'

afterEach(() => server.events.removeAllListeners())

const tables = () => screen.getAllByRole('table')
const bodyRows = (table: HTMLElement) => within(table).getAllByRole('row').slice(1)

// Each read of the snapshot waits until the test answers it, so a test can look at the screen in between.
function heldReads() {
  const reads: ((answer: Response) => void)[] = []
  server.use(http.get('/api/occupancy', () => new Promise<Response>((resolve) => reads.push(resolve))))
  return reads
}

const snapshot = (building: string, reference: string) =>
  HttpResponse.json({
    success: true,
    data: { ...occupancy, reference, buildings: [{ ...occupancy.buildings[0], building }], rooms: [{ ...occupancy.rooms[0], building }] },
    message: null,
  })

// The staff home has loaded building B5 at 08:00 and the user has opened the occupancy page.
async function openFromHome(reads: ((answer: Response) => void)[]) {
  signInAs('huy.dq@ktx.hust.edu.vn')
  const app = renderApp('/')
  const user = userEvent.setup()
  await waitFor(() => expect(reads).toHaveLength(1))
  reads[0](snapshot('B5', '2026-11-24T08:00:00+07:00'))
  expect(await screen.findByRole('cell', { name: 'B5' })).toBeInTheDocument()
  await user.click(screen.getByRole('link', { name: 'Xem chi tiết' }))
  await waitFor(() => expect(reads).toHaveLength(2))
  return { app, user }
}

describe('US-S1-F09-005 occupancy dashboard', () => {
  it('AC-S1-F09-005-01 clamps a stale page, keeps totals visible and resets paging on filter changes', async () => {
    const rooms = Array.from({ length: 51 }, (_, i) => ({ ...occupancy.rooms[0], roomNumber: `R${i}` }))
    server.use(
      http.get('/api/occupancy', () => HttpResponse.json({ success: true, data: { ...occupancy, rooms }, message: null })),
    )
    signInAs('ha.pt@ktx.hust.edu.vn')
    const app = renderApp('/tinh-hinh-cho-o?page=99')
    const user = userEvent.setup()
    expect(await screen.findByText('R50')).toBeInTheDocument()
    expect(bodyRows(tables()[1])).toHaveLength(1)
    expect(bodyRows(tables()[0])).toHaveLength(3)
    await user.click(screen.getByRole('button', { name: 'Trang trước' }))
    expect(bodyRows(tables()[1])).toHaveLength(50)
    expect(screen.queryByText('R50')).not.toBeInTheDocument()
    await user.click(screen.getByRole('button', { name: 'Trang sau' }))
    await user.click(screen.getByRole('checkbox', { name: 'Hiển thị tất cả các dòng để tìm kiếm và in' }))
    expect(bodyRows(tables()[1])).toHaveLength(51)
    await user.selectOptions(screen.getByLabelText('Trạng thái phòng'), 'Available')
    expect(await screen.findByText('R0')).toBeInTheDocument()
    await waitFor(() => expect(screen.queryByText('R50')).not.toBeInTheDocument())
    expect(app.location()).toBe('/tinh-hinh-cho-o?roomStatus=Available')
  })

  it('AC-S1-F09-005-01 shows building totals and rooms, null as a dash, with filters', async () => {
    const box = capture('GET', /^\/api\/occupancy$/)
    signInAs('ha.pt@ktx.hust.edu.vn')
    renderApp('/tinh-hinh-cho-o')
    await waitFor(() => expect(tables()).toHaveLength(2))
    expect(bodyRows(tables()[0])).toHaveLength(3)
    expect(bodyRows(tables()[1])).toHaveLength(3)
    expect(screen.queryByRole('checkbox')).not.toBeInTheDocument()
    const b9 = within(tables()[0]).getByText('B9').closest('tr')!
    expect(within(b9).getByText('—')).toBeInTheDocument()
    const user = userEvent.setup()
    await user.selectOptions(screen.getByLabelText('Trạng thái phòng'), 'UnderMaintenance')
    await waitFor(() => expect(bodyRows(tables()[1])).toHaveLength(1))
    expect(within(tables()[1]).getByText('306')).toBeInTheDocument()
    expect(box.url?.searchParams.get('roomStatus')).toBe('UnderMaintenance')
    await user.selectOptions(screen.getByLabelText('Tòa'), 'B6')
    await waitFor(() => expect(box.url?.searchParams.get('building')).toBe('B6'))
  })

  it('AC-S1-F09-005-02 labels sample data and says when the source is unavailable', async () => {
    signInAs('huy.dq@ktx.hust.edu.vn')
    const first = renderApp('/tinh-hinh-cho-o')
    expect(await screen.findByText('Dữ liệu mẫu')).toBeInTheDocument()
    first.unmount()
    server.use(
      http.get('/api/occupancy', () =>
        HttpResponse.json({ success: true, data: { reference: '2026-11-25T08:00:00+07:00', source: 'UNAVAILABLE', rooms: [], buildings: [] }, message: null }),
      ),
    )
    renderApp('/tinh-hinh-cho-o')
    expect(await screen.findByText('Chưa có dữ liệu chỗ ở.')).toBeInTheDocument()
    expect(screen.queryByRole('table')).not.toBeInTheDocument()
  })

  it('AC-S1-F09-005-03 links a room only when roomId is set', async () => {
    const id = 'e0000999-0000-4000-8000-000000000999'
    server.use(
      http.get('/api/occupancy', () =>
        HttpResponse.json({
          success: true,
          data: { ...occupancy, rooms: [{ ...occupancy.rooms[0], roomId: id }, occupancy.rooms[1]] },
          message: null,
        }),
      ),
    )
    signInAs('ha.pt@ktx.hust.edu.vn')
    renderApp('/tinh-hinh-cho-o')
    expect(await screen.findByRole('link', { name: '305' })).toHaveAttribute('href', `/phong/${id}`)
    expect(screen.queryByRole('link', { name: '306' })).not.toBeInTheDocument()
    expect(within(tables()[1]).getByText('306')).toBeInTheDocument()
  })

  it('AC-S1-F09-005-04 is closed to roles without the dashboard grant', async () => {
    signInAs('lan.vt@ktx.hust.edu.vn')
    renderApp('/tinh-hinh-cho-o')
    expect(await screen.findByText('Bạn không có quyền xem trang này')).toBeInTheDocument()
    expect(screen.queryByRole('link', { name: 'Tình hình chỗ ở' })).not.toBeInTheDocument()
  })

  it('AC-S1-F09-005-01 opens with the snapshot of the staff home, dated, and replaces it with a new read', async () => {
    const reads = heldReads()
    await openFromHome(reads)
    expect(tables()).toHaveLength(2)
    expect(within(tables()[1]).getByText('B5')).toBeInTheDocument()
    expect(screen.getByText(/Số liệu tại 08:00.*Đang cập nhật…/)).toBeInTheDocument()

    reads[1](snapshot('B6', '2026-11-24T09:30:00+07:00'))
    expect(await screen.findByText(/Số liệu tại 09:30/)).toBeInTheDocument()
    expect(screen.queryByText(/Đang cập nhật…/)).not.toBeInTheDocument()
    expect(within(tables()[1]).getByText('B6')).toBeInTheDocument()
    expect(within(tables()[1]).queryByText('B5')).not.toBeInTheDocument()
    expect(reads).toHaveLength(2)
  })

  it.each([
    ['the connection drops', () => HttpResponse.error()],
    [
      'access was removed',
      () => HttpResponse.json({ success: false, data: null, error: { code: 'FORBIDDEN', message: 'x', details: [] } }, { status: 403 }),
    ],
  ])('AC-S1-F09-005-01 replaces the earlier snapshot with an error when %s', async (_, failure) => {
    const reads = heldReads()
    const { user } = await openFromHome(reads)
    reads[1](failure())
    const retry = await screen.findByRole('button', { name: 'Thử lại' })
    expect(screen.queryByRole('table')).not.toBeInTheDocument()

    await user.click(retry)
    await waitFor(() => expect(reads).toHaveLength(3))
    reads[2](snapshot('B6', '2026-11-24T09:30:00+07:00'))
    expect(await screen.findByText(/Số liệu tại 09:30/)).toBeInTheDocument()
    expect(tables()).toHaveLength(2)
  })

  it('AC-S1-F06-005-01 shows the next account nothing from the snapshot of the previous one', async () => {
    const reads = heldReads()
    const { app, user } = await openFromHome(reads)
    await user.click(screen.getByRole('button', { name: /Nhân viên lưu trú/ }))
    await user.click(screen.getByRole('menuitem', { name: 'Đăng xuất' }))
    await waitFor(() => expect(app.location()).toBe('/dang-nhap'))
    await user.type(screen.getByLabelText('Email'), 'ha.pt@ktx.hust.edu.vn')
    await user.type(screen.getByLabelText('Mật khẩu'), MOCK_PASSWORD)
    await user.click(screen.getByRole('button', { name: 'Đăng nhập' }))
    await user.click((await screen.findAllByRole('link', { name: 'Tình hình chỗ ở' }))[0])
    await waitFor(() => expect(reads).toHaveLength(3))
    expect(screen.queryByRole('table')).not.toBeInTheDocument()

    // The read the first account left behind answers late.
    reads[1](snapshot('B5', '2026-11-24T08:01:00+07:00'))
    reads[2](snapshot('B6', '2026-11-24T09:30:00+07:00'))
    expect(await screen.findByText(/Số liệu tại 09:30/)).toBeInTheDocument()
    expect(screen.queryByText('B5')).not.toBeInTheDocument()
  })
})
