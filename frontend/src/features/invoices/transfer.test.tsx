import { screen, within } from '@testing-library/react'
import { describe, expect, it } from 'vitest'
import { ACCOUNT_VERSION, INVOICE_OPEN, INVOICE_PAID, paymentData, QR_PNG } from '../../mocks/payments'
import { formatVndText } from '../../shared/format'
import { open } from './testUtils'

const block = () => screen.findByRole('region', { name: 'Chuyển khoản' })
const QR = 'Mã QR của tài khoản nhận tiền'

describe('US-S2-F28-003 how to transfer', () => {
  it('AC-S2-F28-003-01 shows the account, content, amount, copy buttons, QR and notes', async () => {
    const { user } = open(`/hoa-don/${INVOICE_OPEN}`)
    const region = within(await block())
    expect(await region.findByText('0000123456789')).toBeInTheDocument()
    expect(region.getByText('MB Bank')).toBeInTheDocument()
    expect(region.getByText('KY TUC XA THU NGHIEM')).toBeInTheDocument()
    expect(region.getByText('HD-2026-12-0001')).toBeInTheDocument()
    expect(region.getByText(formatVndText('438700'))).toBeInTheDocument()
    expect(region.getByRole('img', { name: QR })).toHaveAttribute('src', `data:image/png;base64,${QR_PNG}`)
    expect(region.getByText(/Mã QR không kèm số tiền và nội dung/)).toBeInTheDocument()
    expect(region.getByText('Mỗi lần chuyển khoản chỉ dành cho một hóa đơn.')).toBeInTheDocument()

    await user.click(region.getByRole('button', { name: 'Sao chép số tài khoản' }))
    expect(await navigator.clipboard.readText()).toBe('0000123456789')
    await user.click(region.getByRole('button', { name: 'Sao chép số tiền gợi ý' }))
    expect(await navigator.clipboard.readText()).toBe('438700')
  })

  it('AC-S2-F28-003-02 shows the same fields without an image for TEXT_ONLY', async () => {
    const { app } = open(`/hoa-don/${INVOICE_OPEN}`)
    paymentData.qr.delete(ACCOUNT_VERSION)
    await app.queryClient.invalidateQueries()
    const region = within(await block())
    expect(await region.findByText('0000123456789')).toBeInTheDocument()
    expect(region.getByText('HD-2026-12-0001')).toBeInTheDocument()
    expect(region.queryByRole('img', { name: QR })).not.toBeInTheDocument()
    expect(region.queryByText(/Mã QR/)).not.toBeInTheDocument()
  })

  it.each([
    ['DESTINATION_UNAVAILABLE', INVOICE_OPEN, 'Chưa có thông tin chuyển khoản. Vui lòng quay lại sau.'],
    ['SETTLED', INVOICE_PAID, 'Hóa đơn này không còn khoản phải nộp.'],
  ])('AC-S2-F28-003-03 shows no account and no QR for %s', async (state, id, message) => {
    const { app } = open(`/hoa-don/${id}`)
    if (state === 'DESTINATION_UNAVAILABLE') paymentData.accounts = []
    await app.queryClient.invalidateQueries()
    const region = within(await block())
    expect(await region.findByText(message)).toBeInTheDocument()
    expect(region.queryByText('0000123456789')).not.toBeInTheDocument()
    expect(region.queryByRole('img', { name: QR })).not.toBeInTheDocument()
    expect(region.queryByRole('button')).not.toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Báo đã chuyển khoản' })).toBeInTheDocument()
    expect(screen.getByRole('heading', { name: 'Ghi nhận thanh toán' })).toBeInTheDocument()
  })
})
