import { act, fireEvent, screen, waitFor } from '@testing-library/react'
import type { UserEvent } from '@testing-library/user-event'
import { http, HttpResponse } from 'msw'
import { afterEach, beforeAll, describe, expect, it, vi } from 'vitest'
import type { ExceptionKind } from '../../../api/types'
import { server } from '../../../mocks/server'
import { ACCOUNT_VERSION, CLAIM_PENDING, paymentData } from '../../../mocks/payments'
import { setLanguage } from '../../../shared/language'
import { payments } from '../../../shared/messages'
import { countOptionBuilds } from '../../../test/helpers'
import { gets, open, pdf, posted, record, stubNativeFiles } from './testUtils'

beforeAll(stubNativeFiles)
afterEach(() => vi.restoreAllMocks())

const CONFIRM = `/payment-claims/${CLAIM_PENDING}/confirm`
const EXCEPTION = 'fe000000-0000-4000-8000-000000000001'

async function openPanel(kind?: ExceptionKind, receiptId: string | null = null) {
  const sent = record()
  const app = open('/tai-chinh/thanh-toan')
  if (kind) paymentData.exceptions = [{ id: EXCEPTION, openedAt: '2026-12-11T03:00:00Z', kind, reason: 'Sai nội dung', receiptId, claimId: null }]
  await app.user.click(await screen.findByRole('button', { name: 'Xem yêu cầu FT26344000001' }))
  await screen.findByRole('option', { name: /0000123456789/ })
  return { ...app, sent, send: () => app.user.click(screen.getByRole('button', { name: 'Xác nhận' })) }
}

async function fill(user: UserEvent, amount = '438700') {
  await user.selectOptions(screen.getByLabelText('Tài khoản nhận'), ACCOUNT_VERSION)
  await user.type(screen.getByLabelText('Mã giao dịch ngân hàng'), 'MB-0001')
  fireEvent.change(screen.getByLabelText('Ngày nhận tiền'), { target: { value: '2026-12-10' } })
  await user.type(screen.getByLabelText('Số tiền thực nhận (VND)'), amount)
  await user.upload(screen.getByLabelText('Sao kê (PDF)'), pdf())
}

const chooseException = async (user: UserEvent) => {
  await screen.findByRole('option', { name: /Sai nội dung/ })
  await user.selectOptions(screen.getByLabelText('Giao dịch đang chờ xử lý (nếu có)'), EXCEPTION)
}

