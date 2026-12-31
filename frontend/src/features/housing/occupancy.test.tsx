import { screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { http, HttpResponse } from 'msw'
import { afterEach, describe, expect, it } from 'vitest'
import { occupancy } from '../../mocks/fixtures'
import { server } from '../../mocks/server'
import { signInAs } from '../../mocks/state'
import { renderApp } from '../../test/renderApp'
import { capture } from './testUtils'

afterEach(() => server.events.removeAllListeners())

const tables = () => screen.getAllByRole('table')
const bodyRows = (table: HTMLElement) => within(table).getAllByRole('row').slice(1)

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
    const urls: string[] = []
    server.events.on('request:start', ({ request }) => {
      const url = new URL(request.url)
      if (request.method === 'GET' && url.pathname === '/api/occupancy') urls.push(url.search)
    })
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
    expect(urls.filter((search) => search === '')).toHaveLength(1)
  })

  it('AC-S1-F09-005-01 skips the unfiltered fetch on a cold filtered URL until the building select is opened', async () => {
    const urls: string[] = []
    server.events.on('request:start', ({ request }) => {
      const url = new URL(request.url)
      if (request.method === 'GET' && url.pathname === '/api/occupancy') urls.push(url.search)
    })
    signInAs('ha.pt@ktx.hust.edu.vn')
    renderApp('/tinh-hinh-cho-o?building=B6')
    await waitFor(() => expect(tables()).toHaveLength(2))
    expect(bodyRows(tables()[0])).toHaveLength(1)
    expect(urls).toEqual(['?building=B6'])
    const select = screen.getByLabelText('Tòa') as HTMLSelectElement
    expect(Array.from(select.options).map((o) => o.text)).toEqual(['Chưa chọn', 'B6'])
    await userEvent.setup().click(select)
    await waitFor(() => expect(Array.from(select.options).map((o) => o.text)).toEqual(['Chưa chọn', 'B5', 'B6', 'B9']))
    expect(urls).toEqual(['?building=B6', ''])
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
})
