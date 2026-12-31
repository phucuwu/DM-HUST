import { screen, within } from '@testing-library/react'
import { http, HttpResponse } from 'msw'
import { afterEach, describe, expect, it } from 'vitest'
import { INVOICE_OPEN, paymentData } from '../../mocks/payments'
import { server } from '../../mocks/server'
import { formatVndText } from '../../shared/format'
import { refuse } from '../residency/testUtils'
import { FINANCE, open, record } from './testUtils'

afterEach(() => server.events.removeAllListeners())

const amount = (value: string) => formatVndText(value)

describe('US-S2-F28-001 my invoices', () => {
  it('AC-S2-F28-001-01 lists the own invoices with status, amount due, credit and overdue', async () => {
    const sent = record()
    const { app, user } = open('/hoa-don')
    const table = await screen.findByRole('table')
    const [first, second, ...others] = within(table).getAllByRole('row').slice(1)
    expect(others).toEqual([])
    expect(first).toHaveTextContent('HD-2026-12-0001')
    expect(first).toHaveTextContent('01/12/2026')
    expect(first).toHaveTextContent('15/12/2026')
    expect(first).toHaveTextContent('Chưa thanh toán')
    expect(first).toHaveTextContent('Quá hạn')
    expect(first).toHaveTextContent(amount('438700'))
    expect(second).toHaveTextContent('Đã thanh toán')
    expect(second).not.toHaveTextContent('Quá hạn')
    expect(second).toHaveTextContent(amount('1300'))
    const query = new URL(sent[0].url).searchParams
    expect(Object.fromEntries(query)).toEqual({ page: '0', size: '20', sort: 'issuedAt,desc' })

    await user.click(screen.getByRole('link', { name: 'HD-2026-12-0001' }))
    expect(await screen.findByRole('heading', { level: 1, name: 'HD-2026-12-0001' })).toBeInTheDocument()
    expect(app.location()).toBe(`/hoa-don/${INVOICE_OPEN}`)
  })

  it('AC-S2-F28-001-02 gives a non-student no entry and no invoice', async () => {
    const sent = record()
    open('/hoa-don', FINANCE)
    expect(await screen.findByText('Bạn không có quyền xem trang này', { exact: false })).toBeInTheDocument()
    expect(screen.queryByRole('link', { name: 'Hóa đơn của tôi' })).not.toBeInTheDocument()
    expect(sent).toEqual([])
  })

  it('AC-S2-F28-001-02 shows the forbidden page for a FORBIDDEN answer', async () => {
    refuse('get', '/api/me/invoices', 'FORBIDDEN', 403)
    open('/hoa-don')
    expect(await screen.findByText('Bạn không có quyền xem trang này', { exact: false })).toBeInTheDocument()
    expect(screen.queryByRole('table')).not.toBeInTheDocument()
  })

  it('AC-S2-F28-001-03 says that balances are unavailable and offers to try again', async () => {
    let down = true
    server.use(http.get('/api/me/invoices', () => (down ? HttpResponse.json({ success: false, data: null, error: { code: 'PAYMENT_BALANCE_UNAVAILABLE', message: 'server text', details: [] } }, { status: 503 }) : undefined)))
    const { user } = open('/hoa-don')
    expect(await screen.findByText('Hiện chưa lấy được số dư. Vui lòng thử lại sau.')).toBeInTheDocument()
    expect(screen.queryByRole('table')).not.toBeInTheDocument()
    expect(screen.queryByText('Bạn chưa có hóa đơn nào.')).not.toBeInTheDocument()
    expect(paymentData.invoices).not.toEqual([])

    down = false
    await user.click(screen.getByRole('button', { name: 'Thử lại' }))
    expect(await screen.findByRole('table')).toBeInTheDocument()
  })
})