describe('confirm a claim', () => {
  it('AC-S2-F28-008-01 sends what Finance typed and shows the codes', async () => {
    const { user, sent, send } = await openPanel()
    expect(screen.getByLabelText('Số tiền thực nhận (VND)')).toHaveValue('')
    expect(screen.getByLabelText('Mã giao dịch ngân hàng')).toHaveValue('')
    expect(screen.getByLabelText('Ngày nhận tiền')).toHaveValue('')
    await fill(user)
    const before = gets(sent, '/api/finance/payment-claims').length
    await send()

    expect(await screen.findByText('Đã ghi nhận')).toBeInTheDocument()
    expect(screen.getByText(paymentData.invoices[0]!.postings[0]!.id)).toBeInTheDocument()
    expect(screen.getByText('Mã biên nhận')).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Từ chối' })).not.toBeInTheDocument()
    await waitFor(() => expect(gets(sent, '/api/finance/payment-claims').length).toBeGreaterThan(before))
    const form = await posted(sent, CONFIRM)[0]!.formData()
    expect([...form.keys()].sort()).toEqual(['bankExtract', 'canonicalBankId', 'creditedAmountVnd', 'creditedCurrency', 'receivedDate', 'receivingAccountId', 'requestId'])
    expect(form.get('receivingAccountId')).toBe(paymentData.accounts[0]!.accountId)
    expect(form.get('creditedCurrency')).toBe('VND')
    expect(form.get('creditedAmountVnd')).toBe('438700')
  })

  it('AC-S2-F28-008-01 sends the same request again after a lost answer', async () => {
    const { user, sent, send } = await openPanel()
    server.use(http.post('/api/finance/payment-claims/:id/confirm', () => HttpResponse.error(), { once: true }))
    await fill(user)
    fireEvent.change(screen.getByLabelText('Giờ nhận (không bắt buộc)'), { target: { value: '09:30:00' } })
    await send()
    await user.click(await screen.findByRole('button', { name: 'Gửi lại' }))

    expect(await screen.findByText('Đã ghi nhận')).toBeInTheDocument()
    const [first, second] = await Promise.all(posted(sent, CONFIRM).map((r) => r.formData()))
    expect(second!.get('requestId')).toBe(first!.get('requestId'))
    expect(second!.get('receivedAt')).toBe('2026-12-10T02:30:00.000Z')
  })

  it.each(['UNCLAIMED', 'REVERSED'] as const)('AC-S2-F28-008-02 posts the stored %s receipt with the exception only', async (kind) => {
    const { user, sent, send } = await openPanel(kind, 'fe100000-0000-4000-8000-000000000001')
    await chooseException(user)
    expect(screen.queryByLabelText('Sao kê (PDF)')).not.toBeInTheDocument()
    await send()

    expect(await screen.findByText('Đã ghi nhận')).toBeInTheDocument()
    const request = posted(sent, CONFIRM)[0]!
    expect(request.headers.get('Content-Type')).toContain('application/json')
    const body = (await request.json()) as Record<string, string>
    expect(Object.keys(body).sort()).toEqual(['exceptionId', 'requestId'])
    expect(body.exceptionId).toBe(EXCEPTION)
  })

  it('AC-S2-F28-008-02 posts the amount of the kept receipt, not the reported one', async () => {
    const receipt = 'fe100000-0000-4000-8000-000000000001'
    const { user, send } = await openPanel('UNCLAIMED', receipt)
    paymentData.receipts.set(receipt, '400000')
    await chooseException(user)
    await send()

    expect(await screen.findByText('Đã ghi nhận')).toBeInTheDocument()
    expect(paymentData.invoices.flatMap((i) => i.postings).some((p) => p.deltaVnd === '400000')).toBe(true)
  })

  it('AC-S2-F28-008-01 sends a PDF without a media type as a PDF', async () => {
    const { user, sent, send } = await openPanel()
    await fill(user)
    await user.upload(screen.getByLabelText('Sao kê (PDF)'), new File(['%PDF-1.7 test'], 'saoke.pdf'))
    await send()

    expect(await screen.findByText('Đã ghi nhận')).toBeInTheDocument()
    expect(((await posted(sent, CONFIRM)[0]!.formData()).get('bankExtract') as File).type).toBe('application/pdf')
  })

  it('AC-S2-F28-008-03 carries the exception with the typed form', async () => {
    const { user, sent, send } = await openPanel('AMBIGUOUS')
    await chooseException(user)
    await fill(user)
    await send()

    expect(await screen.findByText('Đã ghi nhận')).toBeInTheDocument()
    const form = await posted(sent, CONFIRM)[0]!.formData()
    expect(form.get('exceptionId')).toBe(EXCEPTION)
    expect(form.get('bankExtract')).toBeTruthy()
  })

  it('AC-S2-F28-008-04 says that nothing was posted, keeps the input and reads the queue again', async () => {
    const { user, sent, send } = await openPanel()
    await fill(user)
    paymentData.bankIds.add('MB-0001')
    const before = gets(sent, '/api/finance/payment-claims').length
    await send()

    expect(await screen.findByText(/Không ghi nhận được giao dịch hoặc yêu cầu này/)).toBeInTheDocument()
    expect(screen.getByLabelText('Mã giao dịch ngân hàng')).toHaveValue('MB-0001')
    await waitFor(() => expect(gets(sent, '/api/finance/payment-claims').length).toBeGreaterThan(before))
  })

  it('AC-S2-F28-008-05 marks a wrong amount, date and file before any request', async () => {
    const { user, sent, send } = await openPanel()
    await user.type(screen.getByLabelText('Số tiền thực nhận (VND)'), '12.5')
    fireEvent.change(screen.getByLabelText('Ngày nhận tiền'), { target: { value: '2099-01-01' } })
    await user.upload(screen.getByLabelText('Sao kê (PDF)'), new File(['x'], 'a.txt', { type: 'text/plain' }))
    await send()

    expect(screen.getByText('Nhập số tiền nguyên dương, chỉ gồm chữ số.')).toBeInTheDocument()
    expect(screen.getByText('Ngày không được sau hôm nay.')).toBeInTheDocument()
    expect(screen.getByText('Chỉ nhận tệp PDF.')).toBeInTheDocument()
    expect(posted(sent, CONFIRM)).toHaveLength(0)
  })

  it.each([
    [400, 'VALIDATION_FAILED', /kiểm tra lại/i],
    [400, 'INVALID_CONTENT', /Không đọc được nội dung tệp/],
    [413, 'TOO_LARGE', /Tệp quá lớn/],
    [415, 'UNSUPPORTED_MEDIA', /Loại tệp không được hỗ trợ/],
  ])('AC-S2-F28-008-05 keeps the input after %i %s', async (status, code, text) => {
    const { user, send } = await openPanel()
    server.use(http.post('/api/finance/payment-claims/:id/confirm', () => HttpResponse.json({ success: false, data: null, error: { code, message: 'server', details: [] } }, { status })))
    await fill(user)
    await send()

    expect(await screen.findByText(text)).toBeInTheDocument()
    expect(screen.getByLabelText('Số tiền thực nhận (VND)')).toHaveValue('438700')
    expect(screen.getByText('saoke.pdf')).toBeInTheDocument()
  })

  it('AC-S1-F11-001-03 writes the waiting receipts in the new language, and builds no list while typing', async () => {
    const { user } = await openPanel('UNCLAIMED')
    const option = () => screen.getByRole('option', { name: /Sai nội dung/ })
    expect(await screen.findByRole('option', { name: /Sai nội dung/ })).toHaveTextContent('10:00 11/12/2026')
    act(() => setLanguage('en'))
    expect(option()).toHaveTextContent(`${payments.exceptionKind.UNCLAIMED} · 11 Dec 2026, 10:00 · Sai nội dung`)
    const builds = countOptionBuilds(EXCEPTION)
    await user.type(screen.getByLabelText(payments.confirm.bankId), 'MB')
    expect(builds()).toBe(0)
  })
})
