import { fireEvent, screen, waitFor } from '@testing-library/react'
import { http, HttpResponse } from 'msw'
import { afterEach, beforeEach, describe, expect, it } from 'vitest'
import { addResidencyDemo, RESERVED_AN, RESERVED_THAO, residencyData, STAY_AN } from '../../../mocks/residency'
import { server } from '../../../mocks/server'
import { fromLocalInput, toLocalInput } from '../../../shared/format'
import { capture } from '../../housing/testUtils'
import { assignmentOf, inDialog, noDialog, open, refuse } from '../testUtils'

beforeEach(() => {
  addResidencyDemo()
  residencyData.requests = []
})
afterEach(() => server.events.removeAllListeners())

const send = async (user: ReturnType<typeof open>['user']) => user.click(inDialog().getByRole('button', { name: 'Ghi nhận phòng' }))
const start = async (id = RESERVED_THAO) => {
  const { user } = open(`/luu-tru/${id}`)
  await user.click(await screen.findByRole('button', { name: 'Ghi nhận phòng' }))
  return user
}

describe('US-S2-F24-005 record a check-in', () => {
  it('AC-S2-F24-005-01 records the check-in now, without a time', async () => {
    const box = capture('POST', /\/check-in$/)
    const user = await start()
    await send(user)
    expect(await screen.findByText('Đã ghi nhận phòng.')).toBeInTheDocument()
    expect(box.body).toEqual({})
    expect(await screen.findByRole('button', { name: 'Ghi trả phòng' })).toBeInTheDocument()
    expect(screen.getByText('Đang ở')).toBeInTheDocument()
  })

  it('AC-S2-F24-005-01 sends another arrival time entered in Vietnam time', async () => {
    const box = capture('POST', /\/check-in$/)
    const user = await start()
    await user.click(inDialog().getByLabelText('Thời điểm khác'))
    const field = inDialog().getByLabelText('Ngày giờ (giờ Việt Nam)')
    fireEvent.change(field, { target: { value: '' } })
    await send(user)
    expect(field).toHaveAccessibleDescription('Không được để trống.')
    expect(box.url).toBeUndefined()
    const local = toLocalInput(new Date(Date.now() - 3_600_000).toISOString())
    fireEvent.change(field, { target: { value: local } })
    await send(user)
    expect(await screen.findByText('Đã ghi nhận phòng.')).toBeInTheDocument()
    expect(box.body).toEqual({ effectiveAt: fromLocalInput(local) })
  })

  it('AC-S2-F24-005-02 says when the check-in was already recorded', async () => {
    const user = await start()
    Object.assign(assignmentOf(RESERVED_THAO), { status: 'CHECKED_IN', checkedInAt: new Date().toISOString() })
    await send(user)
    expect(await screen.findByText(/đã được ghi từ trước/)).toBeInTheDocument()
    expect(screen.queryByText('Đã ghi nhận phòng.')).not.toBeInTheDocument()
  })

  it('AC-S2-F24-005-03 warns that the stay in another room ends', async () => {
    const box = capture('GET', /^\/api\/room-assignments$/)
    await start(RESERVED_AN)
    expect(await inDialog().findByText(/Sinh viên đang ở B5 · Tầng 3 · Phòng 305/)).toBeInTheDocument()
    expect(box.url!.searchParams.get('studentAccountId')).toBe(assignmentOf(STAY_AN).student.accountId)
    expect(box.url!.searchParams.get('status')).toBe('CHECKED_IN')
  })

  it('AC-S2-F24-005-03 says when the other stay could not be looked up, and still allows the check-in', async () => {
    server.use(http.get('/api/room-assignments', () => HttpResponse.json({ success: false, data: null, error: { code: 'INTERNAL_ERROR', message: '', details: [] } }, { status: 500 })))
    const user = await start()
    await waitFor(() => expect(inDialog().getByText(/Chưa kiểm tra được/)).toBeInTheDocument(), { timeout: 10_000 })
    await send(user)
    expect(await screen.findByText('Đã ghi nhận phòng.')).toBeInTheDocument()
  }, 15_000)

  it.each([
    ['CHECK_IN_TIME_CONFLICT', /thời điểm khác/],
    ['ARRIVAL_OUTSIDE_RESERVATION', /./],
    ['ROOM_UNAVAILABLE_FOR_ARRIVAL', /./],
    ['OVERSTAY_CONFLICT', /Người ở trước chưa trả phòng/],
    ['STUDENT_ASSIGNMENT_OVERLAP', /./],
    ['ASSIGNMENT_STATE_CONFLICT', /./],
    ['EFFECTIVE_TIME_IN_FUTURE', /./],
    ['EFFECTIVE_TIME_OUT_OF_ORDER', /./],
  ])('AC-S2-F24-005-04 explains %s and reloads the assignment', async (code, message) => {
    refuse('post', '/api/room-assignments/:id/check-in', code)
    const user = await start()
    Object.assign(assignmentOf(RESERVED_THAO), { status: 'CANCELLED' })
    await send(user)
    const alert = await screen.findByRole('alert')
    expect(alert).toHaveTextContent(message)
    expect(alert).not.toHaveTextContent(/server text|Có lỗi xảy ra/)
    await noDialog()
    expect(await screen.findByText('Đã hủy chỗ')).toBeInTheDocument()
  })

  it('AC-S2-F24-005-04 links a pending cancellation to the requests', async () => {
    refuse('post', '/api/room-assignments/:id/check-in', 'CHECK_IN_PENDING_CANCELLATION')
    const user = await start()
    await send(user)
    expect(await screen.findByText(/Sinh viên đang xin hủy chỗ này\. Hãy quyết định/)).toBeInTheDocument()
    expect(screen.getByRole('link', { name: 'Xem yêu cầu hủy chỗ' })).toHaveAttribute('href', '/yeu-cau-huy-cho')
  })

  it('AC-S2-F24-005-04 returns to the list when the assignment is gone', async () => {
    const user = await start()
    residencyData.assignments = residencyData.assignments.filter((a) => a.id !== RESERVED_THAO)
    await send(user)
    expect(await screen.findByRole('heading', { level: 1, name: 'Lưu trú' })).toBeInTheDocument()
    expect(screen.getByText(/không còn thuộc tòa bạn phụ trách/)).toBeInTheDocument()
  })

  it('AC-S2-F24-005-04 keeps the dialog open to try again when the backend was busy', async () => {
    refuse('post', '/api/room-assignments/:id/check-in', 'CONCURRENT_RETRY')
    const user = await start()
    await send(user)
    expect(await inDialog().findByRole('alert')).toBeInTheDocument()
    server.resetHandlers()
    await send(user)
    expect(await screen.findByText('Đã ghi nhận phòng.')).toBeInTheDocument()
  })

  it('AC-S2-F24-005-04 says that the outcome is unknown when no answer arrives', async () => {
    server.use(http.post('/api/room-assignments/:id/check-in', () => HttpResponse.error()))
    const user = await start()
    await send(user)
    expect(await screen.findByText(/Không nhận được trả lời/)).toBeInTheDocument()
    await noDialog()
  })
})
