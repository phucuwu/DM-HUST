import { screen, waitFor } from '@testing-library/react'
import { http, HttpResponse } from 'msw'
import { afterEach, describe, expect, it } from 'vitest'
import { financeData, mockInvoice, type MockResult } from '../../mocks/finance'
import { server } from '../../mocks/server'
import { AN } from './billingTestUtils'
import { ADMIN, inDialog, json, noDialog, open, posts, record, rows } from './testUtils'

afterEach(() => server.events.removeAllListeners())

const RESULT = 'f7000000-0000-4000-8000-000000000001'
const SOURCE = 'f7100000-0000-4000-8000-000000000001'

function seedResult(over: Partial<MockResult> = {}) {
  financeData.deltas.set(SOURCE, '-5000')
  const row: MockResult = { id: crypto.randomUUID(), resultId: RESULT, revision: '1', state: 'NO_CHARGE', sourceCorrectionId: null, recordedAt: '2026-12-01T03:00:00Z', studentAccountId: AN, billingMonth: '2026-11-01', invoiceId: null, ...over }
  financeData.results.push(row)
}

function seedInvoice() {
  financeData.deltas.set(SOURCE, '-5000')
  const invoice = mockInvoice(AN, '2026-11-01', { reference: 'HD-1' })
  financeData.invoices.push(invoice)
  return invoice
}

type User = ReturnType<typeof open>['user']
const button = (name: string) => inDialog().getByRole('button', { name })

async function fill(user: User, source = SOURCE) {
  await user.type(inDialog().getByLabelText('Mã đính chính nguồn'), source)
  await user.type(inDialog().getByLabelText('Lý do'), 'Đọc nhầm số')
}

async function reopen() {
  const app = open(`/tai-chinh/ket-qua/${RESULT}`)
  await app.user.click(await screen.findByRole('button', { name: 'Mở lại' }))
  await fill(app.user)
  return app
}

async function adjust(invoiceId: string, delta = '-5000') {
  const app = open(`/tai-chinh/hoa-don/${invoiceId}`)
  await app.user.click(await screen.findByRole('button', { name: 'Ghi điều chỉnh' }))
  await app.user.type(inDialog().getByLabelText('Số tiền điều chỉnh (đồng)'), delta)
  await fill(app.user)
  return app
}

