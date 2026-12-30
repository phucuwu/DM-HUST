import { screen, waitFor, within } from '@testing-library/react'
import { http, HttpResponse } from 'msw'
import { afterEach, beforeEach, describe, expect, it } from 'vitest'
import { applicationData, APP_FIRST, APP_ON_LEAVE } from '../../../mocks/applications'
import { BUILDING_B5, ROOM_B5_402 } from '../../../mocks/housing'
import { addResidencyDemo, residencyData } from '../../../mocks/residency'
import { server } from '../../../mocks/server'
import { capture } from '../../housing/testUtils'
import { inDialog, noDialog, open, refuse, rows } from '../testUtils'

beforeEach(addResidencyDemo)
afterEach(() => server.events.removeAllListeners())

const PATH = `/xep-phong?building=${BUILDING_B5}&room=${ROOM_B5_402}`
const app = (id: string) => applicationData.applications.find((a) => a.id === id)!
const allocate = () => screen.findByRole('button', { name: 'Xếp phòng' })

describe('US-S2-F24-003 allocate a room', () => {
  it('AC-S2-F24-003-01 shows the ranked candidates of the chosen room in the server order', async () => {
    const box = capture('GET', /^\/api\/allocation-candidates$/)
    const { user } = open('/xep-phong')
    expect(await screen.findByText(/Chọn tòa rồi chọn phòng/)).toBeInTheDocument()
    await screen.findByRole('option', { name: 'B5' })
    await user.selectOptions(screen.getByLabelText('Tòa'), BUILDING_B5)
    await user.selectOptions(await screen.findByRole('combobox', { name: 'Phòng' }), await screen.findByRole('option', { name: /Tầng 4 · 402/ }))
    await screen.findByRole('table')
    expect(box.url!.searchParams.get('roomId')).toBe(ROOM_B5_402)
    expect(screen.getByText(/B5 · Tầng 4 · Phòng 402 · Danh sách lúc/)).toBeInTheDocument()
    expect(rows().map((r) => within(r).getAllByRole('cell')[0].textContent)).toEqual(rows().map((_, i) => String(i + 1)))
    const row = screen.getByRole('link', { name: app(APP_FIRST).reference }).closest('tr')!
    expect(row).toHaveTextContent(app(APP_FIRST).studentName)
    expect(row).toHaveTextContent(app(APP_FIRST).studentId)
    // No column can be sorted.
    expect(screen.getAllByRole('columnheader').every((h) => h.querySelector('button') === null)).toBe(true)
    expect(screen.getByRole('columnheader', { name: 'Hạn xếp phòng' })).toBeInTheDocument()
  })

  it('AC-S2-F24-003-02 says why a candidate is skipped and that preferences are advisory', async () => {
    open(PATH)
    const row = (await screen.findByRole('link', { name: app(APP_ON_LEAVE).reference })).closest('tr')!
    expect(row).toHaveTextContent('Sinh viên không còn đang học')
    expect(within(row).queryByRole('button')).not.toBeInTheDocument()
    expect(screen.getByRole('columnheader', { name: 'Nguyện vọng (tham khảo)' })).toBeInTheDocument()
  })

  it('AC-S2-F24-003-03 allocates only the first qualifying candidate and opens the assignment', async () => {
    const box = capture('POST', /^\/api\/room-assignments$/)
    const { user, app: page } = open(PATH)
    await user.click(await allocate())
    const student = inDialog().getByText(/\(\d{8}\)/).textContent!
    expect(inDialog().getByText('B5 · Tầng 4 · Phòng 402')).toBeInTheDocument()
    await user.click(inDialog().getByRole('button', { name: 'Xếp phòng' }))
    expect(await screen.findByText('Đã xếp phòng.')).toBeInTheDocument()
    const created = residencyData.assignments[residencyData.assignments.length - 1]
    expect(page.location()).toBe(`/luu-tru/${created.id}`)
    expect(student).toContain(created.student.fullName!)
    expect(box.body).toEqual({ roomId: ROOM_B5_402, applicationId: created.applicationId, applicationRevision: app(created.applicationId!).revision })
    expect(await screen.findByRole('region', { name: 'Ứng viên bị bỏ qua khi xếp phòng' })).toHaveTextContent('Sinh viên không còn đang học')
  })

  it('AC-S2-F24-003-03 says when the next candidate is on another page', async () => {
    const seed = app(APP_ON_LEAVE)
    applicationData.applications.push(...Array.from({ length: 20 }, (_, i) => ({ ...seed, id: `x-${i}`, reference: `APP-2026-2${String(i).padStart(5, '0')}` })))
    const { user } = open(PATH)
    expect(await screen.findByText(/nằm ở trang khác/)).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Xếp phòng' })).not.toBeInTheDocument()
    await user.click(screen.getByRole('button', { name: 'Trang sau' }))
    expect(await allocate()).toBeInTheDocument()
  })

  it('AC-S2-F24-003-04 tells an empty queue from one where nobody qualifies', async () => {
    residencyData.notStudying = applicationData.applications.map((a) => a.studentAccountId)
    const first = open(PATH)
    expect(await screen.findByText(/Không ứng viên nào trong hàng chờ đủ điều kiện/)).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Xếp phòng' })).not.toBeInTheDocument()
    first.app.unmount()
    applicationData.applications = []
    open(PATH)
    expect(await screen.findByText(/Hàng chờ đang trống/)).toBeInTheDocument()
  })

  it.each([
    ['CANDIDATE_OUT_OF_ORDER', /đứng trước cũng đủ điều kiện/],
    ['APPLICATION_REVISION_CHANGED', /Hồ sơ vừa thay đổi/],
    ['APPLICATION_NOT_APPROVED', /./],
    ['APPLICATION_ALREADY_ALLOCATED', /./],
    ['ALLOCATION_CLOSED', /./],
    ['STUDENT_NOT_STUDYING', /không còn đang học/],
    ['STUDENT_ACCOUNT_INACTIVE', /./],
    ['ROOM_CAPACITY_EXCEEDED', /./],
    ['STUDENT_ASSIGNMENT_OVERLAP', /./],
  ])('AC-S2-F24-003-05 explains %s, reloads the candidates and sends nothing again', async (code, message) => {
    let sent = 0
    server.use(
      http.post('/api/room-assignments', () => {
        sent++
        return HttpResponse.json({ success: false, data: null, error: { code, message: 'server text', details: [] } }, { status: 409 })
      }),
    )
    const { user } = open(PATH)
    await user.click(await allocate())
    applicationData.applications = []
    await user.click(inDialog().getByRole('button', { name: 'Xếp phòng' }))
    const alert = await screen.findByRole('alert')
    expect(alert).toHaveTextContent(message)
    expect(alert).not.toHaveTextContent('server text')
    expect(alert).not.toHaveTextContent('Có lỗi xảy ra')
    await noDialog()
    expect(await screen.findByText(/Hàng chờ đang trống/)).toBeInTheDocument()
    expect(sent).toBe(1)
  })

  it.each([
    ['ROOM_NOT_ALLOCATABLE', 409, /hiện không nhận sinh viên/],
    ['ALLOCATION_HELD', 409, /./],
    ['NOT_FOUND', 404, /Phòng không tồn tại hoặc không thuộc tòa bạn phụ trách/],
  ])('AC-S2-F24-003-06 explains %s and keeps the room choice open', async (code, status, message) => {
    refuse('get', '/api/allocation-candidates', code, status)
    open(PATH)
    expect(await screen.findByRole('alert')).toHaveTextContent(message)
    expect(screen.queryByText('server text')).not.toBeInTheDocument()
    await waitFor(() => expect(screen.getByRole('combobox', { name: 'Phòng' })).toBeEnabled())
  })
})
