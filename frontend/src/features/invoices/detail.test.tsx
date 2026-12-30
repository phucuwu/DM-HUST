import { screen, within } from '@testing-library/react'
import { describe, expect, it } from 'vitest'
import { INVOICE_OPEN, INVOICE_OTHER, INVOICE_PAID, mockClaim, paymentData, POSTING_PAID } from '../../mocks/payments'
import { formatVndText } from '../../shared/format'
import { fact } from '../residency/testUtils'
import { open } from './testUtils'

const amount = (value: string) => formatVndText(value)

describe('US-S2-F28-002 one invoice', () => {
  it('AC-S2-F28-002-01 shows amounts, lines, adjustments and claims as sent', async () => {
    open(`/hoa-don/${INVOICE_OPEN}`)
    expect(await screen.findByRole('heading', { level: 1, name: 'HD-2026-12-0001' })).toBeInTheDocument()
    expect(fact('Số tiền ban đầu')).toHaveTextContent(amount('450000'))
    expect(fact('Sau điều chỉnh')).toHaveTextContent(amount('438700'))
    expect(fact('Đã ghi nhận')).toHaveTextContent(amount('0'))
    expect(fact('Còn phải nộp')).toHaveTextContent(amount('438700'))
    expect(fact('Tiền dư')).toHaveTextContent(amount('0'))
    expect(screen.getByText('Tiền phòng tháng 12/2026')).toBeInTheDocument()
    expect(screen.getByRole('row', { name: /Giảm theo ngày ở thực tế/ })).toHaveTextContent(amount('-11300'))
    // A claim that waits is not money.
    expect(screen.getByText('Chờ xác nhận')).toBeInTheDocument()
    expect(screen.getByText('Chưa có khoản nào được ghi nhận.')).toBeInTheDocument()
    expect(screen.getByText('Bị từ chối')).toBeInTheDocument()
    expect(screen.getByText('Chưa thấy giao dịch trên sao kê')).toBeInTheDocument()
    expect(screen.getByText('FT26344000001')).toBeInTheDocument()
  })

  it('AC-S2-F28-002-01 names each posting and shows its amount as sent', async () => {
    const paid = () => paymentData.invoices.find((i) => i.id === INVOICE_PAID)!
    const { app } = open(`/hoa-don/${INVOICE_PAID}`)
    paid().postings.push(
      { id: 'p2', postedAt: '2026-11-13T03:00:00Z', kind: 'REVERSAL', deltaVnd: '-440000', priorPostingId: POSTING_PAID },
      { id: 'p3', postedAt: '2026-11-14T03:00:00Z', kind: 'CORRECTED_POSTING', deltaVnd: '441300', priorPostingId: null },
    )
    paymentData.claims.push(mockClaim({ invoiceId: INVOICE_PAID, status: 'WITHDRAWN' }))
    await app.queryClient.invalidateQueries()
    const table = (await screen.findByText('Ghi nhận lại')).closest('table')!
    const [confirm, reversal, again] = within(table).getAllByRole('row').slice(1)
    expect(confirm).toHaveTextContent('Đã ghi nhận')
    expect(reversal).toHaveTextContent('Đã đảo')
    expect(reversal).toHaveTextContent(amount('-440000'))
    expect(again).toHaveTextContent(amount('441300'))
    expect(screen.getByText('Đã rút')).toBeInTheDocument()
  })

  it.each([
    ['another student', INVOICE_OTHER],
    ['nobody', 'f8000000-0000-4000-8000-000000000099'],
  ])('AC-S2-F28-002-02 shows not found for an invoice of %s', async (_, id) => {
    open(`/hoa-don/${id}`)
    expect(await screen.findByText('Không tìm thấy', { exact: false })).toBeInTheDocument()
    expect(screen.queryByText('Còn phải nộp')).not.toBeInTheDocument()
  })
})
