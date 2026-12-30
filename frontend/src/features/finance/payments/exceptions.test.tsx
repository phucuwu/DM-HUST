import { fireEvent, screen, waitFor, within } from '@testing-library/react'
import type { UserEvent } from '@testing-library/user-event'
import { http, HttpResponse } from 'msw'
import { beforeAll, describe, expect, it, vi } from 'vitest'
import { server } from '../../../mocks/server'
import { paymentData } from '../../../mocks/payments'
import * as files from '../../applications/files'
import { dialog, gets, open, pdf, posted, record, stubNativeFiles } from './testUtils'

beforeAll(stubNativeFiles)

const LIST = '/api/finance/receipt-exceptions'
const RECEIPT = 'fe100000-0000-4000-8000-000000000001'
const row = (id: number, reason: string, openedAt: string, receiptId: string | null = null) => ({
  id: `fe000000-0000-4000-8000-00000000000${id}`,
  openedAt,
  kind: 'AMBIGUOUS' as const,
  reason,
  receiptId,
  claimId: null,
})

function page() {
  const sent = record()
  const app = open('/tai-chinh/giao-dich')
  paymentData.exceptions = [row(1, 'Nội dung cũ', '2026-12-10T03:00:00Z'), row(2, 'Nội dung mới', '2026-12-11T03:00:00Z', RECEIPT)]
  return { ...app, sent }
}

async function openForm(user: UserEvent) {
  await user.click(await screen.findByRole('button', { name: 'Ghi nhận giao dịch' }))
  return dialog('Ghi nhận giao dịch')
}

async function fill(user: UserEvent) {
  const form = await openForm(user)
  await user.selectOptions(form.getByLabelText('Loại giao dịch'), 'UNCLAIMED')
  await user.type(form.getByLabelText('Lý do'), 'Không rõ người nộp')
  await user.upload(form.getByLabelText('Sao kê (PDF)'), pdf())
  return form
}

describe('exception list', () => {
  it('AC-S2-F28-009-01 lists the newest first with kind, reason and codes', async () => {
    const { sent } = page()
    const newer = (await screen.findByText('Nội dung mới')).closest('tr')!
    expect(within(newer).getByText('Chưa rõ')).toBeInTheDocument()
    expect(within(newer).getByText(RECEIPT)).toBeInTheDocument()
    const rows = screen.getAllByRole('row').slice(1)
    expect(rows[0]).toBe(newer)
    const query = new URL(gets(sent, LIST)[0]!.url).searchParams
    expect([query.get('page'), query.get('size'), query.get('sort')]).toEqual(['0', '20', 'openedAt,desc'])
  })

  it('AC-S2-F28-009-02 sends only the filled fields and says that no invoice changed', async () => {
    const { user, sent } = page()
    const form = await fill(user)
    fireEvent.change(form.getByLabelText('Ngày nhận tiền (nếu biết)'), { target: { value: '2026-12-10' } })
    await user.type(form.getByLabelText('Số tiền (nếu biết)'), '120000.50')
    const before = gets(sent, LIST).length
    await user.click(form.getByRole('button', { name: 'Lưu' }))

    expect(await screen.findByText(/Không hóa đơn nào thay đổi/)).toBeInTheDocument()
    await waitFor(() => expect(gets(sent, LIST).length).toBeGreaterThan(before))
    const body = await posted(sent, LIST)[0]!.formData()
    expect([...body.keys()].sort()).toEqual(['bankExtract', 'creditedAmount', 'kind', 'reason', 'receivedDate', 'requestId'])
    expect(body.get('creditedAmount')).toBe('120000.50')
  })

  it('AC-S2-F28-009-03 saves the bank extract as a file', async () => {
    const save = vi.spyOn(files, 'saveAs').mockImplementation(() => {})
    const { user, sent } = page()
    await user.click(await screen.findByRole('button', { name: 'Tải sao kê' }))

    await waitFor(() => expect(save).toHaveBeenCalledWith(expect.anything(), 'bank-extract.pdf'))
    expect(gets(sent, `/api/finance/receipts/${RECEIPT}/bank-evidence`)).toHaveLength(1)
    save.mockRestore()
  })

  it.each([
    [409, 'RECEIPT_POSTING_CONFLICT', /Không ghi nhận được/],
    [400, 'INVALID_CONTENT', /Không đọc được nội dung tệp/],
    [413, 'TOO_LARGE', /Tệp quá lớn/],
    [415, 'UNSUPPORTED_MEDIA', /Loại tệp không được hỗ trợ/],
    [400, 'VALIDATION_FAILED', /kiểm tra lại/i],
  ])('AC-S2-F28-009-04 keeps the input after %i %s', async (status, code, text) => {
    const { user } = page()
    server.use(http.post(LIST, () => HttpResponse.json({ success: false, data: null, error: { code, message: 'server', details: [] } }, { status })))
    const form = await fill(user)
    await user.click(form.getByRole('button', { name: 'Lưu' }))

    expect(await form.findByText(text)).toBeInTheDocument()
    expect(form.getByLabelText('Lý do')).toHaveValue('Không rõ người nộp')
    expect(form.getByText('saoke.pdf')).toBeInTheDocument()
  })
})
