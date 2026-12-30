import { screen, waitFor } from '@testing-library/react'
import { http, HttpResponse } from 'msw'
import { afterEach, describe, expect, it } from 'vitest'
import { server } from '../../mocks/server'
import { countCalls } from '../../test/helpers'
import { ADMIN_ID, HA, modal, openStaff, tableRows } from './testUtils'

afterEach(() => server.events.removeAllListeners())

const rolesPath = (id: string) => `/api/staff-accounts/${id}/roles`

async function openRoles(name = 'Phạm Thu Hà') {
  const opened = openStaff()
  await opened.user.click(await screen.findByRole('button', { name }))
  await opened.user.click(modal().getByRole('button', { name: 'Đổi vai trò' }))
  return opened
}

async function send(user: Awaited<ReturnType<typeof openRoles>>['user'], reason = 'Đổi nhiệm vụ') {
  if (reason) await user.type(modal().getByLabelText('Lý do'), reason)
  await user.click(modal().getByRole('button', { name: 'Xác nhận' }))
}

describe('US-S2-F25-007 change roles', () => {
  it('AC-S2-F25-007-01 sends the new set with a reason and updates the panel and list', async () => {
    const sent: unknown[] = []
    server.events.on('request:start', async ({ request }) => {
      if (request.method === 'PUT') sent.push(await request.clone().json())
    })
    const { user } = await openRoles()
    await user.click(modal().getByLabelText('Nhân viên tài chính'))
    await send(user)
    expect(await screen.findByText('Đã đổi vai trò. Tài khoản này phải đăng nhập lại.')).toBeInTheDocument()
    expect(sent).toEqual([{ roles: ['HOUSING_MANAGER', 'FINANCE_STAFF'], reason: 'Đổi nhiệm vụ' }])
    expect(modal().getByText('Nhân viên tài chính, Quản lý nhà ở')).toBeInTheDocument()
    await waitFor(() => expect(tableRows().find((r) => r.textContent?.includes('Phạm Thu Hà'))).toHaveTextContent('Nhân viên tài chính'))
  })

  it('AC-S2-F25-007-02 refuses a missing role or reason before sending', async () => {
    const calls = countCalls(rolesPath(HA))
    const { user } = await openRoles()
    await user.click(modal().getByLabelText('Quản lý nhà ở'))
    await send(user, '')
    expect(modal().getByText('Hãy nhập hoặc chọn giá trị này.')).toBeInTheDocument()
    expect(modal().getByText('Hãy nhập lý do.')).toBeInTheDocument()
    expect(calls.value).toBe(0)
  })

  it('AC-S2-F25-007-02 says when nothing changed', async () => {
    const { user } = await openRoles()
    await send(user)
    expect(await screen.findByText('Vai trò không thay đổi.')).toBeInTheDocument()
  })

  it.each([
    ['LAST_ADMINISTRATOR', 409, [], 'Phải còn ít nhất một quản trị viên đang hoạt động.'],
    ['VALIDATION_FAILED', 400, [{ field: 'accountId', code: 'NOT_STAFF', message: 'x' }], 'Đây không phải tài khoản cán bộ.'],
    ['NOT_FOUND', 404, [], 'Bản ghi này không còn tồn tại. Trang đã được tải lại.'],
  ])('AC-S2-F25-007-02 shows %s and reads the list again', async (code, status, details, message) => {
    server.use(
      http.put(rolesPath(HA), () => HttpResponse.json({ success: false, data: null, error: { code, message: 'x', details } }, { status })),
    )
    const lists = countCalls('/api/staff-accounts')
    const { user } = await openRoles()
    const before = lists.value
    await send(user)
    expect(await screen.findByText(message)).toBeInTheDocument()
    await waitFor(() => expect(lists.value).toBeGreaterThan(before))
  })

  it('AC-S2-F25-007-03 returns to sign-in after changing own roles, without sending again', async () => {
    const calls = countCalls(rolesPath(ADMIN_ID))
    const { app, user } = await openRoles('Bùi Đức Long')
    await user.click(modal().getByLabelText('Nhân viên tài chính'))
    await send(user)
    await waitFor(() => expect(app.location()).toContain('/dang-nhap'))
    expect(app.location()).toContain('reason=expired')
    expect(calls.value).toBe(1)
  })
})
