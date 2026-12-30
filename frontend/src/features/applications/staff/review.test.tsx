import { fireEvent, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { http, HttpResponse } from 'msw'
import { afterEach, describe, expect, it } from 'vitest'
import { APP_APPEALED, APP_APPROVED, APP_SUBMITTED, applicationData, INTAKE_CLOSED } from '../../../mocks/applications'
import { server } from '../../../mocks/server'
import { signInAs } from '../../../mocks/state'
import { renderApp } from '../../../test/renderApp'
import { capture, dialog } from '../../housing/testUtils'

afterEach(() => server.events.removeAllListeners())

const find = (id: string) => applicationData.applications.find((a) => a.id === id)!
const references = () => screen.getAllByRole('link', { name: /^APP-/ }).map((l) => l.textContent)

function open(path: string, email = 'huy.dq@ktx.hust.edu.vn') {
  signInAs(email)
  const app = renderApp(path)
  return { app, user: userEvent.setup() }
}

describe('US-S2-F18-006 review applications', () => {
  it('AC-S2-F18-006-01 filters by status and intake, oldest submission first', async () => {
    const box = capture('GET', /^\/api\/applications$/)
    const { user } = open('/xet-duyet')
    expect(await screen.findByRole('link', { name: find(APP_SUBMITTED).reference })).toBeInTheDocument()
    expect(references()).toHaveLength(1)
    expect(box.url!.searchParams.get('status')).toBe('SUBMITTED')
    expect(screen.getByText('20214502')).toBeInTheDocument()

    await user.click(screen.getByRole('button', { name: 'Tất cả' }))
    await waitFor(() => expect(references()).toEqual(['APP-2026-000005', 'APP-2026-000003', 'APP-2026-000001', 'APP-2026-000004', 'APP-2026-000002']))
    expect(box.url!.searchParams.has('status')).toBe(false)

    await user.selectOptions(screen.getByLabelText('Đợt đăng ký'), INTAKE_CLOSED)
    await waitFor(() => expect(references()).toEqual(['APP-2026-000005', 'APP-2026-000003', 'APP-2026-000001']))
    expect(box.url!.searchParams.get('intakeId')).toBe(INTAKE_CLOSED)
  })

  it('AC-S2-F18-006-01 pages the list; a new filter starts at the first page', async () => {
    const seed = find(APP_SUBMITTED)
    applicationData.applications = Array.from({ length: 21 }, (_, i) => ({ ...seed, id: `x-${i}`, reference: `APP-2026-1${String(i).padStart(5, '0')}` }))
    const { user, app } = open('/xet-duyet?page=1')
    await waitFor(() => expect(references()).toEqual(['APP-2026-100020']))
    await user.click(screen.getByRole('button', { name: 'Đã duyệt' }))
    expect(await screen.findByText('Không có hồ sơ nào.')).toBeInTheDocument()
    expect(app.location()).toBe('/xet-duyet?status=APPROVED')
  })

  it('AC-S2-F18-006-01 shows an error state, and 403 for other roles', async () => {
    server.use(http.get('/api/applications', () => HttpResponse.error()))
    const first = open('/xet-duyet')
    expect(await screen.findByText('Không tải được dữ liệu')).toBeInTheDocument()
    first.app.unmount()
    open('/xet-duyet', 'ha.pt@ktx.hust.edu.vn')
    expect(await screen.findByText('Bạn không có quyền xem trang này')).toBeInTheDocument()
  })

  it('AC-S2-F18-006-01 opens one with its revisions, reviews and appeal', async () => {
    find(APP_APPEALED).reviews[0].decidedBy = null
    open(`/xet-duyet/${APP_APPEALED}`)
    expect(await screen.findByRole('heading', { level: 1, name: find(APP_APPEALED).reference })).toBeInTheDocument()
    expect(screen.getByText('Không đủ giấy tờ')).toBeInTheDocument()
    expect(screen.getByText(/Tự động từ chối khi hết hạn xét duyệt/)).toBeInTheDocument()
    expect(screen.getByText(/Phiên bản 1 ·/)).toBeInTheDocument()
    expect(screen.queryByText('Điểm ưu tiên')).not.toBeInTheDocument()
    expect(screen.getByText(/bổ sung giấy xác nhận khuyết tật/)).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Duyệt' })).not.toBeInTheDocument()
  })

  it('AC-S2-F18-006-02 approves with a point for each claimed category only', async () => {
    const box = capture('POST', /\/approve$/)
    const { user } = open(`/xet-duyet/${APP_SUBMITTED}`)
    await user.click(await screen.findByRole('button', { name: 'Duyệt' }))
    const box1 = within(dialog())
    expect(await box1.findByRole('group', { name: 'Điểm: Hoàn cảnh khó khăn' })).toBeInTheDocument()
    expect(box1.queryByRole('group', { name: 'Điểm: Khuyết tật' })).not.toBeInTheDocument()
    await user.click(box1.getByRole('button', { name: 'Duyệt' }))
    expect(box1.getByText('Hãy chọn điểm.')).toBeInTheDocument()
    expect(box.url).toBeUndefined()
    await user.click(box1.getByLabelText('1 điểm (đủ giấy tờ)'))
    await user.click(box1.getByRole('checkbox'))
    await user.click(box1.getByRole('button', { name: 'Duyệt' }))
    expect(await screen.findByText('Đã duyệt hồ sơ.')).toBeInTheDocument()
    expect(box.body).toEqual({ revision: 1, disabilityPoint: 0, hardshipPoint: 1, evidenceRefs: [expect.objectContaining({ version: 2 })] })
    expect(await screen.findByText('1/2 (Khuyết tật 0, Hoàn cảnh khó khăn 1)')).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Duyệt' })).not.toBeInTheDocument()
  })

  it('AC-S2-F18-006-02 rejects with a reason of at most 1000 characters', async () => {
    Object.assign(find(APP_SUBMITTED), { status: 'UNDER_REVIEW', revision: 3 })
    const box = capture('POST', /\/reject$/)
    const { user } = open(`/xet-duyet/${APP_SUBMITTED}`)
    await user.click(await screen.findByRole('button', { name: 'Từ chối' }))
    const field = within(dialog()).getByLabelText('Lý do từ chối')
    const confirm = within(dialog()).getByRole('button', { name: 'Từ chối' })
    await user.click(confirm)
    expect(field).toHaveAccessibleDescription('Không được để trống.')
    fireEvent.change(field, { target: { value: 'a'.repeat(1001) } })
    await user.click(confirm)
    expect(field).toBeInvalid()
    expect(box.url).toBeUndefined()
    fireEvent.change(field, { target: { value: 'Thiếu sổ hộ nghèo' } })
    await user.click(confirm)
    expect(await screen.findByText('Đã từ chối hồ sơ.')).toBeInTheDocument()
    expect(box.body).toEqual({ revision: 3, reason: 'Thiếu sổ hộ nghèo' })
    expect(await screen.findByText('Thiếu sổ hộ nghèo')).toBeInTheDocument()
  })

  it.each([
    ['APPLICATION_REVISION_CHANGED', /Hồ sơ vừa thay đổi/],
    ['STUDENT_NOT_STUDYING', /không còn đang học/],
    ['REVIEW_CLOSED', /Đã hết hạn xét duyệt/],
    ['APPLICATION_STATE_CONFLICT', /không cho phép thao tác này/],
  ])('AC-S2-F18-006-03 explains %s and reloads the application', async (code, message) => {
    find(APP_SUBMITTED).claimsHardship = false
    server.use(
      http.post('/api/applications/:id/approve', () => HttpResponse.json({ success: false, data: null, error: { code, message: 'server text', details: [] } }, { status: 409 })),
    )
    const { user } = open(`/xet-duyet/${APP_SUBMITTED}`)
    await user.click(await screen.findByRole('button', { name: 'Duyệt' }))
    find(APP_SUBMITTED).preferences = 'Nguyện vọng mới'
    await user.click(within(dialog()).getByRole('button', { name: 'Duyệt' }))
    expect(await screen.findByRole('alert')).toHaveTextContent(message)
    expect(await screen.findByText('Nguyện vọng mới')).toBeInTheDocument()
    expect(screen.queryByText('server text')).not.toBeInTheDocument()
  })

  it('AC-S2-F18-006-02 offers no decision on a decided application', async () => {
    open(`/xet-duyet/${APP_APPROVED}`)
    await screen.findByRole('heading', { level: 1, name: find(APP_APPROVED).reference })
    expect(screen.queryByRole('button', { name: /^(Duyệt|Từ chối)$/ })).not.toBeInTheDocument()
  })
})
