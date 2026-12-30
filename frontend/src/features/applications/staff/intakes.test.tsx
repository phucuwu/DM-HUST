import { fireEvent, screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { http, HttpResponse } from 'msw'
import { afterEach, describe, expect, it } from 'vitest'
import { applicationData, at, day, INTAKE_DRAFT, INTAKE_OPEN, INTAKE_UPCOMING } from '../../../mocks/applications'
import { server } from '../../../mocks/server'
import { signInAs } from '../../../mocks/state'
import { formatDateTime } from '../../../shared/format'
import { renderApp } from '../../../test/renderApp'
import { capture, dialog } from '../../housing/testUtils'

afterEach(() => server.events.removeAllListeners())

const STAFF = 'huy.dq@ktx.hust.edu.vn'
const find = (id: string) => applicationData.intakes.find((i) => i.id === id)!

function open(path: string, email = STAFF) {
  signInAs(email)
  const app = renderApp(path)
  return { app, user: userEvent.setup() }
}

describe('US-S2-F18-005 manage intakes', () => {
  it('AC-S2-F18-005-01 lists the intakes with status and dates', async () => {
    open('/quan-ly-dot')
    const row = (await screen.findByRole('link', { name: find(INTAKE_OPEN).name })).closest('tr')!
    expect(within(row).getByText('Đã công bố')).toBeInTheDocument()
    expect(within(row).getByText(formatDateTime(find(INTAKE_OPEN).opensAt!))).toBeInTheDocument()
    expect(within(row).getByText(formatDateTime(find(INTAKE_OPEN).closesAt!))).toBeInTheDocument()
    expect(screen.getByText('Bản nháp')).toBeInTheDocument()
  })

  it('AC-S2-F18-005-01 shows the empty and error states, and 403 for other roles', async () => {
    applicationData.intakes = []
    const first = open('/quan-ly-dot')
    expect(await screen.findByText('Chưa có đợt đăng ký nào.')).toBeInTheDocument()
    first.app.unmount()
    server.use(http.get('/api/intakes', () => HttpResponse.error()))
    const second = open('/quan-ly-dot')
    expect(await screen.findByText('Không tải được dữ liệu')).toBeInTheDocument()
    second.app.unmount()
    open('/quan-ly-dot', 'ha.pt@ktx.hust.edu.vn')
    expect(await screen.findByText('Bạn không có quyền xem trang này')).toBeInTheDocument()
  })

  it('AC-S2-F18-005-01 creates a draft from a name only', async () => {
    const box = capture('POST', /^\/api\/intakes$/)
    const { user } = open('/quan-ly-dot')
    await screen.findByRole('link', { name: find(INTAKE_OPEN).name })
    await user.click(screen.getByRole('button', { name: 'Tạo đợt đăng ký' }))
    await user.click(screen.getByRole('button', { name: 'Lưu bản nháp' }))
    expect(screen.getByLabelText('Tên đợt đăng ký')).toHaveAccessibleDescription('Không được để trống.')
    expect(box.url).toBeUndefined()
    await user.type(screen.getByLabelText('Tên đợt đăng ký'), 'Học kỳ hè 2028')
    await user.click(screen.getByRole('button', { name: 'Lưu bản nháp' }))
    expect(await screen.findByRole('heading', { level: 1, name: 'Học kỳ hè 2028' })).toBeInTheDocument()
    expect(box.body).toMatchObject({ name: 'Học kỳ hè 2028', opensAt: null, documentRules: {} })
  })

  it('AC-S2-F18-005-01 edits a draft with its version, in Vietnam time, and checks the order of the dates', async () => {
    find(INTAKE_DRAFT).version = 3
    const box = capture('PATCH', /^\/api\/intakes\//)
    const { user } = open(`/quan-ly-dot/${INTAKE_DRAFT}`)
    await user.click(await screen.findByRole('button', { name: 'Sửa bản nháp' }))
    fireEvent.change(screen.getByLabelText('Mở nhận hồ sơ'), { target: { value: '2027-06-10T08:00' } })
    fireEvent.change(screen.getByLabelText('Đóng nhận hồ sơ'), { target: { value: '2027-06-01T17:00' } })
    await user.click(screen.getByRole('button', { name: 'Lưu bản nháp' }))
    expect(screen.getByLabelText('Đóng nhận hồ sơ')).toHaveAccessibleDescription('Phải sau lúc mở nhận hồ sơ.')
    expect(box.url).toBeUndefined()
    fireEvent.change(screen.getByLabelText('Đóng nhận hồ sơ'), { target: { value: '2027-06-20T17:00' } })
    fireEvent.change(screen.getByLabelText('Giấy tờ: Khuyết tật'), { target: { value: 'Giấy xác nhận khuyết tật\n\n Giấy khám ' } })
    await user.click(screen.getByRole('button', { name: 'Lưu bản nháp' }))
    expect(await screen.findByText('Đã lưu bản nháp.')).toBeInTheDocument()
    expect(box.body).toMatchObject({
      version: 3,
      opensAt: '2027-06-10T01:00:00.000Z',
      closesAt: '2027-06-20T10:00:00.000Z',
      documentRules: { DISABILITY: ['Giấy xác nhận khuyết tật', 'Giấy khám'] },
    })
    expect(await screen.findByText('08:00 10/06/2027')).toBeInTheDocument()
  })

  it('AC-S2-F18-005-02 publishes a draft with its version; a published intake cannot be edited', async () => {
    Object.assign(find(INTAKE_DRAFT), {
      opensAt: at(200),
      closesAt: at(220),
      stayStart: day(260),
      stayEnd: day(400),
      allocationClosesAt: at(245),
      documentRules: { DISABILITY: ['a'], FINANCIAL_HARDSHIP: ['b'] },
    })
    const box = capture('POST', /\/publish$/)
    const { user } = open(`/quan-ly-dot/${INTAKE_DRAFT}`)
    await user.click(await screen.findByRole('button', { name: 'Công bố' }))
    expect(box.url).toBeUndefined()
    await user.click(within(dialog()).getByRole('button', { name: 'Công bố' }))
    expect(await screen.findByText('Đã công bố đợt đăng ký.')).toBeInTheDocument()
    expect(await screen.findByText('Đã công bố')).toBeInTheDocument()
    expect(box.body).toEqual({ version: 1 })
    expect(screen.queryByRole('button', { name: 'Sửa bản nháp' })).not.toBeInTheDocument()
  })

  it('AC-S2-F18-005-02 cancels before opening, after confirming; an open intake offers no cancel', async () => {
    const box = capture('POST', /\/cancel$/)
    const { app, user } = open(`/quan-ly-dot/${INTAKE_UPCOMING}`)
    await user.click(await screen.findByRole('button', { name: 'Hủy đợt đăng ký' }))
    expect(box.url).toBeUndefined()
    await user.click(within(dialog()).getByRole('button', { name: 'Hủy đợt đăng ký' }))
    expect(await screen.findByText('Đã hủy')).toBeInTheDocument()
    expect(box.body).toEqual({ version: 1 })
    app.unmount()
    open(`/quan-ly-dot/${INTAKE_OPEN}`)
    await screen.findByRole('heading', { level: 1, name: find(INTAKE_OPEN).name })
    expect(screen.queryByRole('button', { name: /Hủy đợt|Sửa bản nháp|Công bố/ })).not.toBeInTheDocument()
  })

  it.each([
    ['INTAKE_INCOMPLETE', /còn thiếu thông tin bắt buộc/],
    ['INTAKE_PUBLISHED', /đã công bố nên không sửa được/],
    ['INTAKE_WINDOW_OVERLAP', /trùng với một đợt đăng ký khác/],
    ['INTAKE_VERSION_CHANGED', /vừa được người khác thay đổi/],
  ])('AC-S2-F18-005-03 explains %s when publishing', async (code, message) => {
    server.use(refuse('/api/intakes/:id/publish', code))
    const { user } = open(`/quan-ly-dot/${INTAKE_DRAFT}`)
    await user.click(await screen.findByRole('button', { name: 'Công bố' }))
    await user.click(within(dialog()).getByRole('button', { name: 'Công bố' }))
    expect(await screen.findByRole('alert')).toHaveTextContent(message)
    expect(screen.queryByText('server text')).not.toBeInTheDocument()
  })

  it.each([
    ['INTAKE_ALREADY_OPEN', /đã mở nên không hủy được/],
    ['INTAKE_NOT_PUBLISHED', /chưa công bố/],
  ])('AC-S2-F18-005-03 explains %s when cancelling', async (code, message) => {
    server.use(refuse('/api/intakes/:id/cancel', code))
    const { user } = open(`/quan-ly-dot/${INTAKE_UPCOMING}`)
    await user.click(await screen.findByRole('button', { name: 'Hủy đợt đăng ký' }))
    await user.click(within(dialog()).getByRole('button', { name: 'Hủy đợt đăng ký' }))
    expect(await screen.findByRole('alert')).toHaveTextContent(message)
  })

  it('AC-S2-F18-005-03 reloads the intake after a version change', async () => {
    const { user } = open(`/quan-ly-dot/${INTAKE_DRAFT}`)
    await user.click(await screen.findByRole('button', { name: 'Sửa bản nháp' }))
    Object.assign(find(INTAKE_DRAFT), { name: 'Tên do người khác sửa', version: 2 })
    await user.click(screen.getByRole('button', { name: 'Lưu bản nháp' }))
    expect(await screen.findByRole('heading', { level: 1, name: 'Tên do người khác sửa' })).toBeInTheDocument()
    expect(screen.getByRole('alert')).toHaveTextContent(/vừa được người khác thay đổi/)
    expect(screen.queryByLabelText('Tên đợt đăng ký')).not.toBeInTheDocument()
  })
})

const refuse = (path: string, code: string) =>
  http.post(path, () => HttpResponse.json({ success: false, data: null, error: { code, message: 'server text', details: [] } }, { status: 409 }))
