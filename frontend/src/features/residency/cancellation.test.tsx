import { fireEvent, screen, within } from '@testing-library/react'
import { afterEach, beforeEach, describe, expect, it } from 'vitest'
import { at } from '../../mocks/applications'
import { addResidencyDemo, LEFT_AN, request, RESERVED_AN, residencyData, STAY_AN } from '../../mocks/residency'
import { server } from '../../mocks/server'
import { capture } from '../housing/testUtils'
import { AN, assignmentOf, inDialog, noDialog, open, refuse } from './testUtils'

beforeEach(addResidencyDemo)
afterEach(() => server.events.removeAllListeners())

const PATH = `/phong-cua-toi/${RESERVED_AN}`
const ask = async () => {
  const opened = open(PATH, AN)
  await opened.user.click(await screen.findByRole('button', { name: 'Xin hủy chỗ' }))
  return opened
}
const send = async (user: ReturnType<typeof open>['user']) => user.click(inDialog().getByRole('button', { name: 'Gửi yêu cầu' }))
const reason = (value: string) => fireEvent.change(inDialog().getByLabelText('Lý do xin hủy'), { target: { value } })

describe('US-S2-F24-002 ask to cancel before arrival', () => {
  it('AC-S2-F24-002-01 sends the request, shows it as pending and says that the room is kept', async () => {
    const box = capture('POST', /\/cancellation-requests$/)
    const { user } = await ask()
    reason('  Em về quê  ')
    await send(user)
    expect(await screen.findByText(/Phòng vẫn được giữ cho tới khi ban quản lý quyết định/)).toBeInTheDocument()
    expect(box.body).toEqual({ reason: 'Em về quê' })
    expect(await screen.findByText('Đang chờ quyết định')).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Xin hủy chỗ' })).not.toBeInTheDocument()
  })

  it('AC-S2-F24-002-02 withdraws a pending request and keeps the earlier ones, newest first', async () => {
    residencyData.requests.push(request(RESERVED_AN, { id: 'mine', submittedAt: at(-1) }))
    const box = capture('POST', /\/withdraw$/)
    const { user } = open(PATH, AN)
    await user.click(await screen.findByRole('button', { name: 'Rút yêu cầu' }))
    await user.click(inDialog().getByRole('button', { name: 'Rút yêu cầu' }))
    expect(await screen.findByText('Đã rút yêu cầu hủy chỗ.')).toBeInTheDocument()
    expect(box.url!.pathname).toBe('/api/me/cancellation-requests/mine/withdraw')
    await screen.findByText('Đã rút yêu cầu')
    const items = screen.getAllByRole('listitem').filter((li) => within(li).queryByText('Gửi lúc'))
    expect(items[0]).toHaveTextContent('Đã rút yêu cầu')
    expect(items[1]).toHaveTextContent('Đã từ chối')
    expect(items[1]).toHaveTextContent('Hãy xin chuyển phòng sau khi nhận phòng')
    expect(items[1]).toHaveTextContent('Quyết định lúc')
  })

  it('AC-S2-F24-002-03 checks the reason before sending', async () => {
    const box = capture('POST', /\/cancellation-requests$/)
    const { user } = await ask()
    reason('   ')
    await send(user)
    expect(inDialog().getByLabelText('Lý do xin hủy')).toBeInvalid()
    reason('a'.repeat(1001))
    await send(user)
    expect(inDialog().getByLabelText('Lý do xin hủy')).toBeInvalid()
    expect(box.url).toBeUndefined()
  })

  it.each(['CANCELLATION_REQUEST_PENDING', 'ASSIGNMENT_STATE_CONFLICT'])('AC-S2-F24-002-03 explains %s and reloads', async (code) => {
    refuse('post', '/api/me/room-assignments/:id/cancellation-requests', code)
    const { user } = await ask()
    assignmentOf(RESERVED_AN).status = 'CANCELLED'
    reason('Em về quê')
    await send(user)
    expect(await screen.findByRole('alert')).not.toHaveTextContent(/server text|Có lỗi xảy ra/)
    // The page for staff is not offered to a student.
    expect(screen.queryByRole('link', { name: 'Xem yêu cầu hủy chỗ' })).not.toBeInTheDocument()
    await noDialog()
    expect(await screen.findByText('Đã hủy chỗ')).toBeInTheDocument()
  })

  it('AC-S2-F24-002-03 explains a request decided in the meantime', async () => {
    const mine = request(RESERVED_AN, { id: 'mine' })
    residencyData.requests.push(mine)
    const { user } = open(PATH, AN)
    await user.click(await screen.findByRole('button', { name: 'Rút yêu cầu' }))
    Object.assign(mine, { status: 'REJECTED', decidedAt: at(0) })
    await user.click(inDialog().getByRole('button', { name: 'Rút yêu cầu' }))
    expect(await screen.findByText('Yêu cầu hủy chỗ này đã được xử lý hoặc đã rút.')).toBeInTheDocument()
    expect(await screen.findAllByText('Đã từ chối')).toHaveLength(2)
  })

  it('AC-S2-F24-002-04 offers no request when one is pending or the assignment is not allocated', async () => {
    residencyData.requests.push(request(RESERVED_AN))
    const first = open(PATH, AN)
    await screen.findByText('Đang chờ quyết định')
    expect(screen.queryByRole('button', { name: 'Xin hủy chỗ' })).not.toBeInTheDocument()
    first.app.unmount()
    for (const id of [STAY_AN, LEFT_AN]) {
      const page = open(`/phong-cua-toi/${id}`, AN)
      await screen.findByRole('heading', { level: 1 })
      expect(screen.queryByRole('button', { name: 'Xin hủy chỗ' })).not.toBeInTheDocument()
      page.app.unmount()
    }
  })
})
