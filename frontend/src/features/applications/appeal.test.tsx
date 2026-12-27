import { fireEvent, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { http, HttpResponse } from 'msw'
import { afterAll, afterEach, beforeAll, describe, expect, it, vi } from 'vitest'
import { APP_REJECTED, applicationData } from '../../mocks/applications'
import { server } from '../../mocks/server'
import { signInAs } from '../../mocks/state'
import { useNativeForms } from '../../test/nativeForms'
import { renderApp } from '../../test/renderApp'
import { capture, dialog } from '../housing/testUtils'

beforeAll(useNativeForms)
afterAll(() => vi.unstubAllGlobals())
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

  const pdf = (name: string) => new File(['%PDF-1.4'], name, { type: 'application/pdf' })
  const attach = (files: File[]) => fireEvent.change(within(dialog()).getByLabelText('Thêm giấy tờ', { selector: 'input' }), { target: { files } })

  it('AC-S2-F18-004-03 sends the chosen files with the reason', async () => {
    const user = openPage()
    await user.click(await screen.findByRole('button', { name: 'Khiếu nại' }))
    const box = within(dialog())
    attach([pdf('a.pdf'), pdf('b.pdf')])
    attach([pdf('c.pdf')])
    await user.click(box.getByRole('button', { name: 'Bỏ tệp b.pdf' }))
    expect(box.getAllByRole('listitem').map((l) => l.textContent)).toEqual(['a.pdf1 KB', 'c.pdf1 KB'])
    await user.type(box.getByLabelText('Lý do khiếu nại'), 'Em bổ sung')
    await user.click(box.getByRole('button', { name: 'Gửi khiếu nại' }))
    expect(await screen.findByText('Đang chờ xử lý')).toBeInTheDocument()
    const sent = applicationData.appeals.find((a) => a.applicationId === APP_REJECTED)!
    expect(sent.reason).toBe('Em bổ sung')
    expect(applicationData.appealFiles[sent.id]).toHaveLength(2)
  })

  it('AC-S2-F18-004-03 refuses a sixth file and a bad one', async () => {
    const user = openPage()
    await user.click(await screen.findByRole('button', { name: 'Khiếu nại' }))
    const box = within(dialog())
    attach(['1', '2', '3', '4', '5', '6'].map(pdf))
    expect(box.getByRole('alert')).toHaveTextContent('Chỉ được gửi tối đa 5 tệp.')
    attach([new File(['x'], 'a.docx', { type: 'application/msword' })])
    expect(box.getByRole('alert')).toHaveTextContent('Chỉ nhận tệp PDF, JPG hoặc PNG.')
    expect(box.queryAllByRole('listitem')).toHaveLength(0)
    attach(['1', '2', '3', '4', '5'].map(pdf))
    expect(box.queryByRole('alert')).not.toBeInTheDocument()
    expect(box.getByRole('button', { name: 'Thêm giấy tờ' })).toBeDisabled()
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
