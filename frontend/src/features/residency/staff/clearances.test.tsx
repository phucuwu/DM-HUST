import { fireEvent, screen, waitFor, within } from '@testing-library/react'
import { afterEach, beforeEach, describe, expect, it } from 'vitest'
import { addResidencyDemo, CLEARANCE_PENDING, residencyData, REVIEW_ITEM } from '../../../mocks/residency'
import { server } from '../../../mocks/server'
import { capture } from '../../housing/testUtils'
import { inDialog, open, refuse } from '../testUtils'

beforeEach(addResidencyDemo)
afterEach(() => server.events.removeAllListeners())

const PATH = '/hoan-tat-tra-phong'
const review = () => within(screen.getByRole('region', { name: 'Cần xem lại sau khi hoàn tất' }))
const NOTE = 'Ghi chú (không bắt buộc)'

describe('US-S2-F24-010 checkout clearance', () => {
  it('AC-S2-F24-010-01 lists clearances by status with what blocks them in words', async () => {
    const box = capture('GET', /^\/api\/clearances$/)
    const { user } = open(PATH)
    expect(await screen.findByText('Còn nợ phải trả, Tài chính chưa xử lý xong')).toBeInTheDocument()
    expect(box.url!.searchParams.get('status')).toBe('PENDING')
    await user.click(screen.getByRole('button', { name: 'Đã hoàn tất' }))
    expect(await screen.findByText('Không còn vướng gì')).toBeInTheDocument()
    expect(box.url!.searchParams.get('status')).toBe('FINAL')
  })

  it('AC-S2-F24-010-01 says when there is no finance result yet', async () => {
    Object.assign(residencyData.clearances.find((c) => c.id === CLEARANCE_PENDING)!, { blockingCategories: null, referenceTime: null })
    open(PATH)
    expect(await screen.findByText('Chưa có kết quả từ tài chính')).toBeInTheDocument()
  })

  it('AC-S2-F24-010-02 shows no amount and no way to finalize', async () => {
    open(PATH)
    await screen.findByText('Còn nợ phải trả, Tài chính chưa xử lý xong')
    expect(screen.getByText(/tự chuyển sang "Đã hoàn tất"/)).toBeInTheDocument()
    expect(document.body.textContent).not.toMatch(/\d\s?(₫|đ\b|VND)/)
    // The only "Đã hoàn tất" button is the status filter.
    expect(screen.getAllByRole('button', { name: /hoàn tất/i })).toHaveLength(1)
  })

  it('AC-S2-F24-010-03 marks an item as reviewed with an optional note', async () => {
    const box = capture('POST', /\/resolve$/)
    const { user } = open(PATH)
    await user.click(await screen.findByRole('button', { name: 'Đánh dấu đã xem' }))
    expect(inDialog().getByText(/vẫn giữ trạng thái đã hoàn tất/)).toBeInTheDocument()
    fireEvent.change(inDialog().getByLabelText(NOTE), { target: { value: 'a'.repeat(1001) } })
    await user.click(inDialog().getByRole('button', { name: 'Đánh dấu đã xem' }))
    expect(inDialog().getByLabelText(NOTE)).toBeInvalid()
    expect(box.url).toBeUndefined()
    fireEvent.change(inDialog().getByLabelText(NOTE), { target: { value: 'Đã gọi sinh viên' } })
    await user.click(inDialog().getByRole('button', { name: 'Đánh dấu đã xem' }))
    expect(await review().findByText('Đã đánh dấu mục này là đã xem.')).toBeInTheDocument()
    expect(box.url!.pathname).toBe(`/api/clearance-review-items/${REVIEW_ITEM}/resolve`)
    expect(box.body).toEqual({ note: 'Đã gọi sinh viên' })
    expect(await review().findByText('Không có mục nào cần xem lại.')).toBeInTheDocument()
  })

  it('AC-S2-F24-010-04 explains an item resolved by someone else and reloads', async () => {
    refuse('post', '/api/clearance-review-items/:id/resolve', 'CLEARANCE_REVIEW_ITEM_RESOLVED')
    const { user } = open(PATH)
    await user.click(await screen.findByRole('button', { name: 'Đánh dấu đã xem' }))
    residencyData.reviewItems = []
    await user.click(inDialog().getByRole('button', { name: 'Đánh dấu đã xem' }))
    expect(await screen.findByText('Mục này đã được người khác xử lý.')).toBeInTheDocument()
    await waitFor(() => expect(review().getByText('Không có mục nào cần xem lại.')).toBeInTheDocument())
  })
})
