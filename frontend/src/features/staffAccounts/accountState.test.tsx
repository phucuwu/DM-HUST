import { screen, waitFor } from '@testing-library/react'
import { http, HttpResponse } from 'msw'
import { afterEach, describe, expect, it } from 'vitest'
import { server } from '../../mocks/server'
import { countCalls, failWith } from '../../test/helpers'
import { HA, modal, openStaff } from './testUtils'

afterEach(() => server.events.removeAllListeners())

const path = (action: string) => `/api/accounts/${HA}/${action}`

async function openDetail(name = 'Phạm Thu Hà') {
  const opened = openStaff()
  await opened.user.click(await screen.findByRole('button', { name }))
  return opened
}

async function act(user: Awaited<ReturnType<typeof openDetail>>['user'], button: string, reason = 'Theo yêu cầu') {
  await user.click(modal().getByRole('button', { name: button }))
  if (reason) await user.type(modal().getByLabelText('Lý do'), reason)
  await user.click(modal().getByRole('button', { name: button }))
}

describe('US-S2-F25-008 account state of staff', () => {
  it('AC-S2-F25-008-01 deactivates and reactivates with a reason', async () => {
    const sent: [string, unknown][] = []
    server.events.on('request:start', async ({ request }) => {
      if (request.method === 'POST') sent.push([new URL(request.url).pathname, await request.clone().json()])
    })
    const { user } = await openDetail()
    await act(user, 'Vô hiệu hóa')
    expect(await screen.findByText('Đã vô hiệu hóa tài khoản.')).toBeInTheDocument()
    expect(modal().getByText('Đã vô hiệu hóa')).toBeInTheDocument()
    await act(user, 'Kích hoạt lại')
    expect(await screen.findByText('Đã kích hoạt lại tài khoản.')).toBeInTheDocument()
    expect(sent).toEqual([
      [path('deactivate'), { reason: 'Theo yêu cầu' }],
      [path('reactivate'), { reason: 'Theo yêu cầu' }],
    ])
  })

  it('AC-S2-F25-008-01 says when it already was in that state', async () => {
    server.use(
      http.post(path('deactivate'), () =>
        HttpResponse.json({ success: true, data: { accountId: HA, accountStatus: 'INACTIVE', changed: false }, message: null }),
      ),
    )
    const { user } = await openDetail()
    await act(user, 'Vô hiệu hóa')
    expect(await screen.findByText('Tài khoản đã bị vô hiệu hóa từ trước.')).toBeInTheDocument()
  })

  it.each([
    ['', 'Hãy nhập lý do.'],
    // The field stops at 500, so only the blank case can be typed.
    ['   ', 'Hãy nhập lý do.'],
  ])('AC-S2-F25-008-03 refuses the reason "%s" before sending', async (reason, message) => {
    const calls = countCalls(path('deactivate'))
    const { user } = await openDetail()
    await act(user, 'Vô hiệu hóa', reason)
    expect(modal().getByText(message)).toBeInTheDocument()
    expect(calls.value).toBe(0)
  })

  it('AC-S2-F25-008-03 keeps the dialog when the server says the reason is too long', async () => {
    server.use(
      http.post(path('deactivate'), () =>
        HttpResponse.json(
          { success: false, data: null, error: { code: 'VALIDATION_FAILED', message: 'x', details: [{ field: 'reason', code: 'TOO_LONG', message: 'x' }] } },
          { status: 400 },
        ),
      ),
    )
    const { user } = await openDetail()
    await act(user, 'Vô hiệu hóa')
    expect(await modal().findByText('Giá trị quá dài.')).toBeInTheDocument()
    expect(modal().getByLabelText('Lý do')).toHaveValue('Theo yêu cầu')
  })

  it.each([
    ['LAST_ADMINISTRATOR', 409, 'Phải còn ít nhất một quản trị viên đang hoạt động.'],
    ['NOT_FOUND', 404, 'Bản ghi này không còn tồn tại. Trang đã được tải lại.'],
    ['FORBIDDEN', 403, 'Bạn không có quyền làm việc này.'],
  ])('AC-S2-F25-008-03 shows %s and reads the account again', async (code, status, message) => {
    failWith('post', path('deactivate'), status, code)
    const lists = countCalls('/api/staff-accounts')
    const { user } = await openDetail()
    const before = lists.value
    await act(user, 'Vô hiệu hóa')
    expect(await screen.findByText(message)).toBeInTheDocument()
    await waitFor(() => expect(lists.value).toBeGreaterThan(before))
  })

  it('AC-S2-F25-008-03 never offers a reset of the own account', async () => {
    await openDetail('Bùi Đức Long')
    expect(modal().getByRole('button', { name: 'Đổi vai trò' })).toBeInTheDocument()
    expect(modal().queryByRole('button', { name: 'Đặt lại mật khẩu' })).not.toBeInTheDocument()
  })

  it('AC-S2-F25-008-02 resets a staff password and shows it once', async () => {
    const { user } = await openDetail()
    await act(user, 'Đặt lại mật khẩu')
    expect(await screen.findByText('Tm7#kQ2v9Lx4Pz8w')).toBeInTheDocument()
    await user.click(modal().getByRole('button', { name: 'Đóng' }))
    expect(screen.queryByText('Tm7#kQ2v9Lx4Pz8w')).not.toBeInTheDocument()
  })
})
