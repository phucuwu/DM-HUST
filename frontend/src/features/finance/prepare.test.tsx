import { fireEvent, screen, waitFor, within } from '@testing-library/react'
import { http, HttpResponse } from 'msw'
import { afterEach, describe, expect, it } from 'vitest'
import { financeData } from '../../mocks/finance'
import { server } from '../../mocks/server'
import { failWith } from '../../test/helpers'
import { AN, CHAU, chooseMonth, prepareBatch } from './billingTestUtils'
import { json, open, posts, record, rows } from './testUtils'

afterEach(() => server.events.removeAllListeners())

const table = async () => (await screen.findByRole('table')) as HTMLTableElement

describe('US-S2-F27-006 prepare the month', () => {
  it('AC-S2-F27-006-01 prepares the chosen students and shows their lines and totals as sent', async () => {
    const sent = record()
    const { app, user } = await prepareBatch([AN, CHAU])
    const shown = await table()
    expect(app.location()).toBe(`/tai-chinh/chot-thang?batch=${financeData.batches[0].id}`)
    expect(json(posts(sent)[0])).toEqual({ requestId: expect.any(String), billingMonth: '2026-11-01', studentAccountIds: [AN, CHAU] })
    await within(shown).findByText('Nguyễn Văn An')
    expect(rows(shown)).toHaveLength(2)
    expect(within(shown).getAllByText('438.700 đ')).toHaveLength(2)
    expect(within(shown).getAllByText('Tính thử')).toHaveLength(2)
    await user.click(await within(shown).findByRole('button', { name: 'Tiền điện – Nguyễn Văn An' }))
    expect(within(shown).getByText('354809 / 4')).toBeInTheDocument()
    expect(within(shown).getByText('3000.5')).toBeInTheDocument()
  })

  it('AC-S2-F27-006-02 reads the batch of the address again', async () => {
    const first = await prepareBatch([AN])
    await table()
    first.app.unmount()
    const sent = record()
    const { user } = open(`/tai-chinh/chot-thang?batch=${financeData.batches[0].id}`)
    const shown = await table()
    expect(sent[0].path).toBe(`/billing-batches/${financeData.batches[0].id}`)
    expect(screen.getByText('11/2026')).toBeInTheDocument()
    expect(screen.getByText('Sẵn sàng phát hành').nextElementSibling).toHaveTextContent('Có')
    expect(screen.getByText('Dữ liệu đã thay đổi').nextElementSibling).toHaveTextContent('Không')
    await user.click(await within(shown).findByRole('button', { name: 'Tiền phòng – Nguyễn Văn An' }))
    for (const label of ['Số lượng', 'Đơn giá (đ)', 'Số đêm của sinh viên', 'Số ngày trong tháng', 'Quy tắc làm tròn']) {
      expect(within(shown).getByText(label)).toBeInTheDocument()
    }
    expect(await within(shown).findByText('B5 – phòng 305')).toBeInTheDocument()
    expect(posts(sent)).toEqual([])
  })

  it('AC-S2-F27-006-03 lists incomplete cases first, blocks issue and prepares again', async () => {
    financeData.incomplete = [CHAU]
    const sent = record()
    const { user } = await prepareBatch([AN, CHAU])
    const shown = await table()
    await within(shown).findByText('Lê Minh Châu')
    expect(rows(shown)[0]).toHaveTextContent('Lê Minh Châu')
    expect(rows(shown)[0]).toHaveTextContent('Thiếu dữ liệu của tháng: kiểm tra chỉ số công tơ')
    expect(screen.getByRole('button', { name: 'Phát hành' })).toBeDisabled()
    expect(screen.getByText('Chưa phát hành được: còn trường hợp thiếu dữ liệu.')).toBeInTheDocument()
    await user.click(screen.getByRole('button', { name: 'Tính lại' }))
    await waitFor(() => expect(posts(sent)).toHaveLength(2))
    const [first, again] = posts(sent).map(json)
    expect(again).toMatchObject({ billingMonth: first.billingMonth, studentAccountIds: first.studentAccountIds })
    expect(again.requestId).not.toBe(first.requestId)
  })

  it('AC-S2-F27-006-03 says why a stale batch cannot be issued', async () => {
    const first = await prepareBatch([AN])
    await table()
    first.app.unmount()
    financeData.batches[0].stale = true
    open(`/tai-chinh/chot-thang?batch=${financeData.batches[0].id}`)
    expect(await screen.findByText(/dữ liệu nguồn đã thay đổi từ khi tính/)).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Phát hành' })).toBeDisabled()
  })

  it('AC-S2-F27-006-04 refuses no student or more than 250 before any request', async () => {
    const many = Array.from({ length: 251 }, (_, i) => ({ accountId: crypto.randomUUID(), studentId: String(20260000 + i), fullName: `Sinh viên ${i}` }))
    server.use(http.get('/api/students', () => HttpResponse.json({ success: true, data: { items: many, page: 0, size: 100, totalElements: 251, totalPages: 1 }, message: null })))
    const sent = record()
    const { user } = await chooseMonth('2026-11')
    fireEvent.click(screen.getByRole('button', { name: 'Tính thử' }))
    expect(screen.getByText('Hãy chọn ít nhất một sinh viên.')).toBeInTheDocument()
    await user.click(await screen.findByRole('button', { name: 'Chọn cả trang' }))
    fireEvent.click(screen.getByRole('button', { name: 'Tính thử' }))
    expect(screen.getByText('Mỗi đợt tối đa 250 sinh viên.')).toBeInTheDocument()
    expect(posts(sent)).toEqual([])
  })

  it('AC-S2-F27-006-04 says the month has not ended', async () => {
    await prepareBatch([AN], '2027-01')
    expect(await screen.findAllByText('Tháng này chưa kết thúc.')).not.toHaveLength(0)
    expect(financeData.batches).toEqual([])
  })

  it.each([
    ['CONCURRENT_RETRY', () => failWith('post', '/api/finance/billing-batches', 409, 'CONCURRENT_RETRY')],
    ['no answer', () => server.use(http.post('/api/finance/billing-batches', () => Response.error()))],
  ])('AC-S2-F27-006-05 offers the same request again after %s', async (_, break_) => {
    break_()
    const sent = record()
    const { user } = await prepareBatch([AN])
    const retry = await screen.findByRole('button', { name: 'Thử lại' })
    expect(posts(sent)).toHaveLength(1)
    server.resetHandlers()
    await user.click(retry)
    await table()
    expect(posts(sent)[1].body).toBe(posts(sent)[0].body)
  })

  it('AC-S2-F27-006-05 drops the id on IDEMPOTENCY_CONFLICT', async () => {
    failWith('post', '/api/finance/billing-batches', 409, 'IDEMPOTENCY_CONFLICT')
    const sent = record()
    const { user } = await prepareBatch([AN])
    expect(await screen.findByText('Mã yêu cầu này đã được dùng cho nội dung khác. Hãy làm lại từ đầu.')).toBeInTheDocument()
    server.resetHandlers()
    await user.click(screen.getByRole('button', { name: 'Tính thử' }))
    await table()
    expect(json(posts(sent)[1]).requestId).not.toBe(json(posts(sent)[0]).requestId)
  })
})
