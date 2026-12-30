import { fireEvent, screen, within } from '@testing-library/react'
import { afterEach, beforeEach, describe, expect, it } from 'vitest'
import { at } from '../../../mocks/applications'
import { addResidencyDemo, event, EVENT_CHECK_IN_AN, LEFT_AN, NO_SHOW, residencyData, STAY_AN } from '../../../mocks/residency'
import { server } from '../../../mocks/server'
import { formatDateTime, fromLocalInput, toLocalInput } from '../../../shared/format'
import { capture } from '../../housing/testUtils'
import { assignmentOf, inDialog, open, refuse } from '../testUtils'

beforeEach(addResidencyDemo)
afterEach(() => server.events.removeAllListeners())

const history = () => within(screen.getByRole('region', { name: 'Lịch sử' }))
const reason = (value: string) => fireEvent.change(inDialog().getByLabelText('Lý do'), { target: { value } })

describe('US-S2-F24-011 correct a recorded event', () => {
  it('AC-S2-F24-011-01 corrects the time and shows the old and the new one', async () => {
    const box = capture('POST', /\/corrections$/)
    const old = assignmentOf(STAY_AN).checkedInAt!
    const { user } = open(`/luu-tru/${STAY_AN}`)
    await user.click(await screen.findByRole('button', { name: 'Sửa thời điểm' }))
    const field = inDialog().getByLabelText('Thời điểm đúng (giờ Việt Nam)')
    expect(field).toHaveValue(toLocalInput(old))
    const local = toLocalInput(at(-88))
    fireEvent.change(field, { target: { value: local } })
    reason('Ghi nhầm ngày')
    await user.click(inDialog().getByRole('button', { name: 'Sửa thời điểm' }))
    expect(await screen.findByText('Đã sửa thời điểm.')).toBeInTheDocument()
    expect(box.url!.pathname).toBe(`/api/residency-events/${EVENT_CHECK_IN_AN}/corrections`)
    expect(box.body).toEqual({ correctedEffectiveAt: fromLocalInput(local), reason: 'Ghi nhầm ngày' })
    expect(await history().findByText(`Thời điểm: ${formatDateTime(old)} → ${formatDateTime(fromLocalInput(local))}`)).toBeInTheDocument()
  })

  it('AC-S2-F24-011-01 sends nothing while the time is unchanged', async () => {
    const box = capture('POST', /\/corrections$/)
    const { user } = open(`/luu-tru/${STAY_AN}`)
    await user.click(await screen.findByRole('button', { name: 'Sửa thời điểm' }))
    reason('Ghi nhầm')
    await user.click(inDialog().getByRole('button', { name: 'Sửa thời điểm' }))
    expect(inDialog().getByText('Thời điểm mới giống thời điểm đang ghi.')).toBeInTheDocument()
    expect(box.url).toBeUndefined()
  })

  it('AC-S2-F24-011-02 reverses a check-in and keeps the original event', async () => {
    const box = capture('POST', /\/reversal$/)
    const { user } = open(`/luu-tru/${STAY_AN}`)
    await user.click(await screen.findByRole('button', { name: 'Đảo sự kiện' }))
    expect(inDialog().getByText(/Sự kiện gốc vẫn còn trong lịch sử/)).toBeInTheDocument()
    expect(inDialog().queryByText(/Cả hai phòng/)).not.toBeInTheDocument()
    reason('Ghi nhầm người')
    await user.click(inDialog().getByRole('button', { name: 'Đảo sự kiện' }))
    expect(await screen.findByText('Đã đảo sự kiện.')).toBeInTheDocument()
    expect(box.body).toEqual({ reason: 'Ghi nhầm người' })
    expect(await history().findByText('Đảo sự kiện: Nhận phòng')).toBeInTheDocument()
    expect(history().getByText('Nhận phòng')).toBeInTheDocument()
    expect(history().getByText('Trạng thái: Đang ở → Đã xếp phòng')).toBeInTheDocument()
    // A reversed event is not offered again.
    expect(history().queryByRole('button')).not.toBeInTheDocument()
  })

  it('AC-S2-F24-011-02 says that both rooms change for a transfer', async () => {
    residencyData.events = [event({ id: STAY_AN }, 'TRANSFERRED_IN', at(-89))]
    const { user } = open(`/luu-tru/${STAY_AN}`)
    await user.click(await screen.findByRole('button', { name: 'Đảo sự kiện' }))
    expect(inDialog().getByText(/Cả hai phòng của lần chuyển này đều thay đổi/)).toBeInTheDocument()
  })

  it('AC-S2-F24-011-02 offers only a reversal for a cancellation, and nothing for an allocation', async () => {
    Object.assign(assignmentOf(NO_SHOW), { status: 'CANCELLED' })
    residencyData.events.push(event({ id: NO_SHOW }, 'CANCELLED', at(-1)))
    open(`/luu-tru/${NO_SHOW}`)
    expect(await screen.findAllByRole('button', { name: 'Đảo sự kiện' })).toHaveLength(1)
    expect(screen.queryByRole('button', { name: 'Sửa thời điểm' })).not.toBeInTheDocument()
  })

  it.each([
    ['CORRECTION_UNCHANGED', 409, /giống thời điểm đang ghi/],
    ['RESIDENCY_EVENT_NOT_CORRECTABLE', 409, /không sửa hoặc đảo được/],
    ['ARRIVAL_OUTSIDE_RESERVATION', 409, /./],
    ['REVISED_END_INVALID', 409, /./],
    ['ROOM_CAPACITY_EXCEEDED', 409, /./],
    ['STUDENT_ASSIGNMENT_OVERLAP', 409, /./],
    ['EFFECTIVE_TIME_IN_FUTURE', 409, /./],
    ['EFFECTIVE_TIME_OUT_OF_ORDER', 409, /./],
    ['NOT_FOUND', 404, /không còn tồn tại/],
  ])('AC-S2-F24-011-03 explains %s in the dialog and changes nothing', async (code, status, message) => {
    refuse('post', '/api/residency-events/:id/corrections', code, status)
    const { user } = open(`/luu-tru/${STAY_AN}`)
    await user.click(await screen.findByRole('button', { name: 'Sửa thời điểm' }))
    fireEvent.change(inDialog().getByLabelText('Thời điểm đúng (giờ Việt Nam)'), { target: { value: toLocalInput(at(-80)) } })
    reason('Ghi nhầm')
    await user.click(inDialog().getByRole('button', { name: 'Sửa thời điểm' }))
    const alert = await inDialog().findByRole('alert')
    expect(alert).toHaveTextContent(message)
    expect(alert).not.toHaveTextContent(/server text|Có lỗi xảy ra/)
    expect(inDialog().getByLabelText('Lý do')).toHaveValue('Ghi nhầm')
  })

  it('AC-S2-F24-011-03 says to reverse the later event first', async () => {
    const { user } = open(`/luu-tru/${LEFT_AN}`)
    const checkIn = (await screen.findByText('Nhận phòng', { selector: 'p' })).closest('li')!
    await user.click(within(checkIn).getByRole('button', { name: 'Đảo sự kiện' }))
    reason('Ghi nhầm')
    await user.click(inDialog().getByRole('button', { name: 'Đảo sự kiện' }))
    expect(await inDialog().findByText('Đã có sự kiện mới hơn. Hãy đảo sự kiện mới hơn trước.')).toBeInTheDocument()
  })
})
