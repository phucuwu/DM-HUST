import { screen, waitFor } from '@testing-library/react'
import { beforeAll, describe, expect, it } from 'vitest'
import { CLAIM_PENDING, paymentData } from '../../../mocks/payments'
import { dialog, gets, open, posted, record, stubNativeFiles } from './testUtils'

beforeAll(stubNativeFiles)

async function openRejection() {
  const sent = record()
  const app = open('/tai-chinh/thanh-toan')
  await app.user.click(await screen.findByRole('button', { name: 'Xem yêu cầu FT26344000001' }))
  await app.user.click(screen.getByRole('button', { name: 'Từ chối' }))
  return { ...app, sent, confirm: () => app.user.click(dialog('Từ chối').getByRole('button', { name: 'Từ chối' })) }
}

const REJECT = `/payment-claims/${CLAIM_PENDING}/reject`

describe('reject a claim', () => {
  it('AC-S2-F28-007-01 sends the reason and reads the queue again', async () => {
    const { user, sent, confirm } = await openRejection()
    await user.type(dialog('Từ chối').getByLabelText('Lý do từ chối'), 'Không thấy trên sao kê')
    await confirm()

    expect(await screen.findByText('Đã từ chối yêu cầu.')).toBeInTheDocument()
    expect(await screen.findByText('Không có yêu cầu nào đang chờ xác nhận.')).toBeInTheDocument()
    const body = (await posted(sent, REJECT)[0]!.json()) as Record<string, string>
    expect(Object.keys(body).sort()).toEqual(['reason', 'requestId'])
    expect(body.reason).toBe('Không thấy trên sao kê')
  })

  it('AC-S2-F28-007-02 refuses an empty reason before any request', async () => {
    const { sent, confirm } = await openRejection()
    await confirm()

    expect(await screen.findByText('Hãy nhập lý do.')).toBeInTheDocument()
    expect(posted(sent, REJECT)).toHaveLength(0)
  })

  it('AC-S2-F28-007-02 says that the claim was already handled and reloads the queue', async () => {
    const { user, sent, confirm } = await openRejection()
    paymentData.claims.find((c) => c.id === CLAIM_PENDING)!.status = 'WITHDRAWN'
    await user.type(dialog('Từ chối').getByLabelText('Lý do từ chối'), 'Sai số tiền')
    const before = gets(sent, '/api/finance/payment-claims').length
    await confirm()

    expect(await screen.findByText(/đã được xử lý hoặc đã rút/)).toBeInTheDocument()
    await waitFor(() => expect(gets(sent, '/api/finance/payment-claims').length).toBeGreaterThan(before))
    expect(await screen.findByText('Không có yêu cầu nào đang chờ xác nhận.')).toBeInTheDocument()
  })
})
