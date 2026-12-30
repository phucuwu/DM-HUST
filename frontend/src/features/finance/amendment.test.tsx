import { screen, waitFor } from '@testing-library/react'
import { afterAll, afterEach, beforeAll, describe, expect, it, vi } from 'vitest'
import { financeData, METER_E, TARIFF_FUTURE } from '../../mocks/finance'
import { server } from '../../mocks/server'
import { failWith } from '../../test/helpers'
import { inDialog, json, noDialog, open, posts, record, rows, stubNativeFiles } from './testUtils'

beforeAll(stubNativeFiles)
afterAll(() => vi.unstubAllGlobals())
afterEach(() => server.events.removeAllListeners())

async function amend(name: string, price?: string, confirm = 'Đổi giá') {
  const app = open(`/tai-chinh/cong-to/${METER_E}`)
  await app.user.click(await screen.findByRole('button', { name }))
  if (price) await app.user.type(inDialog().getByLabelText('Đơn giá (đ)'), price)
  await app.user.type(inDialog().getByLabelText('Lý do'), 'Theo quyết định mới')
  await app.user.upload(inDialog().getByLabelText('Tệp chứng từ (CSV, TXT, JSON)'), new File(['qd'], 'qd.txt', { type: 'text/plain' }))
  await app.user.click(inDialog().getByRole('button', { name: confirm }))
  return app
}

describe('US-S2-F27-012 change a future tariff', () => {
  it('AC-S2-F27-012-01 lists the revisions of a tariff', async () => {
    financeData.tariffs.push({ ...financeData.tariffs.find((x) => x.id === TARIFF_FUTURE)!, unitPrice: null, cancelled: true, revision: '2' })
    const sent = record()
    const { user } = open(`/tai-chinh/cong-to/${METER_E}`)
    await user.click(await screen.findByRole('button', { name: 'Lịch sử đơn giá tháng 01/2099' }))
    await inDialog().findByRole('table')
    expect(rows(inDialog().getByRole('table')).map((r) => r.textContent)).toEqual(['13200.5Có hiệu lực', '2—Đã hủy'])
    const request = sent.find((s) => s.path === `/utility-tariffs/${TARIFF_FUTURE}/history`)!
    expect(request.query.toString()).toBe('page=0&size=20')
  })

  it.each([
    ['Đổi giá tháng 01/2099', '3300', 'Đổi giá', 'SUPERSEDE_FUTURE', '3300'],
    ['Hủy đơn giá tháng 01/2099', undefined, 'Hủy đơn giá', 'CANCEL_FUTURE', null],
  ])('AC-S2-F27-012-02 posts %s after the upload', async (name, price, confirm, action, unitPrice) => {
    const sent = record()
    await amend(name, price, confirm)
    await noDialog()
    const [upload, command] = posts(sent)
    expect(upload.query.get('kind')).toBe('CORRECTION')
    expect(command.path).toBe(`/utility-tariffs/${TARIFF_FUTURE}/amendments`)
    expect(json(command)).toEqual({
      requestId: expect.any(String),
      expectedRevision: '1',
      sourceCorrectionId: expect.any(String),
      action,
      unitPrice,
      reason: 'Theo quyết định mới',
      evidenceReference: financeData.evidence[0].id,
    })
  })

  it('AC-S2-F27-012-02 offers no change on past or cancelled tariffs and no correction of an effective one', async () => {
    open(`/tai-chinh/cong-to/${METER_E}`)
    await screen.findByRole('button', { name: 'Đổi giá tháng 01/2099' })
    expect(screen.getAllByRole('button', { name: /^Đổi giá tháng/ })).toHaveLength(1)
    expect(screen.queryByText(/CORRECT_EFFECTIVE/)).not.toBeInTheDocument()
  })

  it.each([
    ['TARIFF_CONFLICT', /Tháng này không nhận được đơn giá/],
    ['REVISION_CONFLICT', /Dữ liệu vừa thay đổi/],
    ['EVIDENCE_CONFLICT', /Chứng từ không dùng được/],
  ])('AC-S2-F27-012-03 shows %s and reads the tariffs again', async (code, message) => {
    failWith('post', '/api/finance/utility-tariffs/:id/amendments', 409, code)
    const sent = record()
    await amend('Đổi giá tháng 01/2099', '3300')
    expect(await inDialog().findByText(message)).toBeInTheDocument()
    await waitFor(() => expect(sent.filter((s) => s.method === 'GET' && s.path === '/utility-tariffs')).toHaveLength(2))
  })
})
