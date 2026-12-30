import { fireEvent, screen, within } from '@testing-library/react'
import { afterEach, beforeEach, describe, expect, it } from 'vitest'
import { day } from '../../../mocks/applications'
import { ROOM_B5_402 } from '../../../mocks/housing'
import { addResidencyDemo, residencyData, STAY_AN } from '../../../mocks/residency'
import { server } from '../../../mocks/server'
import { capture } from '../../housing/testUtils'
import { fact, inDialog, open, refuse } from '../testUtils'

beforeEach(addResidencyDemo)
afterEach(() => server.events.removeAllListeners())

const send = async (user: ReturnType<typeof open>['user']) => user.click(inDialog().getByRole('button', { name: 'Chuyển phòng' }))
async function start() {
  const opened = open(`/luu-tru/${STAY_AN}`)
  await opened.user.click(await screen.findByRole('button', { name: 'Chuyển phòng' }))
  const option = await inDialog().findByRole('option', { name: /402/ })
  return { ...opened, option }
}
async function fill(user: ReturnType<typeof open>['user'], option: HTMLElement) {
  await user.selectOptions(inDialog().getByLabelText('Phòng'), option)
  fireEvent.change(inDialog().getByLabelText('Lý do'), { target: { value: 'Phòng cũ sửa chữa' } })
}

describe('US-S2-F24-008 transfer a resident', () => {
  it('AC-S2-F24-008-01 moves the resident and opens the new assignment', async () => {
    const box = capture('POST', /\/transfer$/)
    const { user, option, app } = await start()
    // The current room is not offered.
    expect(inDialog().queryByRole('option', { name: /305/ })).not.toBeInTheDocument()
    await fill(user, option)
    fireEvent.change(inDialog().getByLabelText('Ngày kết thúc mới (không bắt buộc)'), { target: { value: day(20) } })
    await send(user)
    expect(await screen.findByText(/Đã chuyển phòng/)).toBeInTheDocument()
    expect(box.body).toEqual({ targetRoomId: ROOM_B5_402, reason: 'Phòng cũ sửa chữa', revisedExpectedEndDate: day(20) })
    const created = residencyData.assignments[residencyData.assignments.length - 1]
    expect(app.location()).toBe(`/luu-tru/${created.id}`)
    expect(within(fact('Lượt ở trước') as HTMLElement).getByRole('link')).toHaveAttribute('href', `/luu-tru/${STAY_AN}`)
  })

  it('AC-S2-F24-008-02 checks the room, the reason and the end date before sending', async () => {
    const box = capture('POST', /\/transfer$/)
    const { user, option } = await start()
    await send(user)
    expect(inDialog().getByLabelText('Lý do')).toBeInvalid()
    fireEvent.change(inDialog().getByLabelText('Lý do'), { target: { value: 'Đổi phòng' } })
    await send(user)
    expect(inDialog().getByLabelText('Phòng')).toBeInvalid()
    await user.selectOptions(inDialog().getByLabelText('Phòng'), option)
    const end = inDialog().getByLabelText('Ngày kết thúc mới (không bắt buộc)')
    fireEvent.change(end, { target: { value: day(31) } })
    await send(user)
    expect(end).toBeInvalid()
    expect(inDialog().getByText('Ngày mới không được muộn hơn ngày kết thúc hiện tại.')).toBeInTheDocument()
    expect(box.url).toBeUndefined()
  })

  it.each([
    ['TRANSFER_TARGET_INVALID', 409],
    ['ROOM_NOT_ALLOCATABLE', 409],
    ['ROOM_CAPACITY_EXCEEDED', 409],
    ['STUDENT_ASSIGNMENT_OVERLAP', 409],
    ['REVISED_END_INVALID', 409],
    ['ASSIGNMENT_STATE_CONFLICT', 409],
    ['EFFECTIVE_TIME_IN_FUTURE', 409],
    ['EFFECTIVE_TIME_OUT_OF_ORDER', 409],
    ['NOT_FOUND', 404],
  ])('AC-S2-F24-008-03 explains %s, keeps the input and says the resident has not moved', async (code, status) => {
    refuse('post', '/api/room-assignments/:id/transfer', code, status)
    const { user, option } = await start()
    await fill(user, option)
    await send(user)
    const alert = await inDialog().findByRole('alert')
    expect(alert).toHaveTextContent('Sinh viên vẫn đang ở phòng hiện tại.')
    expect(alert).not.toHaveTextContent(/server text|Có lỗi xảy ra/)
    expect(inDialog().getByLabelText('Lý do')).toHaveValue('Phòng cũ sửa chữa')
    expect(inDialog().getByLabelText('Phòng')).toHaveValue(ROOM_B5_402)
  })
})
