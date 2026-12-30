import { screen } from '@testing-library/react'
import type { UserEvent } from '@testing-library/user-event'
import { http, HttpResponse } from 'msw'
import { beforeAll, describe, expect, it } from 'vitest'
import { server } from '../../../mocks/server'
import { ACCOUNT_VERSION, paymentData } from '../../../mocks/payments'
import { dialog, open, posted, record, stubNativeFiles } from './testUtils'

beforeAll(stubNativeFiles)

const QR = `/receiving-instructions/${ACCOUNT_VERSION}/qr`
const png = () => new File(['png'], 'qr.png', { type: 'image/png' })

async function page() {
  const sent = record()
  const app = open('/tai-chinh/tai-khoan-nhan')
  await app.user.click(await screen.findByRole('button', { name: 'Tải QR cho tài khoản 0000123456789' }))
  return { ...app, sent }
}

async function send(user: UserEvent, file = png()) {
  const form = dialog('Tải QR')
  await user.upload(form.getByLabelText('Ảnh QR của ngân hàng (PNG, JPG)'), file)
  await user.click(form.getByRole('button', { name: 'Tải QR' }))
  return form
}

describe('QR image', () => {
  it('AC-S2-F28-012-01 sends the request id and the image only', async () => {
    const { user, sent } = await page()
    paymentData.qr.clear()
    await send(user)

    expect(await screen.findByText('Đã gắn mã QR.')).toBeInTheDocument()
    const body = await posted(sent, QR)[0]!.formData()
    expect([...body.keys()].sort()).toEqual(['qr', 'requestId'])
    expect(posted(sent, QR)[0]!.method).toBe('PUT')
  })

  it('AC-S2-F28-012-02 says that this version already has a QR', async () => {
    const { user } = await page()
    const form = await send(user)

    expect(await form.findByText(/Phiên bản này đã có mã QR/)).toBeInTheDocument()
  })

  it.each([
    [400, 'INVALID_CONTENT', /Không đọc được nội dung tệp/],
    [413, 'TOO_LARGE', /Tệp quá lớn/],
    [415, 'UNSUPPORTED_MEDIA', /Loại tệp không được hỗ trợ/],
  ])('AC-S2-F28-012-02 says why the image is refused: %i %s', async (status, code, text) => {
    const { user } = await page()
    server.use(http.put('/api/finance/receiving-instructions/:id/qr', () => HttpResponse.json({ success: false, data: null, error: { code, message: 'server', details: [] } }, { status })))
    const form = await send(user)

    expect(await form.findByText(text)).toBeInTheDocument()
  })
})
