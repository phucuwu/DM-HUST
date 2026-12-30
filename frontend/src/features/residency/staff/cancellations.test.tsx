import { fireEvent, screen, waitFor, within } from '@testing-library/react'
import { afterEach, beforeEach, describe, expect, it } from 'vitest'
import { addResidencyDemo, NO_SHOW, request, REQUEST_PENDING, RESERVED_AN, RESERVED_THAO, residencyData } from '../../../mocks/residency'
import { server } from '../../../mocks/server'
import { capture } from '../../housing/testUtils'
import { assignmentOf, inDialog, noDialog, open, refuse, rows } from '../testUtils'

beforeEach(addResidencyDemo)
afterEach(() => server.events.removeAllListeners())

const PATH = '/yeu-cau-huy-cho'
const REASON = 'Trả lời cho sinh viên (không bắt buộc)'

describe('US-S2-F24-007 decide cancellations', () => {
  it('AC-S2-F24-007-01 lists pending requests first and filters by status', async () => {
    const box = capture('GET', /^\/api\/cancellation-requests$/)
    const { user } = open(PATH)
    const pending = residencyData.requests.find((r) => r.id === REQUEST_PENDING)!
    expect(await screen.findByText(pending.reason)).toBeInTheDocument()
    expect(rows()).toHaveLength(1)
    expect(within(rows()[0]).getByRole('link')).toHaveAttribute('href', `/luu-tru/${RESERVED_THAO}`)
    expect(rows()[0]).toHaveTextContent('B5 · Tầng 3 · Phòng 305')
    expect(box.url!.searchParams.get('status')).toBe('PENDING')
    await user.click(screen.getByRole('button', { name: 'Tất cả' }))
    await waitFor(() => expect(rows()).toHaveLength(2))
    expect(box.url!.searchParams.has('status')).toBe(false)
    // Oldest first, and only the pending one can be decided.
    expect(rows()[0]).toHaveTextContent('Muốn đổi phòng')
    expect(screen.getAllByRole('button', { name: 'Chấp nhận' })).toHaveLength(1)
  })

  it('AC-S2-F24-007-01 AC-S2-F24-007-02 approves after saying what happens', async () => {
    const box = capture('POST', /\/approve$/)
    const { user } = open(PATH)
    await user.click(await screen.findByRole('button', { name: 'Chấp nhận' }))
    expect(inDialog().getByText(/sẽ bị hủy và hồ sơ đăng ký không quay lại hàng chờ/)).toBeInTheDocument()
    await user.click(inDialog().getByRole('button', { name: 'Chấp nhận' }))
    expect(await screen.findByText('Đã chấp nhận yêu cầu và hủy chỗ.')).toBeInTheDocument()
    expect(box.url!.pathname).toBe(`/api/cancellation-requests/${REQUEST_PENDING}/approve`)
    expect(box.body).toEqual({})
    expect(await screen.findByText('Không có yêu cầu hủy chỗ nào.')).toBeInTheDocument()
    expect(assignmentOf(RESERVED_THAO).status).toBe('CANCELLED')
  })

  it('AC-S2-F24-007-02 rejects with an optional reason of at most 1000 characters', async () => {
    const box = capture('POST', /\/reject$/)
    const { user } = open(PATH)
    await user.click(await screen.findByRole('button', { name: 'Từ chối' }))
    expect(inDialog().getByText(/vẫn giữ chỗ và có thể xin hủy lại/)).toBeInTheDocument()
    fireEvent.change(inDialog().getByLabelText(REASON), { target: { value: 'a'.repeat(1001) } })
    await user.click(inDialog().getByRole('button', { name: 'Từ chối' }))
    expect(inDialog().getByLabelText(REASON)).toBeInvalid()
    expect(box.url).toBeUndefined()
    fireEvent.change(inDialog().getByLabelText(REASON), { target: { value: 'Hãy chờ đến ngày nhận phòng' } })
    await user.click(inDialog().getByRole('button', { name: 'Từ chối' }))
    expect(await screen.findByText('Đã từ chối yêu cầu hủy chỗ.')).toBeInTheDocument()
    expect(box.body).toEqual({ reason: 'Hãy chờ đến ngày nhận phòng' })
  })

  it('AC-S2-F24-007-02 goes back a page after deciding the last request of a page', async () => {
    residencyData.requests = Array.from({ length: 21 }, (_, i) => request(RESERVED_THAO, { id: `r-${i}`, submittedAt: new Date(Date.now() - (30 - i) * 60_000).toISOString() }))
    const { user, app } = open(`${PATH}?page=1`)
    await user.click(await screen.findByRole('button', { name: 'Từ chối' }))
    await user.click(inDialog().getByRole('button', { name: 'Từ chối' }))
    await waitFor(() => expect(rows()).toHaveLength(20))
    expect(app.location()).toBe(PATH)
    expect(screen.getByText('Đã từ chối yêu cầu hủy chỗ.')).toBeInTheDocument()
  })

  it('AC-S2-F24-007-03 cancels an assignment with a reason', async () => {
    const box = capture('POST', /\/cancel$/)
    const { user } = open(`/luu-tru/${NO_SHOW}`)
    await user.click(await screen.findByRole('button', { name: 'Hủy chỗ' }))
    await user.click(inDialog().getByRole('button', { name: 'Hủy chỗ' }))
    expect(inDialog().getByLabelText('Lý do')).toBeInvalid()
    expect(box.url).toBeUndefined()
    fireEvent.change(inDialog().getByLabelText('Lý do'), { target: { value: 'Không đến nhận phòng' } })
    await user.click(inDialog().getByRole('button', { name: 'Hủy chỗ' }))
    expect(await screen.findByText('Đã hủy chỗ.')).toBeInTheDocument()
    expect(box.body).toEqual({ reason: 'Không đến nhận phòng' })
    expect(await screen.findByText('Nhân viên hủy')).toBeInTheDocument()
  })

  it('AC-S2-F24-007-03 offers the request instead of a cancellation while one is pending', async () => {
    open(`/luu-tru/${RESERVED_THAO}`)
    expect(await screen.findByRole('link', { name: 'Xem yêu cầu hủy chỗ' })).toHaveAttribute('href', PATH)
    expect(screen.queryByRole('button', { name: 'Hủy chỗ' })).not.toBeInTheDocument()
  })

  it.each(['CANCELLATION_REQUEST_STATE_CONFLICT', 'ASSIGNMENT_STATE_CONFLICT'])('AC-S2-F24-007-04 explains %s and reloads the requests', async (code) => {
    refuse('post', '/api/cancellation-requests/:id/approve', code)
    const { user } = open(PATH)
    await user.click(await screen.findByRole('button', { name: 'Chấp nhận' }))
    residencyData.requests = []
    await user.click(inDialog().getByRole('button', { name: 'Chấp nhận' }))
    expect(await screen.findByRole('alert')).not.toHaveTextContent(/server text|Có lỗi xảy ra/)
    await noDialog()
    expect(await screen.findByText('Không có yêu cầu hủy chỗ nào.')).toBeInTheDocument()
  })

  it.each(['ASSIGNMENT_STATE_CONFLICT', 'CANCELLATION_REQUEST_PENDING', 'EFFECTIVE_TIME_IN_FUTURE', 'EFFECTIVE_TIME_OUT_OF_ORDER'])('AC-S2-F24-007-04 explains %s for a cancellation by staff', async (code) => {
    refuse('post', '/api/room-assignments/:id/cancel', code)
    const { user } = open(`/luu-tru/${RESERVED_AN}`)
    await user.click(await screen.findByRole('button', { name: 'Hủy chỗ' }))
    fireEvent.change(inDialog().getByLabelText('Lý do'), { target: { value: 'Trùng' } })
    await user.click(inDialog().getByRole('button', { name: 'Hủy chỗ' }))
    const alert = await screen.findByRole('alert')
    expect(alert).not.toHaveTextContent(/server text|Có lỗi xảy ra/)
    expect(within(alert).queryAllByRole('link', { name: 'Xem yêu cầu hủy chỗ' })).toHaveLength(code === 'CANCELLATION_REQUEST_PENDING' ? 1 : 0)
    await noDialog()
  })
})
