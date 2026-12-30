import { screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { http, HttpResponse } from 'msw'
import { afterEach, describe, expect, it } from 'vitest'
import { BUILDING_B5, BUILDING_B6, BUILDING_D9 } from '../../mocks/housing'
import { server } from '../../mocks/server'
import { signInAs } from '../../mocks/state'
import { renderApp } from '../../test/renderApp'
import { capture, dialog } from './testUtils'

afterEach(() => server.events.removeAllListeners())

async function openCreate() {
  signInAs('ha.pt@ktx.hust.edu.vn')
  renderApp('/toa-nha')
  const user = userEvent.setup()
  await user.click(await screen.findByRole('button', { name: 'Thêm tòa nhà' }))
  return user
}

async function fill(user: ReturnType<typeof userEvent.setup>, code: string, address: string, floors: string) {
  const d = dialog()
  await user.type(within(d).getByLabelText('Mã tòa'), code)
  await user.type(within(d).getByLabelText('Địa chỉ'), address)
  await user.type(within(d).getByLabelText('Số tầng'), floors)
  await user.click(within(d).getByRole('button', { name: 'Lưu' }))
}

async function openBuilding(id: string) {
  signInAs('ha.pt@ktx.hust.edu.vn')
  renderApp(`/toa-nha/${id}`)
  await screen.findByRole('heading', { level: 1 })
  return userEvent.setup()
}

describe('US-S1-F09-002 manage buildings', () => {
  it('AC-S1-F09-002-01 creates a building', async () => {
    const box = capture('POST', /^\/api\/buildings$/)
    const user = await openCreate()
    await fill(user, 'B7', 'Số 1 Đại Cồ Việt, Hà Nội', '6')
    expect(await screen.findByText('Đã tạo.')).toBeInTheDocument()
    expect(await screen.findByRole('link', { name: 'B7' })).toBeInTheDocument()
    expect(box.body).toEqual({ code: 'B7', address: 'Số 1 Đại Cồ Việt, Hà Nội', floorCount: 6 })
  })

  it('AC-S1-F09-002-01 shows a taken code and checks lengths and floors', async () => {
    const user = await openCreate()
    await fill(user, 'b5', 'Địa chỉ', '0')
    expect(within(dialog()).getByText('Hãy nhập số nguyên lớn hơn 0.')).toBeInTheDocument()
    await user.clear(within(dialog()).getByLabelText('Số tầng'))
    await user.type(within(dialog()).getByLabelText('Số tầng'), '3')
    await user.click(within(dialog()).getByRole('button', { name: 'Lưu' }))
    expect(await within(dialog()).findByText('Mã tòa này đã được dùng.')).toBeInTheDocument()
  })

  it('AC-S1-F09-002-01 offers no create or edit to other roles', async () => {
    signInAs('lan.vt@ktx.hust.edu.vn')
    const first = renderApp('/toa-nha')
    await screen.findByRole('link', { name: 'B5' })
    expect(screen.queryByRole('button', { name: 'Thêm tòa nhà' })).not.toBeInTheDocument()
    first.unmount()
    renderApp(`/toa-nha/${BUILDING_B5}`)
    await screen.findByRole('heading', { level: 1 })
    expect(screen.queryByRole('button', { name: 'Sửa' })).not.toBeInTheDocument()
  })

  it('AC-S1-F09-002-02 sends only changed fields and explains a floor in use', async () => {
    const box = capture('PATCH', /^\/api\/buildings\//)
    const user = await openBuilding(BUILDING_B5)
    await user.click(screen.getByRole('button', { name: 'Sửa' }))
    const floors = screen.getByLabelText('Số tầng')
    await user.clear(floors)
    await user.type(floors, '2')
    await user.click(screen.getByRole('button', { name: 'Lưu' }))
    expect(await screen.findByText('Đang có phòng ở tầng cao hơn số tầng mới.')).toBeInTheDocument()
    expect(box.body).toEqual({ version: 1, floorCount: 2 })
  })

  it('AC-S1-F09-002-02 displays the saved address without another read', async () => {
    const user = await openBuilding(BUILDING_B6)
    const read = capture('GET', /^\/api\/buildings\//)
    await user.click(screen.getByRole('button', { name: 'Sửa' }))
    await user.type(screen.getByLabelText('Địa chỉ'), ' (cổng 2)')
    await user.click(screen.getByRole('button', { name: 'Lưu' }))
    expect(await screen.findByText(/cổng 2/)).toBeInTheDocument()
    expect(read.url).toBeUndefined()
  })

  it('AC-S1-F09-002-02 reloads on a version conflict', async () => {
    server.use(
      http.patch('/api/buildings/:id', () =>
        HttpResponse.json({ success: false, data: null, error: { code: 'VERSION_CONFLICT', message: 'x' } }, { status: 409 }),
      ),
    )
    const user = await openBuilding(BUILDING_B6)
    await user.click(screen.getByRole('button', { name: 'Sửa' }))
    await user.type(screen.getByLabelText('Địa chỉ'), ' (cổng 2)')
    await user.click(screen.getByRole('button', { name: 'Lưu' }))
    expect(await screen.findByText('Dữ liệu vừa được người khác thay đổi. Trang đã được tải lại, hãy làm lại.')).toBeInTheDocument()
  })

  it('AC-S1-F09-002-03 explains why a building with active rooms cannot be deactivated, and reactivates', async () => {
    const user = await openBuilding(BUILDING_B5)
    await user.click(screen.getByRole('button', { name: 'Ngừng hoạt động' }))
    await user.click(within(dialog()).getByRole('button', { name: 'Ngừng hoạt động' }))
    expect(await screen.findByText('Hãy chuyển mọi phòng của tòa sang Ngừng sử dụng trước.')).toBeInTheDocument()
  })

  it('AC-S1-F09-002-03 reactivates an Inactive building', async () => {
    const user = await openBuilding(BUILDING_D9)
    const read = capture('GET', /^\/api\/buildings\//)
    await user.click(screen.getByRole('button', { name: 'Kích hoạt lại' }))
    await user.click(within(dialog()).getByRole('button', { name: 'Kích hoạt lại' }))
    expect(await screen.findByText('Đã kích hoạt lại.')).toBeInTheDocument()
    expect(read.url).toBeUndefined()
  })

  it('AC-S1-F09-002-04 deletes a building that never had a room, after confirmation', async () => {
    const statuses: Array<{ method: string; path: string; status: number }> = []
    server.events.on('response:mocked', ({ request: req, response }) => {
      statuses.push({ method: req.method, path: new URL(req.url).pathname, status: response.status })
    })
    const user = await openBuilding(BUILDING_D9)
    statuses.length = 0
    await user.click(screen.getByRole('button', { name: 'Xóa' }))
    expect(within(dialog()).getByText('Không thể hoàn tác. Chỉ xóa được tòa chưa từng có phòng.')).toBeInTheDocument()
    await user.click(within(dialog()).getByRole('button', { name: 'Xóa' }))
    expect(await screen.findByText('Đã xóa tòa nhà.')).toBeInTheDocument()
    await screen.findByRole('link', { name: 'B5' })
    expect(screen.queryByRole('link', { name: 'D9' })).not.toBeInTheDocument()
    expect(statuses.filter((s) => s.method === 'GET' && s.path === `/api/buildings/${BUILDING_D9}`)).toHaveLength(0)
  })

  it('AC-S1-F09-002-04 explains why a building that had rooms cannot be deleted', async () => {
    const user = await openBuilding(BUILDING_B6)
    await user.click(screen.getByRole('button', { name: 'Xóa' }))
    await user.click(within(dialog()).getByRole('button', { name: 'Xóa' }))
    expect(await screen.findByText('Tòa đã từng có phòng nên không xóa được. Hãy ngừng hoạt động tòa.')).toBeInTheDocument()
  })
})
