import { File as NodeFile } from 'node:buffer'
import { screen, within } from '@testing-library/react'
import type { UserEvent } from '@testing-library/user-event'
import { http, HttpResponse } from 'msw'
import { afterAll, afterEach, beforeAll, describe, expect, it, vi } from 'vitest'
import { CLAIM_REJECTED, INVOICE_OPEN, paymentData } from '../../mocks/payments'
import { server } from '../../mocks/server'
import { formatVndText } from '../../shared/format'
import { dialog } from '../housing/testUtils'
import { fact, noDialog, refuse } from '../residency/testUtils'
import { open, record, stubNativeFiles } from './testUtils'

beforeAll(stubNativeFiles)
afterAll(() => vi.unstubAllGlobals())
afterEach(() => server.events.removeAllListeners())

const URL_CLAIMS = '/api/me/invoices/:id/payment-claims'
const pdf = (name = 'bien-lai.pdf', type = 'application/pdf', size = 8) => new NodeFile(['x'.repeat(size)], name, { type }) as unknown as File
const fileInput = () => dialog().querySelector<HTMLInputElement>('input[type="file"]')!
const inDialog = () => within(dialog())

async function start(path = `/hoa-don/${INVOICE_OPEN}`, button = 'Báo đã chuyển khoản') {
  const ctx = open(path)
  await ctx.user.click(await screen.findByRole('button', { name: button }))
  return ctx
}

async function fill(user: UserEvent, { amount = '200000', file = pdf() as File | null } = {}) {
  await user.type(inDialog().getByLabelText('Ngày chuyển khoản'), '2026-12-11')
  if (amount) await user.type(inDialog().getByLabelText('Số tiền đã chuyển (đồng)'), amount)
  await user.type(inDialog().getByLabelText('Mã giao dịch ngân hàng'), 'FT26345000777')
  if (file) await user.upload(fileInput(), file)
}

const send = (user: UserEvent) => user.click(inDialog().getByRole('button', { name: 'Gửi báo cáo' }))
const posts = (sent: Request[]) => sent.filter((r) => r.method === 'POST')

