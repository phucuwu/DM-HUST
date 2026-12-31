import { screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { http, HttpResponse } from 'msw'
import { afterEach, describe, expect, it } from 'vitest'
import { rentHistory } from '../../mocks/fixtures'
import { server } from '../../mocks/server'
import { signInAs } from '../../mocks/state'
import { renderApp } from '../../test/renderApp'
import { setLanguage } from '../../shared/language'
import { vi } from '../../shared/messages.vi'
import { capture } from './testUtils'

afterEach(() => server.events.removeAllListeners())

const rows = () => within(screen.getByRole('table')).getAllByRole('row').slice(1)

describe('US-S1-F10-001 room rent and capacity history', () => {
  it('AC-S1-F10-001-02 shows all filtered capacity rows on request and returns to the same page', async () => {
    setLanguage('en')
    const entries = Array.from({ length: 51 }, (_, i) => ({
      building: 'B5', floor: 3, roomNumber: `C${i}`, roomType: null, effectiveFrom: '2025-09-01T00:00:00+07:00', beds: 4,
    }))
    server.use(
      http.get('/api/occupancy/capacity-history', () =>
        HttpResponse.json({ success: true, data: { source: 'SYNTHETIC_DEV_ONLY', entries }, message: null }),
      ),
    )
    signInAs('ha.pt@ktx.hust.edu.vn')
    const path = '/lich-su-phong?tab=capacity&building=B5&page=1'
    const app = renderApp(path)
    const user = userEvent.setup()
    const toggle = await screen.findByRole('checkbox', { name: 'Show all rows for search and printing' })
    expect(rows()).toHaveLength(1)
    await user.click(toggle)
    expect(rows()).toHaveLength(51)
    expect(screen.queryByRole('navigation', { name: 'Pagination' })).not.toBeInTheDocument()
    expect(app.location()).toBe(path)
    await user.click(toggle)
    expect(rows()).toHaveLength(1)
    expect(screen.getByText('C50')).toBeInTheDocument()
  })

  it('AC-S1-F10-001-01 pages in server order and resets the page when switching tabs', async () => {
    const entries = Array.from({ length: 52 }, (_, i) => ({ ...rentHistory.entries[0], roomNumber: `R${52 - i}` }))
    server.use(
      http.get('/api/occupancy/rent-history', () => HttpResponse.json({ success: true, data: { ...rentHistory, entries }, message: null })),
    )
    signInAs('ha.pt@ktx.hust.edu.vn')
    const app = renderApp('/lich-su-phong?building=B5')
    const user = userEvent.setup()
    expect(await screen.findByText('R52')).toBeInTheDocument()
    expect(rows()).toHaveLength(50)
    expect(screen.queryByText('R2')).not.toBeInTheDocument()
    await user.click(screen.getByRole('button', { name: 'Trang sau' }))
    expect(rows().map((row) => row.children[2].textContent)).toEqual(['R2', 'R1'])
    expect(app.location()).toBe('/lich-su-phong?building=B5&page=1')
    await user.click(screen.getByRole('tab', { name: 'Sức chứa' }))
    expect(await screen.findByText('305')).toBeInTheDocument()
    expect(app.location()).toBe('/lich-su-phong?building=B5&tab=capacity')
  })

  it('AC-S1-F10-001-01 lists rent entries in server order with dates, rent and the upcoming label', async () => {
    signInAs('ha.pt@ktx.hust.edu.vn')
    renderApp('/lich-su-phong')
    await waitFor(() => expect(rows()).toHaveLength(4))
    expect(within(rows()[0]).getByText(/300\.000\s?đ/)).toBeInTheDocument()
    expect(within(rows()[0]).getByText('01/09/2025')).toBeInTheDocument()
    expect(within(rows()[3]).getByText('Sắp áp dụng')).toBeInTheDocument()
    expect(within(rows()[0]).queryByText('Sắp áp dụng')).not.toBeInTheDocument()
  })

  it('AC-S1-F10-001-02 shows capacity entries on the capacity tab', async () => {
    signInAs('huy.dq@ktx.hust.edu.vn')
    const app = renderApp('/lich-su-phong')
    await waitFor(() => expect(rows()).toHaveLength(4))
    await userEvent.setup().click(screen.getByRole('tab', { name: 'Sức chứa' }))
    await waitFor(() => expect(rows()).toHaveLength(3))
    expect(screen.getByRole('columnheader', { name: 'Số giường' })).toBeInTheDocument()
    expect(within(rows()[2]).getByText('Sắp áp dụng')).toBeInTheDocument()
    expect(app.location()).toBe('/lich-su-phong?tab=capacity')
  })

  it('AC-S1-F10-001-03 filters by a building from the unfiltered history and keeps it in the URL', async () => {
    const box = capture('GET', /^\/api\/occupancy\/rent-history$/)
    const urls: string[] = []
    server.events.on('request:start', ({ request }) => {
      const url = new URL(request.url)
      if (request.method === 'GET' && url.pathname === '/api/occupancy/rent-history') urls.push(url.search)
    })
    signInAs('ha.pt@ktx.hust.edu.vn')
    const app = renderApp('/lich-su-phong')
    await waitFor(() => expect(rows()).toHaveLength(4))
    const select = screen.getByLabelText('Tòa') as HTMLSelectElement
    expect(Array.from(select.options).map((o) => o.text)).toEqual(['Chưa chọn', 'B5', 'B6'])
    await userEvent.setup().selectOptions(select, 'B6')
    await waitFor(() => expect(rows()).toHaveLength(2))
    expect(box.url?.searchParams.get('building')).toBe('B6')
    expect(app.location()).toBe('/lich-su-phong?building=B6')
    expect(urls).toEqual(['', '?building=B6'])
  })

  it('AC-S1-F10-001-03 reuses loaded tabs without unfiltered double-fetches and drops everything on exit', async () => {
    const calls: string[] = []
    server.events.on('request:start', ({ request }) => {
      const url = new URL(request.url)
      if (request.method === 'GET' && /^\/api\/occupancy\/(rent|capacity)-history$/.test(url.pathname)) {
        calls.push(`${url.pathname}${url.search}`)
      }
    })
    signInAs('ha.pt@ktx.hust.edu.vn')
    const app = renderApp('/lich-su-phong?building=B6')
    const user = userEvent.setup()
    await waitFor(() => expect(rows()).toHaveLength(2))
    expect(calls).toEqual(['/api/occupancy/rent-history?building=B6'])
    await user.click(screen.getByRole('tab', { name: 'Sức chứa' }))
    await waitFor(() => expect(rows()).toHaveLength(2))
    expect(calls).toEqual(['/api/occupancy/rent-history?building=B6', '/api/occupancy/capacity-history?building=B6'])
    await user.click(screen.getByRole('tab', { name: vi.housing.history.rent }))
    await waitFor(() => expect(screen.getByRole('columnheader', { name: vi.housing.field.monthlyRent })).toBeInTheDocument())
    expect(calls).toEqual(['/api/occupancy/rent-history?building=B6', '/api/occupancy/capacity-history?building=B6'])
    const select = screen.getByLabelText('Tòa') as HTMLSelectElement
    await user.click(select)
    await waitFor(() => expect(Array.from(select.options).map((o) => o.text)).toEqual(['Chưa chọn', 'B5', 'B6']))
    expect(calls).toEqual([
      '/api/occupancy/rent-history?building=B6',
      '/api/occupancy/capacity-history?building=B6',
      '/api/occupancy/rent-history',
    ])
    await user.click(screen.getAllByRole('link', { name: vi.housing.nav.buildings })[0])
    await waitFor(() => expect(app.location()).toBe('/toa-nha'))
    await waitFor(() => expect(app.queryClient.getQueryCache().findAll({ queryKey: ['room-history'] })).toHaveLength(0))
  })

  it('AC-S1-F10-001-01 marks upcoming UTC Z and offset timestamps accurately', async () => {
    const entries = [
      { building: 'B5', floor: 3, roomNumber: '301', roomType: 'Phòng 8 người', effectiveFrom: '2025-08-31T17:00:00Z', monthlyRentVnd: 300000 },
      { building: 'B5', floor: 3, roomNumber: '302', roomType: 'Phòng 8 người', effectiveFrom: '2099-01-01T00:00:00Z', monthlyRentVnd: 400000 },
      { building: 'B5', floor: 3, roomNumber: '303', roomType: 'Phòng 8 người', effectiveFrom: '2025-09-01T00:00:00+07:00', monthlyRentVnd: 350000 },
      { building: 'B5', floor: 3, roomNumber: '304', roomType: 'Phòng 8 người', effectiveFrom: '2099-01-01T00:00:00+07:00', monthlyRentVnd: 450000 },
    ]
    server.use(
      http.get('/api/occupancy/rent-history', () => HttpResponse.json({ success: true, data: { source: 'LIVE', entries }, message: null })),
    )
    signInAs('ha.pt@ktx.hust.edu.vn')
    renderApp('/lich-su-phong')
    await waitFor(() => expect(rows()).toHaveLength(4))
    expect(within(rows()[0]).queryByText('Sắp áp dụng')).not.toBeInTheDocument()
    expect(within(rows()[1]).getByText('Sắp áp dụng')).toBeInTheDocument()
    expect(within(rows()[2]).queryByText('Sắp áp dụng')).not.toBeInTheDocument()
    expect(within(rows()[3]).getByText('Sắp áp dụng')).toBeInTheDocument()
  })

  it('AC-S1-F10-001-04 labels sample data, says when unavailable and shows an empty message', async () => {
    signInAs('ha.pt@ktx.hust.edu.vn')
    const first = renderApp('/lich-su-phong')
    expect(await screen.findByText('Dữ liệu mẫu')).toBeInTheDocument()
    first.unmount()
    server.use(
      http.get('/api/occupancy/rent-history', () => HttpResponse.json({ success: true, data: { source: 'UNAVAILABLE', entries: [] }, message: null })),
    )
    const second = renderApp('/lich-su-phong')
    expect(await screen.findByText('Chưa có dữ liệu chỗ ở.')).toBeInTheDocument()
    second.unmount()
    server.use(
      http.get('/api/occupancy/rent-history', () => HttpResponse.json({ success: true, data: { source: 'SYNTHETIC_DEV_ONLY', entries: [] }, message: null })),
    )
    renderApp('/lich-su-phong')
    expect(await screen.findByText('Không có dữ liệu.')).toBeInTheDocument()
  })

  it('AC-S1-F10-001-05 is closed to roles without the history grants', async () => {
    for (const email of ['lan.vt@ktx.hust.edu.vn', 'tung.hv@ktx.hust.edu.vn', 'long.bd@ktx.hust.edu.vn', 'an.nv213001@sis.hust.edu.vn']) {
      signInAs(email)
      const app = renderApp('/lich-su-phong')
      expect(await screen.findByText('Bạn không có quyền xem trang này')).toBeInTheDocument()
      expect(screen.queryByRole('link', { name: 'Lịch sử phòng' })).not.toBeInTheDocument()
      app.unmount()
    }
  })

  it('AC-S1-F10-001-05 keeps no copy of the history after the page is left', async () => {
    signInAs('ha.pt@ktx.hust.edu.vn')
    const app = renderApp('/lich-su-phong')
    await waitFor(() => expect(rows()).toHaveLength(4))
    const history = () => app.queryClient.getQueryCache().findAll({ queryKey: ['room-history'] })
    expect(history()).not.toHaveLength(0)
    await userEvent.setup().click(screen.getAllByRole('link', { name: vi.housing.nav.buildings })[0])
    await waitFor(() => expect(app.location()).toBe('/toa-nha'))
    await waitFor(() => expect(history()).toHaveLength(0))
  })
})
