import { screen, waitFor } from '@testing-library/react'
import { afterEach, describe, expect, it } from 'vitest'
import { server } from '../../mocks/server'
import { signInAs } from '../../mocks/state'
import { countCalls } from '../../test/helpers'
import { renderApp } from '../../test/renderApp'

afterEach(() => server.events.removeAllListeners())

describe('US-S1-F06-004 staff home', () => {
  it('AC-S1-F06-004-04 greets the user and lists the roles; Finance sees no block', async () => {
    const profiles = countCalls('/api/student-profiles')
    const corrections = countCalls('/api/admin/correction-requests')
    signInAs('lan.vt@ktx.hust.edu.vn')
    renderApp('/')
    expect(await screen.findByText('Xin chào, Vũ Thị Lan')).toBeInTheDocument()
    expect(screen.getByText((_, el) => el?.tagName === 'P' && el.textContent === 'Vai trò: Nhân viên tài chính')).toBeInTheDocument()
    expect(screen.queryByText('Hồ sơ sinh viên chờ duyệt')).not.toBeInTheDocument()
    expect(profiles.value + corrections.value).toBe(0)
  })

  it('AC-S1-F06-004-06 shows the pending profile count to a Housing Manager only', async () => {
    const corrections = countCalls('/api/admin/correction-requests')
    signInAs('ha.pt@ktx.hust.edu.vn')
    renderApp('/')
    expect(await screen.findByText('Hồ sơ sinh viên chờ duyệt')).toBeInTheDocument()
    expect(await screen.findByText('7')).toBeInTheDocument()
    expect(corrections.value).toBe(0)
  })

  it('AC-S1-F06-004-07 shows the open correction request count to a System Administrator only', async () => {
    const profiles = countCalls('/api/student-profiles')
    signInAs('long.bd@ktx.hust.edu.vn')
    renderApp('/')
    expect(await screen.findByText('Yêu cầu sửa hồ sơ chờ xử lý')).toBeInTheDocument()
    expect(await screen.findByText('3')).toBeInTheDocument()
    await waitFor(() => expect(profiles.value).toBe(0))
  })
})
