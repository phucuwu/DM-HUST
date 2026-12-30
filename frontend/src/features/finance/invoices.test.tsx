import { fireEvent, screen, waitFor, within } from '@testing-library/react'
import { afterEach, describe, expect, it } from 'vitest'
import { financeData, mockInvoice } from '../../mocks/finance'
import { server } from '../../mocks/server'
import { AN, CHAU } from './billingTestUtils'
import { open, record, rows } from './testUtils'

afterEach(() => server.events.removeAllListeners())

function seed() {
  financeData.clock = '2026-12-10T02:00:00Z'
  const first = mockInvoice(AN, '2026-11-01', { reference: 'HD-1', issuedAt: '2026-12-01T03:00:00Z' })
  financeData.invoices.push(first)
  const second = mockInvoice(CHAU, '2026-10-01', {
    reference: 'HD-2',
    issuedAt: '2026-11-01T03:00:00Z',
    complete: false,
    netAdjustmentsVnd: null,
    netReceiptsVnd: null,
    outstandingVnd: null,
    creditVnd: null,
    knownAmounts: { netAdjustmentsVnd: null, netReceiptsVnd: '100000', outstandingVnd: null, creditVnd: null },
    completenessReasons: ['SOURCE_UNAVAILABLE'],
  })
  financeData.invoices.push(second)
  return [first, second]
}

describe('US-S2-F27-008 invoices', () => {
  it('AC-S2-F27-008-01 lists invoices with their figures and filters by month and student', async () => {
    seed()
    const sent = record()
    const { user } = open('/tai-chinh/hoa-don')
    const table = await screen.findByRole('table')
    await within(table).findByText('Nguyễn Văn An')
    expect(rows()[0]).toHaveTextContent('HD-1')
    expect(rows()[0]).toHaveTextContent('11/2026')
    expect(rows()[0]).toHaveTextContent('25/12/2026')
    expect(rows()[0]).toHaveTextContent('438.700 đ')
    expect(screen.getByText('Số liệu tại thời điểm 09:00 10/12/2026')).toBeInTheDocument()
    expect(sent[0].query.toString()).toBe('page=0&size=20&sort=issuedAt%2Cdesc')

    fireEvent.change(screen.getByLabelText('Tháng'), { target: { value: '2026-10' } })
    await waitFor(() => expect(screen.queryByText('HD-1')).not.toBeInTheDocument())
    expect(sent[sent.length - 1].query.get('billingMonth')).toBe('2026-10-01')

    fireEvent.change(screen.getByLabelText('Tháng'), { target: { value: '' } })
    await user.type(screen.getByLabelText('Tìm theo tên hoặc mã sinh viên'), 'Nguyễn')
    await user.click(screen.getByRole('button', { name: 'Tìm' }))
    await user.click(await screen.findByRole('button', { name: /Nguyễn Văn An · 20213001/ }))
    await waitFor(() => expect(screen.queryByText('HD-2')).not.toBeInTheDocument())
    expect(sent.filter((s) => s.path === '/invoices').pop()!.query.get('studentAccountId')).toBe(AN)
  })

  it('AC-S2-F27-008-01 pages the list', async () => {
    for (let i = 0; i < 21; i++) financeData.invoices.push(mockInvoice(AN, '2026-11-01'))
    const sent = record()
    const { user } = open('/tai-chinh/hoa-don')
    await user.click(await screen.findByRole('button', { name: 'Trang sau' }))
    await waitFor(() => expect(rows()).toHaveLength(1))
    expect(sent.filter((s) => s.path === '/invoices').pop()!.query.get('page')).toBe('1')
  })

  it('AC-S2-F27-008-02 shows the lines, amounts and adjustments as sent, with no edit', async () => {
    const [invoice] = seed()
    financeData.adjustments.push({ id: crypto.randomUUID(), invoiceId: invoice.id, postedAt: '2026-12-05T03:00:00Z', deltaVnd: '-5000', reason: 'Đính chính chỉ số', revision: '2' })
    const sent = record()
    const { user } = open(`/tai-chinh/hoa-don/${invoice.id}`)
    expect(await screen.findByRole('heading', { level: 1, name: 'HD-1' })).toBeInTheDocument()
    expect(await screen.findByText('Đính chính chỉ số')).toBeInTheDocument()
    expect(screen.getByText('-5.000 đ')).toBeInTheDocument()
    for (const [label, value] of [['Tổng ban đầu', '438.700 đ'], ['Điều chỉnh ròng', '0 đ'], ['Đã thu ròng', '0 đ'], ['Còn phải thu', '438.700 đ'], ['Dư có', '0 đ']]) {
      expect(screen.getByText(label, { selector: 'dt' }).nextElementSibling).toHaveTextContent(value)
    }
    expect(screen.getByText('88.700 đ')).toBeInTheDocument()
    await user.click(screen.getByRole('button', { name: 'Tiền điện' }))
    expect(screen.getByText('354809 / 4')).toBeInTheDocument()
    const reference = financeData.references[0].referenceId
    expect(sent.find((s) => s.path === `/invoices/${invoice.id}/adjustments`)!.query.get('referenceId')).toBe(reference)
    expect(screen.queryByRole('button', { name: /Sửa|Đính chính|Ghi điều chỉnh|Xóa/ })).not.toBeInTheDocument()
  })

  it('AC-S2-F27-008-03 never shows a missing figure as zero', async () => {
    const [, incomplete] = seed()
    const first = open('/tai-chinh/hoa-don')
    const row = (await screen.findByText('HD-2')).closest('tr')!
    expect(within(row).getAllByText('Chưa đủ dữ liệu')).toHaveLength(2)
    expect(row).toHaveTextContent('Chưa lấy được dữ liệu nguồn.')
    expect(row).toHaveTextContent('Một phần: Đã thu ròng 100.000 đ')
    first.app.unmount()
    open(`/tai-chinh/hoa-don/${incomplete.id}`)
    await screen.findByRole('heading', { level: 1, name: 'HD-2' })
    for (const label of ['Điều chỉnh ròng', 'Đã thu ròng', 'Còn phải thu', 'Dư có']) {
      expect(screen.getByText(label, { selector: 'dt' }).nextElementSibling).toHaveTextContent('Chưa đủ dữ liệu')
    }
    expect(screen.getByText('Một phần').parentElement).toHaveTextContent('Một phần: Đã thu ròng 100.000 đ')
  })

  it('AC-S2-F27-008-04 shows not found for an unknown invoice', async () => {
    open(`/tai-chinh/hoa-don/${crypto.randomUUID()}`)
    expect(await screen.findByText('Không tìm thấy')).toBeInTheDocument()
  })
})
