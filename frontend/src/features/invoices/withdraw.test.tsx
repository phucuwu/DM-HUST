import { screen, within } from '@testing-library/react'
import { http, HttpResponse } from 'msw'
import { afterEach, describe, expect, it, vi } from 'vitest'
import * as files from '../applications/files'
import { CLAIM_PENDING, INVOICE_OPEN, paymentData } from '../../mocks/payments'
import { server } from '../../mocks/server'
import { dialog } from '../housing/testUtils'
import { noDialog } from '../residency/testUtils'
import { open, record } from './testUtils'

afterEach(() => {
  server.events.removeAllListeners()
  vi.restoreAllMocks()
})

const pending = () => paymentData.claims.find((c) => c.id === CLAIM_PENDING)!
const claimCard = async (status: string) => (await screen.findByText(status)).closest('li')!
const confirm = () => within(dialog()).getByRole('button', { name: 'Rút báo cáo' })

async function start() {
  const ctx = open(`/hoa-don/${INVOICE_OPEN}`)
  await ctx.user.click(within(await claimCard('Chờ xác nhận')).getByRole('button', { name: 'Rút báo cáo' }))
  return ctx
}

describe('US-S2-F28-005 withdraw and download', () => {
  it('AC-S2-F28-005-01 withdraws with a requestId and reads the invoice again', async () => {
    const sent = record()
    const { user } = await start()
    expect(within(dialog()).getByText('Rút báo cáo không ảnh hưởng đến số tiền bạn đã chuyển.')).toBeInTheDocument()
    await user.click(confirm())
    expect(await screen.findByText('Đã rút báo cáo.')).toBeInTheDocument()
    await noDialog()
    expect(await screen.findByText('Đã rút')).toBeInTheDocument()
    const post = sent.find((r) => r.method === 'POST')!
    expect(new URL(post.url).pathname).toBe(`/api/me/payment-claims/${CLAIM_PENDING}/withdraw`)
    expect(Object.keys((await post.json()) as object)).toEqual(['requestId'])
  })

  it('AC-S2-F28-005-01 keeps the requestId when the answer was lost', async () => {
    const ids: string[] = []
    let lost = true
    server.use(
      http.post('/api/me/payment-claims/:id/withdraw', async ({ request }) => {
        ids.push(((await request.clone().json()) as { requestId: string }).requestId)
        if (!lost) return undefined
        lost = false
        return HttpResponse.error()
      }),
    )
    const { user } = await start()
    await user.click(confirm())
    expect(await within(dialog()).findByText(/Chưa nhận được phản hồi/)).toBeInTheDocument()
    await user.click(confirm())
    expect(await screen.findByText('Đã rút báo cáo.')).toBeInTheDocument()
    expect(ids).toHaveLength(2)
    expect(ids[1]).toBe(ids[0])
  })

  it('AC-S2-F28-005-02 says the claim is no longer pending and reloads; only pending claims have the button', async () => {
    const { user } = await start()
    pending().status = 'CONFIRMED'
    await user.click(confirm())
    expect(await screen.findByText(/Yêu cầu này đã được xử lý hoặc đã rút/)).toBeInTheDocument()
    await noDialog()
    expect(await screen.findByText('Đã xác nhận')).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Rút báo cáo' })).not.toBeInTheDocument()
  })

  it.each(['Chờ xác nhận', 'Bị từ chối'])('AC-S2-F28-005-03 saves the proof of a claim "%s" as a file', async (status) => {
    const save = vi.spyOn(files, 'saveAs').mockImplementation(() => undefined)
    const { user, app } = open(`/hoa-don/${INVOICE_OPEN}`)
    await user.click(within(await claimCard(status)).getByRole('button', { name: 'Tải chứng từ' }))
    await vi.waitFor(() => expect(save).toHaveBeenCalledWith(expect.anything(), 'payment-claim.pdf'))
    expect(app.container.querySelector('iframe, embed, object, a[href^="blob:"]')).toBeNull()
  })
})
