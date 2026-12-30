import { screen, waitFor, within } from '@testing-library/react'
import { beforeAll, describe, expect, it, vi } from 'vitest'
import * as files from '../../applications/files'
import { CLAIM_PENDING, INVOICE_OPEN, PAY_STUDENT } from '../../../mocks/payments'
import { gets, open, record, stubNativeFiles } from './testUtils'

beforeAll(stubNativeFiles)

const QUEUE = '/tai-chinh/thanh-toan'
const view = () => screen.findByRole('button', { name: 'Xem yêu cầu FT26344000001' })

describe('claim queue', () => {
  it('AC-S2-F28-006-01 lists the pending claims and opens one with its invoice and student', async () => {
    const sent = record()
    const { user } = open(QUEUE)
    await user.click(await view())

    const panel = within(await screen.findByRole('region', { name: 'Yêu cầu chờ xác nhận' }))
    expect(await panel.findByText(/^HD-2026-/)).toBeInTheDocument()
    expect(panel.getByText('Còn phải nộp').parentElement).toHaveTextContent('438.700')
    expect(panel.getByText('Số tiền sinh viên báo').parentElement).toHaveTextContent('438.700')
    await waitFor(() => expect(panel.queryByText(PAY_STUDENT)).not.toBeInTheDocument())
    expect(screen.queryByText('FT26342000009')).not.toBeInTheDocument()

    const query = new URL(gets(sent, '/api/finance/payment-claims')[0]!.url).searchParams
    expect([query.get('page'), query.get('size'), query.get('sort')]).toEqual(['0', '20', 'submittedAt,asc'])
    expect(gets(sent, `/api/finance/invoices/${INVOICE_OPEN}`)).toHaveLength(1)
  })

  it('AC-S2-F28-006-02 saves the proof as a file and shows nothing of it in the page', async () => {
    const save = vi.spyOn(files, 'saveAs').mockImplementation(() => {})
    const sent = record()
    const { user } = open(QUEUE)
    await user.click(await view())
    await user.click(screen.getByRole('button', { name: 'Tải chứng từ' }))

    await waitFor(() => expect(save).toHaveBeenCalledWith(expect.anything(), 'payment-claim.pdf'))
    expect(gets(sent, `/api/finance/payment-claims/${CLAIM_PENDING}/evidence`)).toHaveLength(1)
    expect(document.querySelector('img, iframe, embed, object')).toBeNull()
    save.mockRestore()
  })

  it.each(['/tai-chinh/thanh-toan', '/tai-chinh/giao-dich', '/tai-chinh/tai-khoan-nhan'])(
    'AC-S2-F28-006-03 keeps an administrator out of %s',
    async (path) => {
      const sent = record()
      open(path, 'long.bd@ktx.hust.edu.vn')

      expect(await screen.findByRole('heading', { name: /không có quyền/i })).toBeInTheDocument()
      for (const name of ['Xác nhận thanh toán', 'Giao dịch cần xử lý', 'Tài khoản nhận tiền'])
        expect(screen.queryByRole('link', { name })).not.toBeInTheDocument()
      expect(sent).toHaveLength(0)
    },
  )
})
