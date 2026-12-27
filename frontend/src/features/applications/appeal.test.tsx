import { fireEvent, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { http, HttpResponse } from 'msw'
import { afterEach, describe, expect, it } from 'vitest'
import { APP_REJECTED, applicationData } from '../../mocks/applications'
import { server } from '../../mocks/server'
import { signInAs } from '../../mocks/state'
import { renderApp } from '../../test/renderApp'
import { capture, dialog } from '../housing/testUtils'

afterEach(() => server.events.removeAllListeners())

const find = (id: string) => applicationData.applications.find((a) => a.id === id)!

function openPage() {
  signInAs('an.nv213001@sis.hust.edu.vn')
  renderApp(`/ho-so-dang-ky/${APP_REJECTED}`)
  return userEvent.setup()
}

describe('US-S2-F18-004 appeal a rejection', () => {
  it('AC-S2-F18-004-01 sends a reason and shows the appeal as pending', async () => {
    const box = capture('POST', /\/appeals$/)
    const user = openPage()
    await user.click(await screen.findByRole('button', { name: 'Khiếu nại' }))
    const field = within(dialog()).getByLabelText('Lý do khiếu nại')
    await user.click(within(dialog()).getByRole('button', { name: 'Gửi khiếu nại' }))
    expect(field).toHaveAccessibleDescription('Không được để trống.')
    fireEvent.change(field, { target: { value: 'a'.repeat(2001) } })
    await user.click(within(dialog()).getByRole('button', { name: 'Gửi khiếu nại' }))
    expect(field).toHaveAccessibleDescription('Tối đa 2000 ký tự.')
    expect(box.url).toBeUndefined()
    fireEvent.change(field, { target: { value: 'Em đã bổ sung giấy tờ' } })
    await user.click(within(dialog()).getByRole('button', { name: 'Gửi khiếu nại' }))
    expect(await screen.findByText('Đang chờ xử lý')).toBeInTheDocument()
    expect(box.body).toEqual({ reason: 'Em đã bổ sung giấy tờ' })
    expect(screen.queryByRole('button', { name: 'Khiếu nại' })).not.toBeInTheDocument()
  })

  it('AC-S2-F18-004-02 offers no appeal after the deadline', async () => {
    find(APP_REJECTED).reviews[0].appealOpenUntil = new Date(Date.now() - 1000).toISOString()
    openPage()
    await screen.findByRole('heading', { name: 'Hồ sơ bị từ chối.' })
    expect(screen.queryByRole('button', { name: 'Khiếu nại' })).not.toBeInTheDocument()
  })

  it.each([
    ['APPEAL_WINDOW_CLOSED', 'Đã hết hạn khiếu nại.'],
    ['APPEAL_EXISTS', 'Quyết định này đã có khiếu nại.'],
  ])('AC-S2-F18-004-02 explains %s and reloads', async (code, message) => {
    server.use(
      http.post('/api/me/applications/:id/appeals', () =>
        HttpResponse.json({ success: false, data: null, error: { code, message: 'server text', details: [] } }, { status: 409 }),
      ),
    )
    const user = openPage()
    await user.click(await screen.findByRole('button', { name: 'Khiếu nại' }))
    await user.type(within(dialog()).getByLabelText('Lý do khiếu nại'), 'Lý do')
    const reload = capture('GET', /^\/api\/me\/applications\/[^/]+$/)
    await user.click(within(dialog()).getByRole('button', { name: 'Gửi khiếu nại' }))
    expect(await screen.findByRole('alert')).toHaveTextContent(message)
    await waitFor(() => expect(reload.url).toBeDefined())
  })
})
