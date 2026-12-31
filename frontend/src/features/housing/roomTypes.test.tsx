import { QueryClient } from '@tanstack/react-query'
import type { RoomType } from '../../api/types'
import { housingKeys } from './api'
import { saveDetail } from './saveDetail'
import { act, screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { http, HttpResponse } from 'msw'
import { afterEach, describe, expect, it } from 'vitest'
import { TYPE_4, TYPE_8, TYPE_OLD } from '../../mocks/housing'
import { server } from '../../mocks/server'
import { signInAs } from '../../mocks/state'
import { renderApp } from '../../test/renderApp'
import { setLanguage } from '../../shared/language'
import { housing } from '../../shared/messages'
import { en } from '../../shared/messages.en'
import { capture, dialog } from './testUtils'

afterEach(() => server.events.removeAllListeners())

async function openType(id: string) {
  signInAs('ha.pt@ktx.hust.edu.vn')
  renderApp(`/loai-phong/${id}`)
  await screen.findByRole('heading', { level: 1 })
  return userEvent.setup()
}

describe('US-S1-F09-003 manage room types', () => {
  it('AC-S1-F09-003-01 creates a room type with whole positive capacity and rent', async () => {
    const box = capture('POST', /^\/api\/room-types$/)
    signInAs('ha.pt@ktx.hust.edu.vn')
    renderApp('/loai-phong')
    const user = userEvent.setup()
    await user.click(await screen.findByRole('button', { name: 'Thêm loại phòng' }))
    const d = dialog()
    await user.type(within(d).getByLabelText('Tên loại phòng'), 'Phòng 6 người')
    await user.type(within(d).getByLabelText('Sức chứa (người)'), '0')
    await user.type(within(d).getByLabelText('Giá thuê / tháng (đồng)'), '600000')
    await user.click(within(d).getByRole('button', { name: 'Lưu' }))
    expect(within(d).getByText('Hãy nhập số nguyên lớn hơn 0.')).toBeInTheDocument()
    await user.clear(within(d).getByLabelText('Sức chứa (người)'))
    await user.type(within(d).getByLabelText('Sức chứa (người)'), '6')
    await user.click(within(d).getByRole('button', { name: 'Lưu' }))
    expect(await screen.findByText('Đã tạo.')).toBeInTheDocument()
    expect(box.body).toEqual({ name: 'Phòng 6 người', description: null, bedCapacity: 6, monthlyRent: 600000 })
  })

  it('AC-S1-F09-003-01 shows a taken name on its field', async () => {
    signInAs('ha.pt@ktx.hust.edu.vn')
    renderApp('/loai-phong')
    const user = userEvent.setup()
    await user.click(await screen.findByRole('button', { name: 'Thêm loại phòng' }))
    const d = dialog()
    await user.type(within(d).getByLabelText('Tên loại phòng'), 'phòng 8 người')
    await user.type(within(d).getByLabelText('Sức chứa (người)'), '8')
    await user.type(within(d).getByLabelText('Giá thuê / tháng (đồng)'), '350000')
    await user.click(within(d).getByRole('button', { name: 'Lưu' }))
    expect(await within(d).findByText('Tên loại phòng này đã được dùng.')).toBeInTheDocument()
  })

  it('AC-S1-F09-003-02 edits only name and description, with the version', async () => {
    const box = capture('PATCH', /^\/api\/room-types\//)
    const user = await openType(TYPE_8)
    const read = capture('GET', /^\/api\/room-types\//)
    await user.click(screen.getByRole('button', { name: 'Sửa' }))
    expect(screen.queryByLabelText('Sức chứa (người)')).not.toBeInTheDocument()
    expect(screen.getByText('Sức chứa và giá thuê không sửa ở đây.')).toBeInTheDocument()
    const name = screen.getByLabelText('Tên loại phòng')
    await user.clear(name)
    await user.type(name, 'Phòng 8 người (tầng thấp)')
    await user.click(screen.getByRole('button', { name: 'Lưu' }))
    expect(await screen.findByText('Đã lưu.')).toBeInTheDocument()
    expect(read.url).toBeUndefined()
    expect(box.body).toEqual({ version: 1, name: 'Phòng 8 người (tầng thấp)' })
  })

  it('AC-S1-F09-003-03 revises capacity and explains a type in use or no change', async () => {
    const user = await openType(TYPE_8)
    await user.click(screen.getByRole('button', { name: 'Đổi sức chứa' }))
    await user.type(screen.getByLabelText('Sức chứa mới'), '6')
    await user.click(screen.getAllByRole('button', { name: 'Đổi sức chứa' }).slice(-1)[0])
    expect(await screen.findByText('Loại phòng đang được phòng dùng nên không đổi được sức chứa.')).toBeInTheDocument()
  })

  it('AC-S1-F09-003-03 revises the capacity of an unused type', async () => {
    const user = await openType(TYPE_OLD)
    const read = capture('GET', /^\/api\/room-types\//)
    await user.click(screen.getByRole('button', { name: 'Đổi sức chứa' }))
    await user.type(screen.getByLabelText('Sức chứa mới'), '10')
    await user.click(screen.getAllByRole('button', { name: 'Đổi sức chứa' }).slice(-1)[0])
    expect(await screen.findByText('Chưa có thay đổi nào.')).toBeInTheDocument()
    await user.click(screen.getByRole('button', { name: 'Đổi sức chứa' }))
    await user.type(screen.getByLabelText('Sức chứa mới'), '12')
    await user.click(screen.getAllByRole('button', { name: 'Đổi sức chứa' }).slice(-1)[0])
    expect(await screen.findByText('Đã đổi sức chứa.')).toBeInTheDocument()
    expect(read.url).toBeUndefined()
    expect(screen.getByText('12')).toBeInTheDocument()
  })

  it('AC-S1-F09-003-03 names the billed months when payment obligations already exist', async () => {
    const billed = (details: { field: string; code: string; message: string }[]) =>
      server.use(
        http.post('/api/room-types/:id/capacity-versions', () =>
          HttpResponse.json(
            { success: false, data: null, error: { code: 'GENERATED_OBLIGATIONS_EXIST', message: 'server text', details } },
            { status: 409 },
          ),
        ),
      )
    billed([
      { field: 'billingMonth', code: 'BILLED_MONTH', message: '2026-11' },
      { field: 'billingMonth', code: 'BILLED_MONTH', message: '2026-12' },
    ])
    const user = await openType(TYPE_OLD)
    const revise = async (beds: string) => {
      await user.click(screen.getByRole('button', { name: housing.reviseCapacity }))
      await user.type(screen.getByLabelText(housing.newCapacity), beds)
      await user.click(screen.getAllByRole('button', { name: housing.reviseCapacity }).slice(-1)[0])
    }
    await revise('12')
    expect(
      await screen.findByText('Đã phát sinh nghĩa vụ thanh toán cho tháng 11/2026, 12/2026. Thay đổi chỉ có thể áp dụng từ sau tháng 12/2026.'),
    ).toBeInTheDocument()
    expect(screen.queryByText('server text')).not.toBeInTheDocument()

    act(() => setLanguage('en'))
    expect(
      await screen.findByText('Payment obligations have already been generated for Nov 2026, Dec 2026. The change can take effect only after Dec 2026.'),
    ).toBeInTheDocument()

    billed([])
    await revise('14')
    expect(await screen.findByText(en.housingErrorText.GENERATED_OBLIGATIONS_EXIST)).toBeInTheDocument()
  })

  it('AC-S1-F09-003-04 deactivates a type and explains a pending reassignment', async () => {
    const user = await openType(TYPE_4)
    const read = capture('GET', /^\/api\/room-types\//)
    await user.click(screen.getByRole('button', { name: 'Ngừng hoạt động' }))
    await user.click(within(dialog()).getByRole('button', { name: 'Ngừng hoạt động' }))
    expect(await screen.findByText('Đã ngừng hoạt động.')).toBeInTheDocument()
    expect(read.url).toBeUndefined()
    server.use(
      http.post('/api/room-types/:id/reactivate', () =>
        HttpResponse.json({ success: false, data: null, error: { code: 'ROOM_TYPE_HAS_PENDING_REASSIGNMENT', message: 'x' } }, { status: 409 }),
      ),
    )
    await user.click(await screen.findByRole('button', { name: 'Kích hoạt lại' }))
    await user.click(within(dialog()).getByRole('button', { name: 'Kích hoạt lại' }))
    expect(await screen.findByText('Có phòng sắp chuyển sang loại này nên chưa ngừng được.')).toBeInTheDocument()
  })

  it('AC-S1-F09-003-03 keeps newer metadata and hidden rent when capacity arrives late', async () => {
    const client = new QueryClient()
    const key = [...housingKeys.roomTypes, 'one', TYPE_8]
    const list = [...housingKeys.roomTypes, { page: 0 }]
    const type: RoomType = {
      id: TYPE_8, name: 'New name', description: null, status: 'ACTIVE', version: 2,
      capacityVersion: 1, bedCapacity: 8, rentEffectiveFrom: null,
    }
    client.setQueryData(key, type)
    client.setQueryData(list, [])
    const read = client.fetchQuery({ queryKey: key, queryFn: () => new Promise<RoomType>(() => {}) }).catch(() => undefined)
    await saveDetail(client, type, Promise.resolve({
      ...type, version: 1, name: 'Old name', capacityVersion: 2, bedCapacity: 10,
      monthlyRent: 350000, rentEffectiveFrom: '2026-09-01',
    }))
    await read
    expect(client.getQueryData(key)).toEqual({ ...type, capacityVersion: 2, bedCapacity: 10 })
    expect(client.getQueryState(list)?.isInvalidated).toBe(true)
    client.clear()
  })

  it('AC-S1-F09-003-02 ignores a write from the previous session for the same type', async () => {
    const client = new QueryClient()
    const key = [...housingKeys.roomTypes, 'one', TYPE_8]
    const type: RoomType = {
      id: TYPE_8, name: 'Original', description: null, status: 'ACTIVE', version: 1,
      capacityVersion: 1, bedCapacity: 8, rentEffectiveFrom: null,
    }
    client.setQueryData(key, type)
    const pending = saveDetail(client, type, Promise.resolve({ ...type, version: 2, name: 'Edited' }))
    client.clear()
    client.setQueryData(key, type)
    await pending
    expect(client.getQueryData(key)).toEqual(type)
    client.clear()
  })
})
