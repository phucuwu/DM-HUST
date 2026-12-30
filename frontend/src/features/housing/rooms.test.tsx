import { screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { http, HttpResponse } from 'msw'
import { afterEach, describe, expect, it } from 'vitest'
import { BUILDING_B5, BUILDING_B6, housingData, ROOM_B5_305, ROOM_B6_101, TYPE_8 } from '../../mocks/housing'
import { server } from '../../mocks/server'
import { signInAs } from '../../mocks/state'
import { renderApp } from '../../test/renderApp'
import { housing } from '../../shared/messages'
import type { Room } from '../../api/types'
import { housingKeys, roomKey } from './api'
import { capture, dialog } from './testUtils'

afterEach(() => server.events.removeAllListeners())

const options = (label: string, root: HTMLElement = document.body) =>
  Array.from((within(root).getByLabelText(label) as HTMLSelectElement).options).map((o) => o.text)

async function openCreate() {
  signInAs('ha.pt@ktx.hust.edu.vn')
  renderApp('/phong')
  const user = userEvent.setup()
  await user.click(await screen.findByRole('button', { name: 'Thêm phòng' }))
  const d = dialog()
  await within(d).findByRole('option', { name: 'B5' })
  await within(d).findByRole('option', { name: 'Phòng 8 người' })
  return { user, d }
}

async function openRoom(id: string, email = 'ha.pt@ktx.hust.edu.vn') {
  signInAs(email)
  renderApp(`/phong/${id}`)
  await screen.findByRole('heading', { level: 1 })
  return userEvent.setup()
}

describe('US-S1-F09-004 manage rooms', () => {
  it('AC-S1-F09-004-01 creates a room with exactly building, floor, number and type', async () => {
    const box = capture('POST', /^\/api\/rooms$/)
    const { user, d } = await openCreate()
    expect(options('Tòa', d)).toEqual(['Chưa chọn', 'B5', 'B6'])
    expect(options('Loại phòng', d)).toEqual(['Chưa chọn', 'Phòng 4 người', 'Phòng 8 người'])
    expect(within(d).queryByLabelText('Sức chứa (người)')).not.toBeInTheDocument()
    await user.selectOptions(within(d).getByLabelText('Tòa'), BUILDING_B5)
    expect(options('Tầng', d)).toEqual(['Chưa chọn', '1', '2', '3', '4', '5'])
    await user.selectOptions(within(d).getByLabelText('Tầng'), '3')
    await user.type(within(d).getByLabelText('Số phòng'), ' 307 ')
    await user.selectOptions(within(d).getByLabelText('Loại phòng'), TYPE_8)
    await user.click(within(d).getByRole('button', { name: 'Lưu' }))
    expect(await screen.findByText('Đã tạo.')).toBeInTheDocument()
    expect(box.body).toEqual({ buildingId: BUILDING_B5, floor: '3', roomNumber: '307', roomTypeId: TYPE_8 })
    await user.click(screen.getByRole('button', { name: 'Thêm phòng' }))
    expect(within(dialog()).getByLabelText('Số phòng')).toHaveValue('')
  })

  it('AC-S1-F09-004-01 keeps the draft through validation and resets only the floor on building change', async () => {
    const { user, d } = await openCreate()
    const form = within(d)
    const number = form.getByLabelText('Số phòng')
    const save = form.getByRole('button', { name: 'Lưu' })
    await user.selectOptions(form.getByLabelText('Tòa'), BUILDING_B5)
    await user.selectOptions(form.getByLabelText('Tầng'), '5')
    await user.selectOptions(form.getByLabelText('Loại phòng'), TYPE_8)
    await user.type(number, '   ')
    await user.click(save)
    expect(number).toBeInvalid()
    await user.clear(number)
    await user.type(number, '1'.repeat(21))
    await user.click(save)
    expect(number).toBeInvalid()
    await user.selectOptions(form.getByLabelText('Tòa'), BUILDING_B6)
    expect(form.getByLabelText('Tầng')).toHaveValue('')
    expect(form.getByLabelText('Loại phòng')).toHaveValue(TYPE_8)
    expect(number).toHaveValue('1'.repeat(21))
  })

  it('AC-S1-F09-004-01 shows a taken number and an out-of-range floor next to their fields', async () => {
    const { user, d } = await openCreate()
    await user.selectOptions(within(d).getByLabelText('Tòa'), BUILDING_B5)
    await user.selectOptions(within(d).getByLabelText('Tầng'), '3')
    await user.type(within(d).getByLabelText('Số phòng'), '305')
    await user.selectOptions(within(d).getByLabelText('Loại phòng'), TYPE_8)
    await user.click(within(d).getByRole('button', { name: 'Lưu' }))
    expect(await within(d).findByText('Số phòng này đã có trong tòa.')).toBeInTheDocument()
    server.use(
      http.post('/api/rooms', () =>
        HttpResponse.json(
          { success: false, data: null, error: { code: 'VALIDATION_FAILED', message: 'x', details: [{ field: 'floor', code: 'FLOOR_OUT_OF_RANGE', message: 'x' }] } },
          { status: 400 },
        ),
      ),
    )
    await user.click(within(d).getByRole('button', { name: 'Lưu' }))
    expect(await within(d).findByText('Tầng không có trong tòa.')).toBeInTheDocument()
  })

  it('AC-S1-F09-004-02 renames with only the room number and version', async () => {
    server.use(http.get('/api/rooms/:id', () => {
      const room = housingData.rooms.find((r) => r.id === ROOM_B5_305)
      return HttpResponse.json({ success: true, data: { ...room, monthlyRent: undefined }, error: null })
    }))
    const box = capture('PATCH', /^\/api\/rooms\//)
    const user = await openRoom(ROOM_B5_305)
    await user.click(screen.getByRole('button', { name: 'Đổi số phòng' }))
    const input = screen.getByLabelText('Số phòng')
    await user.clear(input)
    await user.type(input, '306')
    await user.click(screen.getByRole('button', { name: 'Lưu' }))
    expect(await screen.findByText('Số phòng này đã có trong tòa.')).toBeInTheDocument()
    await user.clear(input)
    server.use(http.get('/api/rooms/:id', () => HttpResponse.error()))
    await user.type(input, '310')
    await user.click(screen.getByRole('button', { name: 'Lưu' }))
    expect(await screen.findByText('Đã lưu.')).toBeInTheDocument()
    expect(screen.getByRole('heading', { level: 1 })).toHaveTextContent('310')
    expect(screen.queryByText(housing.field.monthlyRent)).not.toBeInTheDocument()
    expect(box.body).toEqual({ version: 1, roomNumber: '310' })
  })

  it('AC-S1-F09-004-02 preserves a newer room when a rename response arrives late', async () => {
    signInAs('ha.pt@ktx.hust.edu.vn')
    const { queryClient } = renderApp('/phong/' + ROOM_B5_305)
    await screen.findByRole('heading', { level: 1 })
    const user = userEvent.setup()
    const key = roomKey(ROOM_B5_305)
    const room = queryClient.getQueryData<Room>(key)!
    server.use(http.patch('/api/rooms/:id', () => {
      queryClient.setQueryData(key, { ...room, version: 3, roomNumber: '311' })
      return HttpResponse.json({ success: true, data: { ...room, version: 2, roomNumber: '310' }, error: null })
    }))
    await user.click(screen.getByRole('button', { name: housing.rename }))
    const input = screen.getByLabelText(housing.field.roomNumber)
    await user.clear(input)
    await user.type(input, '310')
    await user.click(screen.getByRole('button', { name: housing.save }))
    expect(await screen.findByText(housing.saved)).toBeInTheDocument()
    expect(screen.getByRole('heading', { level: 1 })).toHaveTextContent('311')
  })

  it('AC-S1-F09-004-02 reloads on a version conflict', async () => {
    server.use(
      http.patch('/api/rooms/:id', () =>
        HttpResponse.json({ success: false, data: null, error: { code: 'VERSION_CONFLICT', message: 'x' } }, { status: 409 }),
      ),
    )
    const user = await openRoom(ROOM_B5_305)
    await user.click(screen.getByRole('button', { name: 'Đổi số phòng' }))
    await user.type(screen.getByLabelText('Số phòng'), 'A')
    await user.click(screen.getByRole('button', { name: 'Lưu' }))
    expect(await screen.findByText('Dữ liệu vừa được người khác thay đổi. Trang đã được tải lại, hãy làm lại.')).toBeInTheDocument()
  })

  it('AC-S1-F09-004-03 keeps the saved status after a late read and marks room lists stale', async () => {
    signInAs('ha.pt@ktx.hust.edu.vn')
    const { queryClient } = renderApp('/phong/' + ROOM_B5_305)
    await screen.findByRole('heading', { level: 1 })
    const user = userEvent.setup()
    const queryKey = roomKey(ROOM_B5_305)
    const list = [...housingKeys.rooms, { page: 0 }]
    queryClient.setQueryData(list, { content: [] })
    const previous = queryClient.getQueryData(queryKey)
    let release!: () => void
    const slow = new Promise<void>((resolve) => { release = resolve })
    const read = queryClient.fetchQuery({
      queryKey,
      staleTime: 0,
      queryFn: async () => {
        await slow
        return previous
      },
    }).catch(() => undefined)
    server.use(http.get('/api/rooms/:id', () => HttpResponse.error()))
    await user.click(screen.getByRole('button', { name: housing.changeStatus }))
    await user.selectOptions(screen.getByLabelText(housing.newStatus), 'UNDER_MAINTENANCE')
    await user.click(screen.getAllByRole('button', { name: housing.changeStatus })[0])
    expect(await screen.findByText(housing.statusChanged)).toBeInTheDocument()
    release()
    await read
    expect(queryClient.getQueryData(queryKey)).toMatchObject({ version: 2, status: 'UNDER_MAINTENANCE' })
    expect(queryClient.getQueryState(list)?.isInvalidated).toBe(true)
  })

  it('AC-S1-F09-004-03 offers only Under maintenance and Inactive, and explains rejections', async () => {
    const user = await openRoom(ROOM_B5_305)
    await user.click(screen.getByRole('button', { name: 'Đổi trạng thái' }))
    expect(options('Trạng thái mới')).toEqual(['Chưa chọn', 'Đang bảo trì', 'Ngừng sử dụng'])
    expect(screen.getByText('Sprint 1 chưa cho chuyển về Sẵn sàng vì chưa có bước hoàn tất bảo trì.')).toBeInTheDocument()
    server.use(
      http.post('/api/rooms/:id/status', () =>
        HttpResponse.json({ success: false, data: null, error: { code: 'ROOM_HAS_RESERVATIONS', message: 'x' } }, { status: 409 }),
      ),
    )
    await user.selectOptions(screen.getByLabelText('Trạng thái mới'), 'INACTIVE')
    await user.click(screen.getAllByRole('button', { name: 'Đổi trạng thái' }).slice(-1)[0])
    expect(await screen.findByText('Phòng đang hoặc sắp có người ở nên chưa ngừng sử dụng được.')).toBeInTheDocument()
    server.resetHandlers()
    await user.click(screen.getByRole('button', { name: 'Đổi trạng thái' }))
    await user.selectOptions(screen.getByLabelText('Trạng thái mới'), 'UNDER_MAINTENANCE')
    await user.click(screen.getAllByRole('button', { name: 'Đổi trạng thái' }).slice(-1)[0])
    expect(await screen.findByText('Đã đổi trạng thái.')).toBeInTheDocument()
  })

  it('AC-S1-F09-004-04 offers no delete and keeps an Inactive room readable', async () => {
    await openRoom(ROOM_B6_101)
    expect(screen.getAllByText('Ngừng sử dụng').length).toBeGreaterThan(0)
    expect(screen.queryByRole('button', { name: /Xóa/ })).not.toBeInTheDocument()
  })
})
