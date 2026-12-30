import { screen, waitFor, within } from '@testing-library/react'
import { http, HttpResponse } from 'msw'
import { afterEach, describe, expect, it } from 'vitest'
import { server } from '../../mocks/server'
import { signInAs } from '../../mocks/state'
import { countCalls } from '../../test/helpers'
import { renderApp } from '../../test/renderApp'

afterEach(() => server.events.removeAllListeners())

describe('US-S1-F06-004 staff home', () => {
  it('AC-S1-F06-004-04 greets the user and lists the roles; Finance sees no block', async () => {
    const profiles = countCalls('/api/student-profiles')
    const corrections = countCalls('/api/correction-requests')
    signInAs('lan.vt@ktx.hust.edu.vn')
    renderApp('/')
    expect(await screen.findByText('Xin chào, Vũ Thị Lan')).toBeInTheDocument()
    expect(screen.getByText((_, el) => el?.tagName === 'P' && el.textContent === 'Vai trò: Nhân viên tài chính')).toBeInTheDocument()
    expect(screen.queryByText('Hồ sơ sinh viên chờ duyệt')).not.toBeInTheDocument()
    expect(profiles.value + corrections.value).toBe(0)
  })

  it('AC-S1-F06-004-06 shows the pending profile count to Accommodation Staff, beside the building totals', async () => {
    const corrections = countCalls('/api/correction-requests')
    signInAs('huy.dq@ktx.hust.edu.vn')
    renderApp('/')
    const block = (await screen.findByText('Hồ sơ sinh viên chờ duyệt')).closest('a')!
    expect(await within(block).findByText('1')).toBeInTheDocument()
    expect(screen.getByText('Tình hình chỗ ở các tòa được giao')).toBeInTheDocument()
    expect(corrections.value).toBe(0)
  })

  it('AC-S1-F06-004-06 is not shown to a Housing Manager', async () => {
    const profiles = countCalls('/api/student-profiles')
    signInAs('ha.pt@ktx.hust.edu.vn')
    renderApp('/')
    expect(await screen.findByText('Xin chào, Phạm Thu Hà')).toBeInTheDocument()
    expect(screen.queryByText('Hồ sơ sinh viên chờ duyệt')).not.toBeInTheDocument()
    expect(profiles.value).toBe(0)
  })

  it('AC-S1-F06-004-07 shows the open correction request count to a System Administrator only', async () => {
    const profiles = countCalls('/api/student-profiles')
    signInAs('long.bd@ktx.hust.edu.vn')
    renderApp('/')
    expect(await screen.findByText('Yêu cầu sửa hồ sơ chờ xử lý')).toBeInTheDocument()
    expect(await screen.findByText('1')).toBeInTheDocument()
    await waitFor(() => expect(profiles.value).toBe(0))
  })

  it('AC-S1-F06-004-08 shows building totals to Accommodation Staff, labelled as sample data, null as a dash', async () => {
    signInAs('huy.dq@ktx.hust.edu.vn')
    renderApp('/')
    const block = (await screen.findByText('Tình hình chỗ ở các tòa được giao')).closest('section')!
    expect(await within(block).findByText('Dữ liệu mẫu')).toBeInTheDocument()
    const b9 = (await within(block).findByText('B9')).closest('tr')!
    expect(within(b9).getByText('400')).toBeInTheDocument()
    expect(within(b9).getByText('—')).toBeInTheDocument()
  })

  it('AC-S1-F06-004-08 says when the occupancy source is unavailable', async () => {
    server.use(
      http.get('/api/occupancy', () =>
        HttpResponse.json({ success: true, data: { reference: '2026-11-25T08:00:00+07:00', source: 'UNAVAILABLE', rooms: [], buildings: [] }, message: null }),
      ),
    )
    signInAs('huy.dq@ktx.hust.edu.vn')
    renderApp('/')
    expect(await screen.findByText('Chưa có dữ liệu chỗ ở.')).toBeInTheDocument()
    expect(screen.queryByText('Dữ liệu mẫu')).not.toBeInTheDocument()
  })

  it('AC-S1-F06-004-08 is not shown to roles without Accommodation Staff', async () => {
    const calls = countCalls('/api/occupancy')
    signInAs('long.bd@ktx.hust.edu.vn')
    renderApp('/')
    await screen.findByText('Yêu cầu sửa hồ sơ chờ xử lý')
    expect(screen.queryByText('Tình hình chỗ ở các tòa được giao')).not.toBeInTheDocument()
    expect(calls.value).toBe(0)
  })
})