describe('US-S2-F28-004 report a transfer', () => {
  it('AC-S2-F28-004-01 sends the five parts and shows the claim as waiting', async () => {
    const sent = record()
    const { user } = await start()
    await fill(user)
    await send(user)
    expect(await screen.findByText('Đã gửi báo cáo, đang chờ xác nhận.')).toBeInTheDocument()
    await noDialog()
    expect(await screen.findByText('FT26345000777')).toBeInTheDocument()
    expect(screen.getAllByText('Chờ xác nhận')).toHaveLength(2)
    expect(fact('Còn phải nộp')).toHaveTextContent(formatVndText('438700'))

    const form = await posts(sent)[0].formData()
    expect([...form.keys()].sort()).toEqual(['evidence', 'reportedAmountVnd', 'reportedDate', 'reportedReference', 'requestId'])
    expect(form.get('reportedDate')).toBe('2026-12-11')
    expect(form.get('reportedAmountVnd')).toBe('200000')
    expect((form.get('evidence') as File).name).toBe('bien-lai.pdf')
  })

  it('AC-S2-F28-004-02 marks missing fields and sends nothing', async () => {
    const sent = record()
    const { user } = await start()
    await send(user)
    expect(inDialog().getAllByText('Không được để trống.')).toHaveLength(3)
    expect(inDialog().getByText('Hãy chọn tệp chứng từ.')).toBeInTheDocument()
    expect(posts(sent)).toEqual([])
  })

  it.each([
    ['0', pdf(), 'Nhập số nguyên lớn hơn 0, không có dấu phân cách.'],
    ['12.5', pdf(), 'Nhập số nguyên lớn hơn 0, không có dấu phân cách.'],
    ['200000', pdf('anh.gif', 'image/gif'), 'Chỉ nhận tệp JPEG, PNG hoặc PDF.'],
    ['200000', pdf('to.pdf', 'application/pdf', 5_242_881), 'Tệp quá lớn (tối đa 5 MB).'],
  ])('AC-S2-F28-004-02 refuses amount %s or the file before any request (%#)', async (amount, file, message) => {
    const sent = record()
    const { user } = await start()
    await fill(user, { amount, file })
    await send(user)
    expect(inDialog().getByText(message)).toBeInTheDocument()
    expect(posts(sent)).toEqual([])
  })

  it.each([
    ['INVALID_CONTENT', 400, 'Không đọc được nội dung tệp, hoặc nội dung không hợp lệ.'],
    ['TOO_LARGE', 413, 'Tệp quá lớn.'],
    ['UNSUPPORTED_MEDIA', 415, 'Loại tệp không được hỗ trợ.'],
    ['VALIDATION_FAILED', 400, 'Thông tin chưa hợp lệ. Hãy kiểm tra lại.'],
  ])('AC-S2-F28-004-02 keeps the typed values on %s', async (code, status, message) => {
    refuse('post', URL_CLAIMS, code, status)
    const { user } = await start()
    await fill(user)
    await send(user)
    expect(await inDialog().findByText(message)).toBeInTheDocument()
    expect(inDialog().getByLabelText('Số tiền đã chuyển (đồng)')).toHaveValue('200000')
    expect(inDialog().getByLabelText('Mã giao dịch ngân hàng')).toHaveValue('FT26345000777')
    expect(inDialog().getByText('bien-lai.pdf')).toBeInTheDocument()
  })

  it('AC-S2-F28-004-03 sends the earlier claim with "Gửi lại"', async () => {
    const sent = record()
    const { user } = await start(undefined, 'Gửi lại')
    await fill(user)
    await send(user)
    expect(await screen.findByText('Đã gửi báo cáo, đang chờ xác nhận.')).toBeInTheDocument()
    expect((await posts(sent)[0].formData()).get('priorClaimId')).toBe(CLAIM_REJECTED)
  })

  it('AC-S2-F28-004-03 reloads the invoice on a claim state conflict', async () => {
    const { user } = await start(undefined, 'Gửi lại')
    paymentData.claims.find((c) => c.id === CLAIM_REJECTED)!.status = 'CONFIRMED'
    await fill(user)
    await send(user)
    expect(await screen.findByText(/Yêu cầu này đã được xử lý hoặc đã rút/)).toBeInTheDocument()
    await noDialog()
    expect(await screen.findByText('Đã xác nhận')).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Gửi lại' })).not.toBeInTheDocument()
  })

  it('AC-S2-F28-004-04 keeps the requestId for the same values after a lost answer, and renews it on a change', async () => {
    const ids: unknown[] = []
    let lost = 3
    server.use(
      http.post(URL_CLAIMS, async ({ request }) => {
        ids.push((await request.clone().formData()).get('requestId'))
        return lost-- > 0 ? HttpResponse.error() : undefined
      }),
    )
    const { user } = await start()
    await fill(user)
    await send(user)
    expect(await inDialog().findByText(/Chưa nhận được phản hồi/)).toBeInTheDocument()
    await send(user)
    await vi.waitFor(() => expect(ids).toHaveLength(2))
    expect(ids[1]).toBe(ids[0])

    await vi.waitFor(() => expect(inDialog().getByRole('button', { name: 'Gửi báo cáo' })).toBeEnabled())
    await user.type(inDialog().getByLabelText('Số tiền đã chuyển (đồng)'), '0')
    await send(user)
    await vi.waitFor(() => expect(ids).toHaveLength(3))
    expect(ids[2]).not.toBe(ids[0])

    await vi.waitFor(() => expect(inDialog().getByRole('button', { name: 'Gửi báo cáo' })).toBeEnabled())
    await user.upload(fileInput(), pdf('khac.pdf'))
    await send(user)
    await vi.waitFor(() => expect(ids).toHaveLength(4))
    expect(ids[3]).not.toBe(ids[2])
    expect(await screen.findByText('Đã gửi báo cáo, đang chờ xác nhận.')).toBeInTheDocument()
  })
})
