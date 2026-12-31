import { fireEvent, screen, waitFor, within } from '@testing-library/react'
import { afterEach, describe, expect, it } from 'vitest'
import { financeData, mockInvoice } from '../../mocks/finance'
import { server } from '../../mocks/server'
import { failWith } from '../../test/helpers'
import { AN } from './billingTestUtils'
import { json, open, posts, record } from './testUtils'

afterEach(() => server.events.removeAllListeners())

function seed() {
  financeData.clock = '2026-12-10T02:00:00Z'
  const invoice = mockInvoice(AN, '2026-11-01', { reference: 'HD-1' })
  financeData.invoices.push(invoice)
  return invoice
}

async function askPast(user: ReturnType<typeof open>['user']) {
  fireEvent.change(await screen.findByLabelText('Số liệu tại thời điểm'), { target: { value: '2026-12-01T08:00' } })
  await user.click(screen.getByRole('button', { name: 'Xem số liệu' }))
}

describe('US-S2-F27-009 past balances', () => {
  it('AC-S2-F27-009-01 retains a reference that the list and the invoice use', async () => {
    const invoice = seed()
    const sent = record()
    const { app, user } = open('/tai-chinh/hoa-don')
    await screen.findByRole('table')
    await askPast(user)
    expect(await screen.findByText('Số liệu tại thời điểm 08:00 01/12/2026')).toBeInTheDocument()
    expect(json(posts(sent)[0])).toEqual({ requestId: expect.any(String), asOf: '2026-12-01T01:00:00.000Z' })
    const id = financeData.references.find((r) => r.asOf === '2026-12-01T01:00:00.000Z')!.referenceId
    expect(app.location()).toBe(`/tai-chinh/hoa-don?reference=${id}`)
    expect(sent[sent.length - 1].query.get('referenceId')).toBe(id)
    await user.click(within(screen.getByRole('table')).getByRole('link', { name: 'HD-1' }))
    expect(await screen.findByRole('heading', { level: 1, name: 'HD-1' })).toBeInTheDocument()
    expect(screen.getByText('08:00 01/12/2026')).toBeInTheDocument()
    expect(sent.find((s) => s.path === `/invoices/${invoice.id}`)!.query.get('referenceId')).toBe(id)
  })

  it('AC-S2-F27-009-02 shows a refused time and stays until current figures are chosen', async () => {
    seed()
    failWith('post', '/api/finance/balance-references', 400, 'VALIDATION_FAILED')
    const { user } = open('/tai-chinh/hoa-don')
    await askPast(user)
    expect(await screen.findByText('Thông tin chưa hợp lệ. Hãy kiểm tra lại.')).toBeInTheDocument()
    await user.click(screen.getByRole('button', { name: 'Số liệu hiện tại' }))
    await waitFor(() => expect(screen.queryByText('Thông tin chưa hợp lệ. Hãy kiểm tra lại.')).not.toBeInTheDocument())
  })

  it('AC-S2-F27-009-02 shows an unknown reference and goes back only when asked', async () => {
    seed()
    const sent = record()
    const { app, user } = open(`/tai-chinh/hoa-don?reference=${crypto.randomUUID()}`)
    expect(await screen.findByText('Không tìm thấy mốc số liệu này.')).toBeInTheDocument()
    expect(screen.queryByRole('table')).not.toBeInTheDocument()
    expect(sent.filter((s) => s.path === '/invoices')).toHaveLength(1)
    await user.click(screen.getByRole('button', { name: 'Số liệu hiện tại' }))
    expect(await screen.findByRole('table')).toBeInTheDocument()
    expect(app.location()).toBe('/tai-chinh/hoa-don')
  })
})
