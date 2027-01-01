import { act, screen, waitFor } from '@testing-library/react'
import type { UserEvent } from '@testing-library/user-event'
import { http, HttpResponse } from 'msw'
import { afterEach, beforeAll, describe, expect, it, vi } from 'vitest'
import { server } from '../../../mocks/server'
import { CLAIM_PENDING, INVOICE_PAID, paymentData, POSTING_PAID } from '../../../mocks/payments'
import { setLanguage } from '../../../shared/language'
import { countOptionBuilds } from '../../../test/helpers'
import { dialog, gets, open, posted, record, stubNativeFiles } from './testUtils'

beforeAll(stubNativeFiles)
afterEach(() => vi.restoreAllMocks())

const CORRECT = `/postings/${POSTING_PAID}/correct`
const LIST = '/api/finance/receipt-exceptions'

async function page() {
  const sent = record()
  const app = open('/tai-chinh/giao-dich')
  await screen.findByRole('option', { name: /FT26344000001/ })
  return { ...app, sent }
}

async function correct(user: UserEvent, target = '') {
  await user.type(screen.getByLabelText('Mã ghi nhận'), POSTING_PAID)
  await user.type(screen.getByLabelText('Lý do đính chính'), 'Ghi nhầm hóa đơn')
  if (target) {
    await user.selectOptions(screen.getByLabelText(/Chuyển sang yêu cầu/), target)
    // The invoice that receives the money, by its reference, and the student.
    await screen.findByText(/^HD-2026-/, { selector: 'dd span' })
    await screen.findByText(/Nguyễn Văn An/, { selector: 'dd' })
  }
  await user.click(screen.getByRole('button', { name: 'Đính chính' }))
  await user.click(dialog('Đính chính ghi nhận').getByRole('button', { name: 'Đính chính' }))
}

const bodyOf = async (sent: Request[]) => (await posted(sent, CORRECT)[0]!.json()) as Record<string, string>

describe('correct a posting', () => {
  it('AC-S2-F28-010-01 reverses without a target and reads the list again', async () => {
    const { user, sent } = await page()
    const before = gets(sent, LIST).length
    await correct(user)

    expect(await screen.findByText(/Đã đảo khoản ghi nhận\. Giao dịch đã được đưa vào danh sách/)).toBeInTheDocument()
    await waitFor(() => expect(gets(sent, LIST).length).toBeGreaterThan(before))
    expect(await screen.findByRole('cell', { name: 'Đã đảo' })).toBeInTheDocument()
    expect(Object.keys(await bodyOf(sent)).sort()).toEqual(['reason', 'requestId'])
  })

  it('AC-S2-F28-010-02 moves the money to a pending claim of another invoice', async () => {
    const { user, sent } = await page()
    await correct(user, CLAIM_PENDING)

    expect(await screen.findByText(/chuyển tiền sang yêu cầu đã chọn/)).toBeInTheDocument()
    expect((await bodyOf(sent)).targetClaimId).toBe(CLAIM_PENDING)
  })

  it('AC-S2-F28-010-02 reaches a claim after the first 100 and names its student and invoice', async () => {
    const last = 'fc000000-0000-4000-8000-000000000119'
    const app = open('/tai-chinh/giao-dich')
    const first = paymentData.claims.find((c) => c.id === CLAIM_PENDING)!
    for (let i = 0; i < 120; i++) paymentData.claims.push({ ...first, id: `fc000000-0000-4000-8000-${String(i).padStart(12, '0')}`, submittedAt: '2026-12-20T03:00:00Z' })
    await waitFor(() => expect(screen.getAllByRole('option', { name: /FT26344000001/ })).toHaveLength(121))
    await correct(app.user, last)

    expect(await screen.findByText(/chuyển tiền sang yêu cầu đã chọn/)).toBeInTheDocument()
    expect(paymentData.claims.find((c) => c.id === last)!.status).toBe('CONFIRMED')
  })

  it.each(['withdrawn', 'of the same invoice'])('AC-S2-F28-010-03 says that the money was not moved when the target is %s', async (problem) => {
    const { user } = await page()
    const claim = paymentData.claims.find((c) => c.id === CLAIM_PENDING)!
    if (problem === 'withdrawn') claim.status = 'WITHDRAWN'
    else claim.invoiceId = INVOICE_PAID
    await correct(user, CLAIM_PENDING)

    expect(await screen.findByText(/KHÔNG chuyển tiền sang hóa đơn khác/)).toBeInTheDocument()
  })

  it.each([
    [404, 'PAYMENT_RESOURCE_NOT_FOUND', /Không tìm thấy nội dung này/],
    [409, 'RECEIPT_POSTING_CONFLICT', /Không ghi nhận được/],
    [503, 'PAYMENT_POSTING_UNAVAILABLE', /chưa ghi nhận được lúc này/],
  ])('AC-S2-F28-010-04 shows %i %s and does not send again by itself', async (status, code, text) => {
    const { user, sent } = await page()
    server.use(http.post('/api/finance/postings/:id/correct', () => HttpResponse.json({ success: false, data: null, error: { code, message: 'server', details: [] } }, { status })))
    await correct(user)

    expect(await screen.findByText(text)).toBeInTheDocument()
    expect(posted(sent, CORRECT)).toHaveLength(1)
  })

  it('AC-S1-F11-001-03 writes the amounts and dates of the claims in the new language, and builds no list while typing', async () => {
    const { user } = await page()
    const option = () => screen.getByRole('option', { name: /FT26344000001/ })
    expect(option()).toHaveTextContent(/ đ · \d\d\/\d\d\/2026$/)
    act(() => setLanguage('en'))
    expect(option()).toHaveTextContent(/ VND · \d+ [A-Z][a-z]+ 2026$/)
    expect(screen.getByRole('option', { name: 'Do not move, only reverse' })).toBeInTheDocument()
    const builds = countOptionBuilds(CLAIM_PENDING)
    await user.type(screen.getByLabelText('Reason for the correction'), 'abc')
    expect(builds()).toBe(0)
  })
})
