import { fireEvent, screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { http, HttpResponse } from 'msw'
import { afterEach, describe, expect, it } from 'vitest'
import { applicationData, INTAKE_OPEN } from '../../mocks/applications'
import { server } from '../../mocks/server'
import { signInAs } from '../../mocks/state'
import { formatDate } from '../../shared/format'
import { renderApp } from '../../test/renderApp'
import { capture } from '../housing/testUtils'

afterEach(() => server.events.removeAllListeners())

const AN = 'an.nv213001@sis.hust.edu.vn'
const CHAU = 'chau.lm214502@sis.hust.edu.vn'
const open = () => applicationData.intakes.find((i) => i.id === INTAKE_OPEN)!

async function openForm() {
  signInAs(AN)
  const app = renderApp('/dot-dang-ky')
  const user = userEvent.setup()
  await user.click(await screen.findByRole('button', { name: 'Nộp hồ sơ' }))
  return { user, app }
}

describe('US-S2-F18-001 apply to an open intake', () => {
  it('AC-S2-F18-001-01 lists the published intakes and says that applying guarantees nothing', async () => {
    signInAs(AN)
    renderApp('/dot-dang-ky')
    const name = await screen.findByRole('heading', { name: open().name })
    const card = within(name.closest('li')!)
    expect(screen.getByText('Nộp hồ sơ không bảo đảm có chỗ ở.')).toBeInTheDocument()
    expect(card.getByText('Đang mở')).toBeInTheDocument()
    expect(card.getByText(`${formatDate(open().stayStart!)} đến ${formatDate(open().stayEnd!)}`)).toBeInTheDocument()
    expect(card.getByText(open().eligibilityText!)).toBeInTheDocument()
    expect(card.getByText(/Sổ hộ nghèo/)).toBeInTheDocument()
    // Only the open one can be applied to; the draft is not shown.
    expect(screen.getAllByRole('button', { name: 'Nộp hồ sơ' })).toHaveLength(1)
    expect(screen.queryByText('Học kỳ 1 năm học 2027-2028')).not.toBeInTheDocument()
  })

  it('AC-S2-F18-001-01 links to the application already sent instead of offering another', async () => {
    signInAs(CHAU)
    renderApp('/dot-dang-ky')
    // One application in the open intake and one in the closed intake.
    expect(await screen.findAllByRole('link', { name: 'Xem hồ sơ' })).toHaveLength(2)
    expect(screen.queryByRole('button', { name: 'Nộp hồ sơ' })).not.toBeInTheDocument()
  })

  it('AC-S2-F18-001-01 shows an empty and an error state', async () => {
    applicationData.intakes = []
    signInAs(AN)
    const first = renderApp('/dot-dang-ky')
    expect(await screen.findByText('Chưa có đợt đăng ký nào.')).toBeInTheDocument()
    first.unmount()
    server.use(http.get('/api/me/intakes', () => HttpResponse.error()))
    renderApp('/dot-dang-ky')
    expect(await screen.findByText('Không tải được dữ liệu')).toBeInTheDocument()
  })

  it('AC-S2-F18-001-02 submits and opens the new application with its reference', async () => {
    const box = capture('POST', /^\/api\/me\/applications$/)
    const { user, app } = await openForm()
    await user.type(screen.getByLabelText('Nguyện vọng'), 'Gần thư viện')
    await user.click(screen.getByLabelText('Tôi có hoàn cảnh khó khăn'))
    expect(screen.getByText(/Giấy tờ cần có: Sổ hộ nghèo/)).toBeInTheDocument()
    await user.click(screen.getByLabelText('Tôi cam đoan thông tin trên là đúng.'))
    await user.click(screen.getByRole('button', { name: 'Nộp hồ sơ' }))

    expect(await screen.findByRole('heading', { level: 1, name: /^APP-2026-\d{6}$/ })).toBeInTheDocument()
    expect(screen.getByText('Đã nộp hồ sơ.')).toBeInTheDocument()
    expect(app.location()).toMatch(/^\/ho-so-dang-ky\/.+/)
    expect(box.body).toEqual({
      intakeId: INTAKE_OPEN,
      stayStart: open().stayStart,
      stayEnd: open().stayEnd,
      preferences: 'Gần thư viện',
      claimsDisability: false,
      claimsHardship: true,
      declarationAccepted: true,
    })
  })

  it('AC-S2-F18-001-03 shows each error at its field and sends nothing', async () => {
    const box = capture('POST', /^\/api\/me\/applications$/)
    const { user } = await openForm()
    fireEvent.change(screen.getByLabelText('Ở từ ngày'), { target: { value: '2027-06-02' } })
    fireEvent.change(screen.getByLabelText('Ở đến ngày'), { target: { value: '2027-06-01' } })
    fireEvent.change(screen.getByLabelText('Nguyện vọng'), { target: { value: 'a'.repeat(501) } })
    await user.click(screen.getByRole('button', { name: 'Nộp hồ sơ' }))
    expect(screen.getByLabelText('Ở đến ngày')).toHaveAccessibleDescription('Ngày kết thúc phải từ ngày bắt đầu trở đi.')
    expect(screen.getByLabelText('Nguyện vọng')).toHaveAccessibleDescription('Tối đa 500 ký tự.')
    expect(screen.getByText('Hãy xác nhận cam đoan trước khi nộp.')).toBeInTheDocument()
    expect(box.url).toBeUndefined()
  })

  it.each([
    ['INTAKE_NOT_OPEN', 'Đợt đăng ký không trong thời gian nhận hồ sơ.', 'The intake is not accepting applications now.'],
    ['STUDENT_NOT_ELIGIBLE', /chưa đủ điều kiện/, /not eligible/],
    ['STAY_OUTSIDE_INTAKE', /phải nằm trong thời gian ở/, /must be inside the stay period/],
    ['APPLICATION_ACTIVE_EXISTS', /đã có một hồ sơ/, /already have an application/],
    ['ASSIGNMENT_STAY_OVERLAP', /trùng với thời gian bạn đã được xếp phòng/, /overlaps a room/],
    ['EVIDENCE_REQUIRED', /chưa có giấy tờ cho diện ưu tiên/, /no document for the priority category/],
    ['APPEAL_PENDING', /khiếu nại chờ xử lý/, /appeal waiting/],
  ])('AC-S2-F18-001-04 explains %s in both languages and keeps the input', async (code, vietnamese, english) => {
    server.use(
      http.post('/api/me/applications', () =>
        HttpResponse.json({ success: false, data: null, error: { code, message: 'server text', details: [] } }, { status: 409 }),
      ),
    )
    const { user } = await openForm()
    await user.type(screen.getByLabelText('Nguyện vọng'), 'Tầng thấp')
    await user.click(screen.getByLabelText('Tôi cam đoan thông tin trên là đúng.'))
    await user.click(screen.getByRole('button', { name: 'Nộp hồ sơ' }))
    expect(await screen.findByRole('alert')).toHaveTextContent(vietnamese)
    expect(screen.queryByText('server text')).not.toBeInTheDocument()
    await user.click(screen.getByRole('button', { name: /Nguyễn Văn An|an\.nv/ }))
    await user.click(screen.getByRole('button', { name: 'English' }))
    expect(screen.getByRole('alert')).toHaveTextContent(english)
    expect(screen.getByLabelText('Preferences')).toHaveValue('Tầng thấp')
  })

  it('AC-S2-F18-001-04 puts VALIDATION_FAILED details at their fields', async () => {
    server.use(
      http.post('/api/me/applications', () =>
        HttpResponse.json(
          { success: false, data: null, error: { code: 'VALIDATION_FAILED', message: 'x', details: [{ field: 'stayEnd', code: 'INVALID', message: 'x' }] } },
          { status: 400 },
        ),
      ),
    )
    const { user } = await openForm()
    await user.click(screen.getByLabelText('Tôi cam đoan thông tin trên là đúng.'))
    await user.click(screen.getByRole('button', { name: 'Nộp hồ sơ' }))
    expect(await screen.findByText('Giá trị không hợp lệ.')).toBeInTheDocument()
    expect(screen.getByLabelText('Ở đến ngày')).toHaveAccessibleDescription('Giá trị không hợp lệ.')
  })
})
