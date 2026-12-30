import { screen, waitFor, within } from '@testing-library/react'
import { beforeEach, describe, expect, it } from 'vitest'
import { addResidencyDemo, LEFT_AN, NO_SHOW, RESERVED_AN, RESERVED_THAO, residencyData, STAY_AN } from '../../mocks/residency'
import { formatDate, formatDateTime } from '../../shared/format'
import { AN, assignmentOf, fact, open } from './testUtils'

beforeEach(addResidencyDemo)

const others = () => within(screen.getByRole('region', { name: 'Các lượt ở khác' }))

describe('US-S2-F24-001 my room', () => {
  it('AC-S2-F24-001-01 shows the current room first and the other stays, latest start first', async () => {
    open('/phong-cua-toi', AN)
    const current = await screen.findByRole('region', { name: 'B5 · Tầng 3 · Phòng 305' })
    const stay = assignmentOf(STAY_AN)
    expect(within(current).getByText('Đang ở')).toBeInTheDocument()
    expect(fact('Ngày bắt đầu', current)).toHaveTextContent(formatDate(stay.startDate))
    expect(fact('Ngày kết thúc dự kiến', current)).toHaveTextContent(formatDate(stay.expectedEndDate!))
    expect(fact('Nhận phòng lúc', current)).toHaveTextContent(formatDateTime(stay.checkedInAt!))
    expect((await waitFor(() => others())).getAllByRole('link').map((l) => l.getAttribute('href'))).toEqual([`/phong-cua-toi/${RESERVED_AN}`, `/phong-cua-toi/${LEFT_AN}`])
  })

  it('AC-S2-F24-001-01 says when no room has been allocated', async () => {
    residencyData.assignments = []
    open('/phong-cua-toi', AN)
    expect(await screen.findByText('Bạn chưa được xếp phòng nào.')).toBeInTheDocument()
  })

  it('AC-S2-F24-001-01 pages the other stays and keeps the current room', async () => {
    const seed = assignmentOf(LEFT_AN)
    residencyData.assignments = [assignmentOf(STAY_AN), ...Array.from({ length: 20 }, (_, i) => ({ ...seed, id: `x-${i}` }))]
    const { user } = open('/phong-cua-toi', AN)
    await waitFor(() => expect(others().getAllByRole('link')).toHaveLength(19))
    await user.click(screen.getByRole('button', { name: 'Trang sau' }))
    await waitFor(() => expect(others().getAllByRole('link')).toHaveLength(1))
    expect(screen.getByRole('region', { name: 'B5 · Tầng 3 · Phòng 305' })).toBeInTheDocument()
  })

  it('AC-S2-F24-001-02 marks what is upcoming, passed and reversed', async () => {
    assignmentOf(STAY_AN).status = 'REVERSED'
    residencyData.assignments.push({ ...assignmentOf(NO_SHOW), id: 'passed', student: assignmentOf(STAY_AN).student })
    const { user } = open('/phong-cua-toi', AN)
    const current = await screen.findByRole('region', { name: 'B5 · Tầng 4 · Phòng 402' })
    expect(within(current).getByText('Sắp tới')).toBeInTheDocument()
    const list = await waitFor(() => others())
    expect(list.getByText('Đã qua thời gian nhận phòng')).toBeInTheDocument()
    expect(list.getByText('Đã đảo')).toBeInTheDocument()
    await user.click(list.getAllByRole('link').find((l) => l.getAttribute('href')!.endsWith(STAY_AN))!)
    expect(await screen.findByText(/không còn hiệu lực/)).toBeInTheDocument()
  })

  it('AC-S2-F24-001-03 shows the same state for a missing assignment and one of another student', async () => {
    const missing = open('/phong-cua-toi/b1000099-0000-4000-8000-000000000099', AN)
    const title = (await screen.findByRole('heading', { level: 1 })).textContent
    missing.app.unmount()
    open(`/phong-cua-toi/${RESERVED_THAO}`, AN)
    expect((await screen.findByRole('heading', { level: 1 })).textContent).toBe(title)
  })
})
