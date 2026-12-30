import { fireEvent, screen, waitFor, within } from '@testing-library/react'
import type { UserEvent } from '@testing-library/user-event'
import { beforeAll, describe, expect, it } from 'vitest'
import { ACCOUNT_VERSION, paymentData } from '../../../mocks/payments'
import { server } from '../../../mocks/server'
import { dialog, gets, open, posted, record, stubNativeFiles } from './testUtils'

beforeAll(stubNativeFiles)

const PATH = '/api/finance/receiving-instructions'

let answered = 0

async function page() {
  const sent = record()
  answered = 0
  server.events.on('response:mocked', ({ request }) => {
    if (request.method === 'GET' && request.url.includes(PATH)) answered += 1
  })
  const app = open('/tai-chinh/tai-khoan-nhan')
  await screen.findByRole('cell', { name: '0000123456789' })
  return { ...app, sent }
}

async function change(user: UserEvent, time?: string, meanwhile?: () => void) {
  await user.click(screen.getByRole('button', { name: 'Đổi tài khoản' }))
  const form = dialog('Đổi tài khoản')
  await user.type(form.getByLabelText('Ngân hàng'), 'MB Bank')
  await user.type(form.getByLabelText('Người thụ hưởng'), 'KTX MOI')
  await user.type(form.getByLabelText('Số tài khoản'), '9999000011')
  await user.type(form.getByLabelText('Lý do'), 'Đổi tài khoản thu')
  if (time) fireEvent.change(form.getByLabelText(/^Hiệu lực từ/), { target: { value: time } })
  await waitFor(() => expect(form.getByRole('button', { name: 'Lưu thay đổi' })).toBeEnabled())
  // The page read the list once, the dialog reads it again.
  await waitFor(() => expect(answered).toBeGreaterThan(1))
  meanwhile?.()
  await user.click(form.getByRole('button', { name: 'Lưu thay đổi' }))
  return form
}

describe('receiving account', () => {
  it('AC-S2-F28-011-01 lists the versions with Vietnam time and the reason', async () => {
    const { sent } = await page()
    const row = within(screen.getByRole('cell', { name: '0000123456789' }).closest('tr')!)
    expect(row.getByText('MB Bank')).toBeInTheDocument()
    expect(row.getByText('KY TUC XA THU NGHIEM')).toBeInTheDocument()
    expect(row.getByText(/07:00/)).toBeInTheDocument()
    expect(row.getByText('Tài khoản thử nghiệm')).toBeInTheDocument()
    expect(new URL(gets(sent, PATH)[0]!.url).searchParams.get('sort')).toBe('effectiveFrom,desc')
  })

  it('AC-S2-F28-011-02 sends the new version with the id of the newest one', async () => {
    const { user, sent } = await page()
    await change(user)

    expect(await screen.findByText('Đã lưu phiên bản tài khoản mới.')).toBeInTheDocument()
    expect(await screen.findByRole('cell', { name: '9999000011' })).toBeInTheDocument()
    const body = (await posted(sent, PATH)[0]!.json()) as Record<string, string>
    expect(Object.keys(body).sort()).toEqual(['accountNumber', 'bank', 'beneficiary', 'effectiveFrom', 'expectedCurrentVersionId', 'reason', 'requestId'])
    expect(body.expectedCurrentVersionId).toBe(ACCOUNT_VERSION)
    expect(Date.parse(body.effectiveFrom!)).toBeGreaterThan(Date.now())
  })

  it.each(['a past time', 'a changed list'])('AC-S2-F28-011-03 says so, reads again and keeps the typed values after %s', async (problem) => {
    const { user, sent } = await page()
    const past = problem === 'a past time'
    // Someone else adds a version while the dialog is open.
    const other = () => void paymentData.accounts.push({ ...paymentData.accounts[0]!, id: crypto.randomUUID(), effectiveFrom: '2026-02-01T00:00:00Z' })
    const before = gets(sent, PATH).length
    const form = await change(user, past ? '2020-01-01T08:00' : undefined, past ? undefined : other)

    expect(await form.findByText(/Tài khoản nhận tiền vừa thay đổi/)).toBeInTheDocument()
    await waitFor(() => expect(gets(sent, PATH).length).toBeGreaterThan(before + 1))
    expect(form.getByLabelText('Số tài khoản')).toHaveValue('9999000011')
  })
})
