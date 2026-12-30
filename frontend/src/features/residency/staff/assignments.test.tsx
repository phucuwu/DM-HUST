import { screen, waitFor, within } from '@testing-library/react'
import { afterEach, beforeEach, describe, expect, it } from 'vitest'
import { APP_FIRST, APP_ON_LEAVE } from '../../../mocks/applications'
import { BUILDING_B5, BUILDING_B6, ROOM_B5_402 } from '../../../mocks/housing'
import { addResidencyDemo, LEFT_AN, OVERSTAY, REQUEST_REJECTED, RESERVED_AN, RESERVED_THAO, residencyData, STAY_AN } from '../../../mocks/residency'
import { server } from '../../../mocks/server'
import { formatDate } from '../../../shared/format'
import { capture } from '../../housing/testUtils'
import { assignmentOf, fact, open, rows } from '../testUtils'

beforeEach(addResidencyDemo)
afterEach(() => server.events.removeAllListeners())

describe('US-S2-F24-004 find and read an assignment', () => {
  it('AC-S2-F24-004-01 lists the assignments with filters and sorting', async () => {
    const box = capture('GET', /^\/api\/room-assignments$/)
    const { user, app } = open('/luu-tru')
    await waitFor(() => expect(rows()).toHaveLength(8))
    expect(screen.getByText('8 lượt')).toBeInTheDocument()
    expect(box.url!.searchParams.get('sort')).toBe('startDate,desc')
    const first = within(rows()[0])
    expect(first.getByRole('link', { name: assignmentOf(RESERVED_AN).student.fullName! })).toHaveAttribute('href', `/luu-tru/${RESERVED_AN}`)
    expect(first.getByText('B5 · Tầng 4 · Phòng 402')).toBeInTheDocument()
    expect(first.getByText(new RegExp(formatDate(assignmentOf(RESERVED_AN).startDate)))).toBeInTheDocument()
    expect(first.getByText('Đã xếp phòng')).toBeInTheDocument()

    await user.click(screen.getByRole('button', { name: 'Đang ở' }))
    await waitFor(() => expect(rows()).toHaveLength(2))
    expect(box.url!.searchParams.get('status')).toBe('CHECKED_IN')

    await user.selectOptions(screen.getByLabelText('Tòa'), BUILDING_B5)
    await screen.findByRole('option', { name: '402' })
    await user.selectOptions(screen.getByLabelText('Phòng'), ROOM_B5_402)
    await waitFor(() => expect(rows()).toHaveLength(1))
    expect(box.url!.searchParams.get('buildingId')).toBe(BUILDING_B5)
    expect(box.url!.searchParams.get('roomId')).toBe(ROOM_B5_402)

    await user.selectOptions(screen.getByLabelText('Sắp xếp'), 'createdAt,desc')
    await waitFor(() => expect(box.url!.searchParams.get('sort')).toBe('createdAt,desc'))

    // Another building clears the room.
    await user.selectOptions(screen.getByLabelText('Tòa'), BUILDING_B6)
    expect(await screen.findByText(/Không có lượt lưu trú nào/)).toBeInTheDocument()
    expect(app.location()).not.toContain('room=')
  })

  it('AC-S2-F24-004-01 pages the list; a new filter starts at the first page', async () => {
    const seed = assignmentOf(STAY_AN)
    residencyData.assignments = Array.from({ length: 21 }, (_, i) => ({ ...seed, id: `x-${i}` }))
    const { user, app } = open('/luu-tru?page=1')
    await waitFor(() => expect(rows()).toHaveLength(1))
    await user.click(screen.getByRole('button', { name: 'Đã hủy chỗ' }))
    expect(await screen.findByText(/hỏi quản lý xem bạn đã được phân tòa chưa/)).toBeInTheDocument()
    expect(app.location()).toBe('/luu-tru?status=CANCELLED')
  })

  it('AC-S2-F24-004-01 is for Accommodation Staff only', async () => {
    open('/luu-tru', 'ha.pt@ktx.hust.edu.vn')
    expect(await screen.findByText('Bạn không có quyền xem trang này')).toBeInTheDocument()
  })

  it('AC-S2-F24-004-02 shows the facts, requests, skipped candidates and history', async () => {
    Object.assign(assignmentOf(RESERVED_AN), { applicationId: APP_FIRST, skips: [{ applicationId: APP_ON_LEAVE, queuePosition: 1, reasonCode: 'NOT_STUDYING' }], previousAssignmentId: STAY_AN })
    open(`/luu-tru/${RESERVED_AN}`)
    expect(await screen.findByRole('heading', { level: 1, name: 'Nguyễn Văn An' })).toBeInTheDocument()
    expect(fact('Phòng')).toHaveTextContent('B5 · Tầng 4 · Phòng 402')
    expect(within(fact('Hồ sơ đăng ký') as HTMLElement).getByRole('link')).toHaveAttribute('href', `/xet-duyet/${APP_FIRST}`)
    expect(within(fact('Lượt ở trước') as HTMLElement).getByRole('link')).toHaveAttribute('href', `/luu-tru/${STAY_AN}`)

    const requests = within(screen.getByRole('region', { name: 'Yêu cầu hủy chỗ' }))
    expect(requests.getByText('Đã từ chối')).toBeInTheDocument()
    expect(requests.getByText(residencyData.requests.find((r) => r.id === REQUEST_REJECTED)!.decisionReason!)).toBeInTheDocument()

    const skipped = screen.getByRole('region', { name: 'Ứng viên bị bỏ qua khi xếp phòng' })
    expect(skipped).toHaveTextContent('Vị trí 1: Sinh viên không còn đang học')
    expect(within(skipped).getByRole('link')).toHaveAttribute('href', `/xet-duyet/${APP_ON_LEAVE}`)

    const history = screen.getByRole('region', { name: 'Lịch sử' })
    expect(history).toHaveTextContent('Xếp phòng')
    expect(history).toHaveTextContent(/Hiệu lực: .+Ghi lúc: /)
  })

  it('AC-S2-F24-004-02 shows why a stay ended', async () => {
    open(`/luu-tru/${LEFT_AN}`)
    expect(await screen.findByText('Rời ký túc xá')).toBeInTheDocument()
    expect(screen.getByText('Lý do: Hết kỳ ở')).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Ghi nhận phòng' })).not.toBeInTheDocument()
  })

  it('AC-S2-F24-004-03 shows the same state for a missing assignment and one of another building', async () => {
    const missing = open('/luu-tru/b1000099-0000-4000-8000-000000000099')
    const title = (await screen.findByRole('heading', { level: 1 })).textContent
    missing.app.unmount()
    residencyData.staffBuildings = [BUILDING_B6]
    open(`/luu-tru/${RESERVED_THAO}`)
    expect((await screen.findByRole('heading', { level: 1 })).textContent).toBe(title)
  })

  it('AC-S2-F24-004-04 says that a missing name or Student ID is unknown', async () => {
    assignmentOf(OVERSTAY).student = { ...assignmentOf(OVERSTAY).student, studentId: null, fullName: null }
    const { user } = open('/luu-tru?status=CHECKED_IN')
    const link = await screen.findByRole('link', { name: 'Chưa rõ' })
    expect(link.closest('td')).toHaveTextContent('Chưa rõChưa rõ')
    await user.click(link)
    expect(await screen.findByRole('heading', { level: 1, name: 'Chưa rõ' })).toBeInTheDocument()
    expect(fact('Sinh viên')).toHaveTextContent('Chưa rõ (Chưa rõ)')
  })
})
