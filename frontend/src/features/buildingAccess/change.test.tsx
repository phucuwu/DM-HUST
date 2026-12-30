import { screen, waitFor, within } from '@testing-library/react'
import { http, HttpResponse } from 'msw'
import { afterEach, describe, expect, it } from 'vitest'
import { BUILDING_B6 } from '../../mocks/housing'
import { server } from '../../mocks/server'
import { countCalls } from '../../test/helpers'
import { modal } from '../staffAccounts/testUtils'
import { BINH, openAccess, rowOf } from './testUtils'

afterEach(() => server.events.removeAllListeners())

const PATH = `/api/staff-building-access/${BINH}`

async function openDialog() {
  const opened = openAccess()
  await screen.findByText('2 cán bộ')
  const edit = within(rowOf('Ngô Thanh Bình')).getByRole('button', { name: 'Sửa tòa nhà' })
  await waitFor(() => expect(edit).toBeEnabled())
  await opened.user.click(edit)
  return opened
}

async function send(user: Awaited<ReturnType<typeof openDialog>>['user'], reason = 'Đổi khu phụ trách') {
  if (reason) await user.type(modal().getByLabelText('Lý do'), reason)
  await user.click(modal().getByRole('button', { name: 'Xác nhận' }))
}

describe('US-S2-F25-010 change the buildings of another member', () => {
  it('AC-S2-F25-010-01 sends only the differences and shows the new codes', async () => {
    const sent: unknown[] = []
    server.events.on('request:start', async ({ request }) => {
      if (request.method === 'PUT') sent.push(await request.clone().json())
    })
    const { user } = await openDialog()
    await user.click(modal().getByLabelText('B6'))
    await user.click(modal().getByLabelText('D9 (ngừng hoạt động)'))
    await send(user)
    expect(await screen.findByText('Đã cập nhật tòa nhà phụ trách.')).toBeInTheDocument()
    expect(sent).toEqual([{ add: [expect.any(String)], remove: [BUILDING_B6], reason: 'Đổi khu phụ trách' }])
    expect(await screen.findByRole('cell', { name: 'B5, D9' })).toBeInTheDocument()
  })

  it('AC-S2-F25-010-01 says when nothing changed', async () => {
    server.use(
      http.put(PATH, () => HttpResponse.json({ success: true, data: { accountId: BINH, buildings: [], changed: false }, message: null })),
    )
    const { user } = await openDialog()
    await user.click(modal().getByLabelText('B6'))
    await send(user)
    expect(await screen.findByText('Không có gì thay đổi.')).toBeInTheDocument()
  })

  it('AC-S2-F25-010-02 sends nothing when nothing differs or the reason is blank', async () => {
    const calls = countCalls(PATH)
    const { user } = await openDialog()
    await send(user)
    expect(modal().getByText('Bạn chưa thay đổi tòa nào.')).toBeInTheDocument()
    await user.clear(modal().getByLabelText('Lý do'))
    await user.click(modal().getByLabelText('B6'))
    await send(user, '')
    expect(modal().getByText('Hãy nhập lý do.')).toBeInTheDocument()
    expect(calls.value).toBe(0)
  })

  it('AC-S2-F25-010-02 keeps the dialog when the server says the reason is too long', async () => {
    server.use(
      http.put(PATH, () =>
        HttpResponse.json(
          { success: false, data: null, error: { code: 'VALIDATION_FAILED', message: 'x', details: [{ field: 'reason', code: 'TOO_LONG', message: 'x' }] } },
          { status: 400 },
        ),
      ),
    )
    const { user } = await openDialog()
    await user.click(modal().getByLabelText('B6'))
    await send(user)
    expect(await modal().findByText('Giá trị quá dài.')).toBeInTheDocument()
    expect(modal().getByLabelText('B6')).not.toBeChecked()
  })

  it.each([
    ['SELF_ASSIGNMENT', 403, [], 'Bạn không tự đổi tòa nhà của mình được. Hãy nhờ một cán bộ quản lý lưu trú khác.'],
    ['NOT_ACCOMMODATION_STAFF', 409, [], 'Tài khoản này không còn là cán bộ quản lý lưu trú. Danh sách đã được tải lại.'],
    ['NOT_FOUND', 404, [], 'Bản ghi này không còn tồn tại. Trang đã được tải lại.'],
    ['VALIDATION_FAILED', 400, [{ field: 'add', code: 'REFERENCE_NOT_FOUND', message: 'x' }], 'Tòa nhà không còn tồn tại. Danh sách đã được tải lại.'],
    ['VALIDATION_FAILED', 400, [{ field: 'remove', code: 'REFERENCE_NOT_FOUND', message: 'x' }], 'Tòa nhà không còn tồn tại. Danh sách đã được tải lại.'],
  ])('AC-S2-F25-010-02 shows %s and reads the list and buildings again', async (code, status, details, message) => {
    server.use(http.put(PATH, () => HttpResponse.json({ success: false, data: null, error: { code, message: 'x', details } }, { status })))
    const lists = countCalls('/api/staff-building-access')
    const buildings = countCalls('/api/buildings')
    const { user } = await openDialog()
    const before = [lists.value, buildings.value]
    await user.click(modal().getByLabelText('B6'))
    await send(user)
    expect(await screen.findByText(message)).toBeInTheDocument()
    await waitFor(() => expect(lists.value).toBeGreaterThan(before[0]))
    await waitFor(() => expect(buildings.value).toBeGreaterThan(before[1]))
  })
})
