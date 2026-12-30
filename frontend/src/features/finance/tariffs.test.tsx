import { screen, waitFor } from '@testing-library/react'
import { afterEach, describe, expect, it } from 'vitest'
import { ASSIGNMENT_E, ASSIGNMENT_E_REVISION, financeData, METER_E } from '../../mocks/finance'
import { server } from '../../mocks/server'
import { failWith } from '../../test/helpers'
import { inDialog, json, noDialog, open, posts, record, rows } from './testUtils'

afterEach(() => server.events.removeAllListeners())

const tariffTable = async () => (await screen.findByText('3200.5')).closest('table')!

async function add(user: ReturnType<typeof open>['user'], month: string, price: string) {
  await user.click(await screen.findByRole('button', { name: 'Thêm đơn giá' }))
  await user.type(inDialog().getByLabelText('Tháng áp dụng'), month)
  await user.type(inDialog().getByLabelText('Đơn giá (đ)'), price)
  await user.click(inDialog().getByRole('button', { name: 'Lưu' }))
}

describe('US-S2-F27-003 tariffs', () => {
  it('AC-S2-F27-003-01 lists the tariffs of the assignment as sent', async () => {
    financeData.clock = '2026-12-10T00:00:00Z'
    const sent = record()
    open(`/tai-chinh/cong-to/${METER_E}`)
    const table = await tariffTable()
    expect(rows(table).map((r) => [...r.querySelectorAll('td')].slice(0, 3).map((c) => c.textContent).join(''))).toEqual(['01/20993200.5Có hiệu lực', '01/2098—Đã hủy', '12/20263000Có hiệu lực'])
    expect(sent.find((s) => s.path === '/utility-tariffs')!.query.get('meterAssignmentId')).toBe(ASSIGNMENT_E)
  })

  it('AC-S2-F27-003-02 records a tariff with the typed string and the assignment revision', async () => {
    financeData.clock = '2026-12-10T00:00:00Z'
    const sent = record()
    const { user } = open(`/tai-chinh/cong-to/${METER_E}`)
    await add(user, '2027-01', '0.000001')
    await noDialog()
    expect(json(posts(sent)[0])).toEqual({
      requestId: expect.any(String),
      meterAssignmentId: ASSIGNMENT_E,
      expectedRevision: ASSIGNMENT_E_REVISION,
      utility: 'ELECTRICITY',
      effectiveMonth: '2027-01-01',
      unitPrice: '0.000001',
    })
    expect(await screen.findByText('0.000001')).toBeInTheDocument()
  })

  it.each([
    ['TARIFF_CONFLICT', 409, 'Tháng này không nhận được đơn giá: đã qua, đã bị khóa hoặc đã có đơn giá.'],
    ['REVISION_CONFLICT', 409, 'Dữ liệu vừa thay đổi nên chưa có gì được ghi. Trang đã được tải lại, hãy kiểm tra rồi làm lại.'],
    ['VALIDATION_FAILED', 400, 'Thông tin chưa hợp lệ. Hãy kiểm tra lại.'],
  ])('AC-S2-F27-003-03 shows %s on the form and keeps the typed values', async (code, status, message) => {
    const sent = record()
    failWith('post', '/api/finance/utility-tariffs', status, code)
    const { user } = open(`/tai-chinh/cong-to/${METER_E}`)
    await add(user, '2027-01', '3100')
    expect(await inDialog().findByText(message)).toBeInTheDocument()
    expect(inDialog().getByLabelText('Tháng áp dụng')).toHaveValue('2027-01')
    expect(inDialog().getByLabelText('Đơn giá (đ)')).toHaveValue('3100')
    if (code === 'REVISION_CONFLICT') {
      await waitFor(() => expect(sent.filter((s) => s.path.endsWith('/assignments') && s.method === 'GET')).toHaveLength(2))
    }
  })

  it('AC-S2-F27-003-03 refuses a price outside the pattern before any request', async () => {
    const sent = record()
    const { user } = open(`/tai-chinh/cong-to/${METER_E}`)
    await add(user, '2027-01', '1.1234567')
    expect(inDialog().getByText(/tối đa 12 chữ số/)).toBeInTheDocument()
    expect(posts(sent)).toEqual([])
  })
})