describe('US-S2-F27-013 month results and linked corrections', () => {
  it('AC-S2-F27-013-01 shows the result, its invoice link and its revisions', async () => {
    const invoice = seedInvoice()
    seedResult()
    seedResult({ revision: '2', state: 'ISSUED', invoiceId: invoice.id, sourceCorrectionId: SOURCE })
    open(`/tai-chinh/ket-qua/${RESULT}`)
    expect(await screen.findByText('Nguyễn Văn An')).toBeInTheDocument()
    for (const [label, value] of [['Tháng tính tiền', '11/2026'], ['Trạng thái', 'Đã phát hành'], ['Dữ liệu', 'Đủ dữ liệu']]) {
      expect(screen.getByText(label, { selector: 'dt' }).nextElementSibling).toHaveTextContent(value)
    }
    expect(screen.getByRole('link', { name: 'Xem hóa đơn' })).toHaveAttribute('href', `/tai-chinh/hoa-don/${invoice.id}`)
    await screen.findByRole('table')
    expect(rows()).toHaveLength(2)
    expect(rows()[0]).toHaveTextContent('Không phải thu')
    expect(rows()[1]).toHaveTextContent(SOURCE)
  })

  it('AC-S2-F27-013-01 offers no reopening of a preview and shows not found for an unknown result', async () => {
    seedResult({ state: 'PREVIEW' })
    const first = open(`/tai-chinh/ket-qua/${RESULT}`)
    await screen.findByRole('table')
    expect(screen.queryByRole('button', { name: 'Mở lại' })).not.toBeInTheDocument()
    first.app.unmount()
    open(`/tai-chinh/ket-qua/${crypto.randomUUID()}`)
    expect(await screen.findByText('Không tìm thấy')).toBeInTheDocument()
  })

  it('AC-S2-F27-013-01 asks for nothing without the Finance role', async () => {
    seedResult()
    const sent = record()
    open(`/tai-chinh/ket-qua/${RESULT}`, ADMIN)
    expect(await screen.findByRole('heading', { name: /không có quyền/i })).toBeInTheDocument()
    expect(sent).toHaveLength(0)
  })

  it.each(['NO_CHARGE', 'ISSUED'] as const)('AC-S2-F27-013-02 reopens a %s result and reads it again', async (state) => {
    seedResult({ state })
    const sent = record()
    const { user } = await reopen()
    await user.click(button('Mở lại'))
    await noDialog()
    expect(posts(sent)).toHaveLength(1)
    expect(posts(sent)[0].path).toBe(`/billing-results/${RESULT}/reopen`)
    expect(json(posts(sent)[0])).toEqual({ requestId: expect.any(String), expectedRevision: '1', sourceCorrectionReference: SOURCE, reason: 'Đọc nhầm số' })
    await waitFor(() => expect(screen.getByText('Trạng thái', { selector: 'dt' }).nextElementSibling).toHaveTextContent('Tính thử'))
    await waitFor(() => expect(rows()).toHaveLength(2))
  })

  it('AC-S2-F27-013-03 posts the signed amount as typed and reads the invoice again', async () => {
    const invoice = seedInvoice()
    const sent = record()
    const { user } = await adjust(invoice.id)
    await user.click(button('Ghi điều chỉnh'))
    await noDialog()
    expect(posts(sent)).toHaveLength(1)
    expect(posts(sent)[0].path).toBe(`/invoices/${invoice.id}/adjustments`)
    expect(json(posts(sent)[0])).toEqual({ requestId: expect.any(String), expectedRevision: '1', sourceCorrectionReference: SOURCE, serviceMonth: '2026-11-01', deltaVnd: '-5000', reason: 'Đọc nhầm số' })
    expect(await screen.findByText('-5.000 đ')).toBeInTheDocument()
    expect(sent.filter((s) => s.method === 'GET' && s.path === `/invoices/${invoice.id}`).length).toBeGreaterThan(1)
  })

  it('AC-S2-F27-013-03 sends nothing for zero, a fraction, grouped digits or a missing source', async () => {
    const invoice = seedInvoice()
    const sent = record()
    const { user } = await adjust(invoice.id, '0')
    const amount = inDialog().getByLabelText('Số tiền điều chỉnh (đồng)')
    for (const bad of ['0', '1.5', '5 000', '+5000']) {
      await user.clear(amount)
      await user.type(amount, bad)
      await user.click(button('Ghi điều chỉnh'))
      expect(inDialog().getByText(/Hãy nhập số nguyên khác 0/)).toBeInTheDocument()
    }
    await user.clear(inDialog().getByLabelText('Mã đính chính nguồn'))
    await user.click(button('Ghi điều chỉnh'))
    expect(inDialog().getByText('Hãy nhập đúng mã đính chính.')).toBeInTheDocument()
    expect(posts(sent)).toHaveLength(0)
  })

  it('AC-S2-F27-013-03 is not offered on the figures of an earlier moment', async () => {
    const invoice = seedInvoice()
    const reference = { referenceId: crypto.randomUUID(), asOf: '2026-12-01T03:00:00Z', ledgerRevision: '1' }
    financeData.references.push(reference)
    open(`/tai-chinh/hoa-don/${invoice.id}?reference=${reference.referenceId}`)
    await screen.findByRole('heading', { level: 1, name: 'HD-1' })
    expect(screen.queryByRole('button', { name: 'Ghi điều chỉnh' })).not.toBeInTheDocument()
  })

  it('AC-S2-F27-013-04 says that the amount or origin does not match and nothing was posted', async () => {
    const invoice = seedInvoice()
    const first = await adjust(invoice.id, '9000')
    await first.user.click(button('Ghi điều chỉnh'))
    expect(await inDialog().findByText('Số tiền hoặc đính chính nguồn không khớp. Chưa có gì được ghi.')).toBeInTheDocument()
    expect(financeData.adjustments).toHaveLength(0)
    first.app.unmount()

    seedResult()
    financeData.deltas.clear()
    const second = await reopen()
    await second.user.click(button('Mở lại'))
    expect(await inDialog().findByText('Số tiền hoặc đính chính nguồn không khớp. Chưa có gì được ghi.')).toBeInTheDocument()
    expect(financeData.results).toHaveLength(1)
  })

  it('AC-S2-F27-013-04 reads the invoice again on a newer revision and then sends that revision', async () => {
    const invoice = seedInvoice()
    const sent = record()
    const { user } = await adjust(invoice.id)
    invoice.revision = '2'
    await user.click(button('Ghi điều chỉnh'))
    expect(await inDialog().findByText(/Dữ liệu vừa thay đổi/)).toBeInTheDocument()
    await waitFor(() => expect(sent.filter((s) => s.method === 'GET' && s.path === `/invoices/${invoice.id}`).length).toBeGreaterThan(1))
    await waitFor(async () => {
      await user.click(button('Ghi điều chỉnh'))
      expect(json(posts(sent).slice(-1)[0]).expectedRevision).toBe('2')
    })
    await noDialog()
    const ids = posts(sent).map((s) => json(s).requestId)
    expect(new Set(ids).size).toBe(ids.length)
  })

  it('AC-S2-F27-013-04 marks the form on VALIDATION_FAILED', async () => {
    const invoice = seedInvoice()
    const { user } = await adjust(invoice.id)
    server.use(
      http.post('/api/finance/invoices/:id/adjustments', () =>
        HttpResponse.json({ success: false, data: null, error: { code: 'VALIDATION_FAILED', message: 'server text', details: [{ field: 'deltaVnd', code: 'INVALID', message: 'Invalid deltaVnd.' }] } }, { status: 400 }),
      ),
    )
    await user.click(button('Ghi điều chỉnh'))
    await waitFor(() => expect(inDialog().getByLabelText('Số tiền điều chỉnh (đồng)')).toHaveAttribute('aria-invalid', 'true'))
    expect(inDialog().getByLabelText('Lý do')).toHaveValue('Đọc nhầm số')
  })
})
