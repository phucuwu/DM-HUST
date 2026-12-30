import { fireEvent, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { http, HttpResponse } from 'msw'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { APP_APPEALED, APP_REJECTED, APPEAL_PENDING_ID, applicationData, at } from '../../../mocks/applications'
import { server } from '../../../mocks/server'
import { signInAs } from '../../../mocks/state'
import { renderApp } from '../../../test/renderApp'
import { capture, dialog } from '../../housing/testUtils'

afterEach(() => server.events.removeAllListeners())

const references = () => screen.getAllByRole('link', { name: /^APP-/ }).map((l) => l.textContent)

function open(email = 'huy.dq@ktx.hust.edu.vn') {
  signInAs(email)
  const app = renderApp('/khieu-nai')
  return { app, user: userEvent.setup() }
}

describe('US-S2-F18-007 decide appeals', () => {
  it('AC-S2-F18-007-01 lists the appeals by status, oldest first', async () => {
    const first = applicationData.appeals[0]
    applicationData.appeals.push(
      { ...first, id: 'older', applicationId: APP_REJECTED, reference: 'APP-2026-000001', filedAt: at(-9) },
      { ...first, id: 'done', reference: 'APP-2026-000009', status: 'DISMISSED', decisionNote: 'Không có giấy tờ mới', decidedAt: at(0) },
    )
    const box = capture('GET', /^\/api\/appeals$/)
    const { user } = open()
    await waitFor(() => expect(references()).toEqual(['APP-2026-000001', 'APP-2026-000005']))
    expect(box.url!.searchParams.get('status')).toBe('PENDING')
    await user.click(screen.getByRole('button', { name: 'Bị bác' }))
    expect(await screen.findByText('Không có giấy tờ mới')).toBeInTheDocument()
    expect(references()).toEqual(['APP-2026-000009'])
    expect(screen.queryByRole('button', { name: 'Chấp nhận' })).not.toBeInTheDocument()
  })

  it('AC-S2-F18-007-01 shows the empty and error states, and 403 for other roles', async () => {
    applicationData.appeals = []
    const first = open()
    expect(await screen.findByText('Không có khiếu nại nào.')).toBeInTheDocument()
    first.app.unmount()
    server.use(http.get('/api/appeals', () => HttpResponse.error()))
    const second = open()
    expect(await screen.findByText('Không tải được dữ liệu')).toBeInTheDocument()
    second.app.unmount()
    open('ha.pt@ktx.hust.edu.vn')
    expect(await screen.findByText('Bạn không có quyền xem trang này')).toBeInTheDocument()
  })

  it('AC-S2-F18-007-01 upholds with points and an optional note, saying that it is final', async () => {
    const box = capture('POST', /\/uphold$/)
    const { user } = open()
    await user.click(await screen.findByRole('button', { name: 'Chấp nhận' }))
    expect(await screen.findByRole('group', { name: 'Điểm: Khuyết tật' })).toBeInTheDocument()
    const box1 = within(dialog())
    expect(box1.getByText(/Quyết định này là cuối cùng/)).toBeInTheDocument()
    expect(box1.queryByRole('group', { name: 'Điểm: Hoàn cảnh khó khăn' })).not.toBeInTheDocument()
    await user.click(box1.getByRole('button', { name: 'Chấp nhận' }))
    expect(box1.getByText('Hãy chọn điểm.')).toBeInTheDocument()
    expect(box.url).toBeUndefined()
    await user.click(box1.getByLabelText('1 điểm (đủ giấy tờ)'))
    await user.click(box1.getByRole('checkbox'))
    await user.click(box1.getByRole('button', { name: 'Chấp nhận' }))
    expect(await screen.findByText('Đã chấp nhận khiếu nại.')).toBeInTheDocument()
    expect(await screen.findByText('Không có khiếu nại nào.')).toBeInTheDocument()
    expect(box.url!.pathname).toBe(`/api/appeals/${APPEAL_PENDING_ID}/uphold`)
    expect(box.body).toEqual({ disabilityPoint: 1, hardshipPoint: 0, evidenceRefs: [expect.objectContaining({ version: 1 })], decisionNote: null })
    expect(applicationData.applications.find((a) => a.id === APP_APPEALED)!.status).toBe('APPROVED')
  })

  it('AC-S2-F18-007-01 dismisses only with a note of at most 1000 characters', async () => {
    const box = capture('POST', /\/dismiss$/)
    const { user } = open()
    await user.click(await screen.findByRole('button', { name: 'Bác' }))
    const box1 = within(dialog())
    expect(box1.getByText(/Quyết định này là cuối cùng/)).toBeInTheDocument()
    const field = box1.getByLabelText('Trả lời cho sinh viên')
    await user.click(box1.getByRole('button', { name: 'Bác' }))
    expect(field).toHaveAccessibleDescription('Không được để trống.')
    fireEvent.change(field, { target: { value: 'a'.repeat(1001) } })
    await user.click(box1.getByRole('button', { name: 'Bác' }))
    expect(field).toBeInvalid()
    expect(box.url).toBeUndefined()
    fireEvent.change(field, { target: { value: 'Chưa có giấy tờ mới' } })
    await user.click(box1.getByRole('button', { name: 'Bác' }))
    expect(await screen.findByText('Đã bác khiếu nại.')).toBeInTheDocument()
    expect(box.body).toEqual({ decisionNote: 'Chưa có giấy tờ mới' })
  })

  it.each([
    ['APPEAL_DECIDED', /đã được xử lý/],
    ['STUDENT_NOT_STUDYING', /không còn đang học/],
  ])('AC-S2-F18-007-02 explains %s and reloads the list', async (code, message) => {
    server.use(
      http.post('/api/appeals/:id/uphold', () => HttpResponse.json({ success: false, data: null, error: { code, message: 'server text', details: [] } }, { status: 409 })),
    )
    const { user } = open()
    await user.click(await screen.findByRole('button', { name: 'Chấp nhận' }))
    await user.click(await screen.findByLabelText('0 điểm'))
    applicationData.appeals[0].status = 'DISMISSED'
    await user.click(within(dialog()).getByRole('button', { name: 'Chấp nhận' }))
    expect(await screen.findByRole('alert')).toHaveTextContent(message)
    expect(await screen.findByText('Không có khiếu nại nào.')).toBeInTheDocument()
    expect(screen.queryByText('server text')).not.toBeInTheDocument()
  })

  it('AC-S2-F18-007-03 lists and downloads the files of an appeal, or says there are none', async () => {
    const names: string[] = []
    URL.createObjectURL = vi.fn(() => 'blob:mock')
    URL.revokeObjectURL = vi.fn()
    const click = vi.spyOn(HTMLAnchorElement.prototype, 'click').mockImplementation(function (this: HTMLAnchorElement) {
      names.push(this.download)
    })
    const first = open()
    await first.user.click(await screen.findByRole('button', { name: 'Xem giấy tờ kèm theo' }))
    const files = within(await screen.findByRole('group', { name: 'Giấy tờ kèm theo' }))
    expect(files.getAllByRole('listitem')).toHaveLength(2)
    await first.user.click(files.getByRole('button', { name: 'Tải về giấy tờ 2 (JPG)' }))
    await waitFor(() => expect(names).toEqual(['APP-2026-000005-2.jpg']))
    click.mockRestore()

    server.use(http.get('/api/appeals/:id/files/:fileId', () => HttpResponse.error()))
    await first.user.click(files.getByRole('button', { name: 'Tải về giấy tờ 1 (PDF)' }))
    expect(await files.findByRole('alert')).toBeInTheDocument()
    first.app.unmount()

    applicationData.appealFiles = {}
    const second = open()
    await second.user.click(await screen.findByRole('button', { name: 'Xem giấy tờ kèm theo' }))
    expect(await screen.findByText('Sinh viên không gửi giấy tờ kèm theo.')).toBeInTheDocument()
  })
})
