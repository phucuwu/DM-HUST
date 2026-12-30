import { screen, waitFor } from '@testing-library/react'
import { http, HttpResponse } from 'msw'
import { afterEach, describe, expect, it } from 'vitest'
import { server } from '../../mocks/server'
import { countCalls } from '../../test/helpers'
import { modal, openStaff } from './testUtils'

afterEach(() => server.events.removeAllListeners())

const LIST = '/api/staff-accounts'
const PASSWORD = 'Nv4#tR8mQ2wL6yHc'

async function openForm() {
  const opened = openStaff()
  await screen.findByRole('table')
  await opened.user.click(screen.getByRole('button', { name: 'Tạo tài khoản' }))
  return opened
}

async function fill(user: Awaited<ReturnType<typeof openForm>>['user'], name: string, email: string, role?: string) {
  if (name) await user.type(modal().getByLabelText('Họ tên'), name)
  if (email) await user.type(modal().getByLabelText('Email'), email)
  if (role) await user.click(modal().getByLabelText(role))
  await user.click(modal().getByRole('button', { name: 'Tạo tài khoản' }))
}

describe('US-S2-F25-006 create a staff account', () => {
  it('AC-S2-F25-006-01 creates, shows the password once and reads the list again', async () => {
    const sent: unknown[] = []
    server.events.on('request:start', async ({ request }) => {
      if (new URL(request.url).pathname === LIST && request.method === 'POST') sent.push(await request.clone().json())
    })
    const { app, user } = await openForm()
    await fill(user, 'Đỗ Văn Mới', 'moi.dv@ktx.hust.edu.vn', 'Nhân viên tài chính')
    expect(await screen.findByText(PASSWORD)).toBeInTheDocument()
    expect(screen.getByText(/đã được gửi qua email/)).toBeInTheDocument()
    expect(screen.getByText(/Hết hạn lúc .*01\/01\/2027/)).toBeInTheDocument()
    expect(sent).toEqual([{ fullName: 'Đỗ Văn Mới', email: 'moi.dv@ktx.hust.edu.vn', roles: ['FINANCE_STAFF'] }])

    await user.click(modal().getByRole('button', { name: 'Đóng' }))
    expect(screen.queryByText(PASSWORD)).not.toBeInTheDocument()
    expect(await screen.findByRole('button', { name: 'Đỗ Văn Mới' })).toBeInTheDocument()
    const cached = [...app.queryClient.getQueryCache().getAll(), ...app.queryClient.getMutationCache().getAll()]
    expect(JSON.stringify(cached.map((c) => c.state))).not.toContain(PASSWORD)
    expect(JSON.stringify({ ...localStorage })).not.toContain(PASSWORD)
    expect(sessionStorage.length).toBe(0)
    expect(app.location()).toBe('/tai-khoan-can-bo')
  })

  it('AC-S2-F25-006-02 refuses missing values before sending and offers no Student role', async () => {
    const calls = countCalls(LIST)
    const { user } = await openForm()
    expect(modal().queryByLabelText('Sinh viên')).not.toBeInTheDocument()
    const before = calls.value
    await fill(user, '', '')
    expect(modal().getByText('Hãy nhập email.')).toBeInTheDocument()
    expect(modal().getAllByText('Hãy nhập hoặc chọn giá trị này.').length).toBeGreaterThan(0)
    await user.type(modal().getByLabelText('Họ tên'), 'a'.repeat(201))
    await user.click(modal().getByRole('button', { name: 'Tạo tài khoản' }))
    expect(modal().getByText('Tối đa 200 ký tự.')).toBeInTheDocument()
    expect(calls.value).toBe(before)
  })

  it('AC-S2-F25-006-02 shows a used email on its field and keeps the values', async () => {
    const { user } = await openForm()
    await fill(user, 'Người Khác', 'ha.pt@ktx.hust.edu.vn', 'Quản lý nhà ở')
    expect(await modal().findByText('Email này đã được dùng.')).toBeInTheDocument()
    expect(modal().getByLabelText('Họ tên')).toHaveValue('Người Khác')
    expect(modal().getByLabelText('Email')).toHaveValue('ha.pt@ktx.hust.edu.vn')
    expect(screen.queryByText(PASSWORD)).not.toBeInTheDocument()
  })

  it.each([
    ['email', 'EMAIL', 'Email không đúng định dạng.'],
    ['fullName', 'TOO_LONG', 'Giá trị quá dài.'],
    ['roles', 'DUPLICATE_ROLE', 'Một vai trò bị chọn hai lần.'],
  ])('AC-S2-F25-006-02 shows the server refusal of %s', async (field, code, message) => {
    server.use(
      http.post(LIST, () =>
        HttpResponse.json(
          { success: false, data: null, error: { code: 'VALIDATION_FAILED', message: 'x', details: [{ field, code, message: 'x' }] } },
          { status: 400 },
        ),
      ),
    )
    const { user } = await openForm()
    await fill(user, 'Người Mới', 'nguoi.moi@ktx.hust.edu.vn', 'Quản lý nhà ở')
    expect(await modal().findByText(message)).toBeInTheDocument()
    await waitFor(() => expect(modal().getByRole('button', { name: 'Tạo tài khoản' })).toBeEnabled())
    expect(modal().getByLabelText('Họ tên')).toHaveValue('Người Mới')
  })
})
