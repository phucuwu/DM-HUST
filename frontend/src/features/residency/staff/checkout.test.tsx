import { fireEvent, screen } from '@testing-library/react'
import { afterEach, beforeEach, describe, expect, it } from 'vitest'
import { addResidencyDemo, OVERSTAY, STAY_AN } from '../../../mocks/residency'
import { server } from '../../../mocks/server'
import { capture } from '../../housing/testUtils'
import { assignmentOf, inDialog, noDialog, open, refuse } from '../testUtils'

beforeEach(addResidencyDemo)
afterEach(() => server.events.removeAllListeners())

const send = async (user: ReturnType<typeof open>['user']) => user.click(inDialog().getByRole('button', { name: 'Ghi trả phòng' }))
const start = async (id = OVERSTAY) => {
  const opened = open(`/luu-tru/${id}`)
  await opened.user.click(await screen.findByRole('button', { name: 'Ghi trả phòng' }))
  return opened
}
const REASON = 'Lý do (bắt buộc nếu trả trước ngày dự kiến)'

describe('US-S2-F24-006 record a checkout', () => {
  it('AC-S2-F24-006-01 AC-S2-F24-006-02 records the checkout and leads to the pending clearance', async () => {
    const box = capture('POST', /\/checkout$/)
    const { user } = await start()
    expect(inDialog().getByText('Trả phòng không tất toán khoản nợ nào.')).toBeInTheDocument()
    await send(user)
    expect(await screen.findByText(/hoàn tất tài chính đang chờ xử lý; trả phòng không tất toán khoản nợ nào/)).toBeInTheDocument()
    expect(box.body).toEqual({})
    expect(await screen.findByText('Rời ký túc xá')).toBeInTheDocument()
    await user.click(screen.getByRole('link', { name: 'Xem phần hoàn tất trả phòng' }))
    expect(await screen.findByText('Chưa có kết quả từ tài chính')).toBeInTheDocument()
  })

  it('AC-S2-F24-006-02 says in the dialog that checkout settles no debt', async () => {
    await start(STAY_AN)
    expect(inDialog().getByText('Trả phòng không tất toán khoản nợ nào.')).toBeInTheDocument()
  })

  it('AC-S2-F24-006-03 asks for a reason at the field and keeps the input', async () => {
    const box = capture('POST', /\/checkout$/)
    const { user } = await start(STAY_AN)
    await send(user)
    const field = inDialog().getByLabelText(REASON)
    expect(await inDialog().findByText('Trả phòng trước ngày dự kiến thì phải ghi lý do.')).toBeInTheDocument()
    expect(field).toHaveAccessibleDescription('Trả phòng trước ngày dự kiến thì phải ghi lý do.')
    fireEvent.change(field, { target: { value: '  Chuyển trường  ' } })
    await send(user)
    expect(await screen.findByText('Lý do: Chuyển trường')).toBeInTheDocument()
    expect(box.body).toEqual({ reason: 'Chuyển trường' })
  })

  it.each(['EFFECTIVE_TIME_IN_FUTURE', 'EFFECTIVE_TIME_OUT_OF_ORDER'])('AC-S2-F24-006-03 explains %s in the dialog', async (code) => {
    refuse('post', '/api/room-assignments/:id/checkout', code)
    const { user } = await start()
    fireEvent.change(inDialog().getByLabelText(REASON), { target: { value: 'Hết kỳ' } })
    await send(user)
    expect(await inDialog().findByRole('alert')).not.toHaveTextContent(/server text|Có lỗi xảy ra/)
    expect(inDialog().getByLabelText(REASON)).toHaveValue('Hết kỳ')
  })

  it('AC-S2-F24-006-03 reloads the assignment after a state conflict', async () => {
    const { user } = await start()
    Object.assign(assignmentOf(OVERSTAY), { status: 'CHECKED_OUT', checkedOutAt: new Date().toISOString(), endReason: 'DEPARTURE' })
    await send(user)
    expect(await screen.findByRole('alert')).toBeInTheDocument()
    await noDialog()
    expect(await screen.findByText('Đã trả phòng')).toBeInTheDocument()
  })
})
