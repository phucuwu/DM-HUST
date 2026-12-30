import { screen } from '@testing-library/react'
import { http, HttpResponse } from 'msw'
import { describe, expect, it } from 'vitest'
import { APP_APPROVED, APP_REJECTED, APP_SUBMITTED, applicationData } from '../../mocks/applications'
import { server } from '../../mocks/server'
import { signInAs } from '../../mocks/state'
import { formatDateTime } from '../../shared/format'
import { renderApp } from '../../test/renderApp'

const AN = 'an.nv213001@sis.hust.edu.vn'
const CHAU = 'chau.lm214502@sis.hust.edu.vn'
const find = (id: string) => applicationData.applications.find((a) => a.id === id)!

describe('US-S2-F18-002 follow my applications', () => {
  it('AC-S2-F18-002-01 lists the own applications, newest first', async () => {
    signInAs(CHAU)
    renderApp('/ho-so-dang-ky')
    const links = await screen.findAllByRole('link', { name: /^APP-/ })
    expect(links.map((l) => l.textContent)).toEqual(['APP-2026-000002', 'APP-2026-000004', 'APP-2026-000003'])
    expect(screen.getByText('Đã nộp')).toBeInTheDocument()
    expect(screen.getByText('Đã rút')).toBeInTheDocument()
    expect(screen.getAllByText('Học kỳ 2 năm học 2026-2027')).toHaveLength(2)
    expect(screen.getByText(formatDateTime(find(APP_SUBMITTED).submittedAt))).toBeInTheDocument()
  })

  it('AC-S2-F18-002-01 pages the list and shows the empty and error states', async () => {
    const seed = find(APP_SUBMITTED)
    applicationData.applications = Array.from({ length: 21 }, (_, i) => ({ ...seed, id: `x-${i}`, reference: `APP-2026-1${String(i).padStart(5, '0')}` }))
    signInAs(CHAU)
    const first = renderApp('/ho-so-dang-ky?page=1')
    expect(await screen.findAllByRole('link', { name: /^APP-/ })).toHaveLength(1)
    expect(screen.getByRole('button', { name: 'Trang 2/2' })).toHaveAttribute('aria-current', 'page')
    first.unmount()
    applicationData.applications = []
    const second = renderApp('/ho-so-dang-ky')
    expect(await screen.findByText('Bạn chưa nộp hồ sơ nào.')).toBeInTheDocument()
    second.unmount()
    server.use(http.get('/api/me/applications', () => HttpResponse.error()))
    renderApp('/ho-so-dang-ky')
    expect(await screen.findByText('Không tải được dữ liệu')).toBeInTheDocument()
  })

  it('AC-S2-F18-002-02 shows a rejection with its reason and appeal deadline', async () => {
    signInAs(AN)
    renderApp(`/ho-so-dang-ky/${APP_REJECTED}`)
    expect(await screen.findByRole('heading', { name: 'Hồ sơ bị từ chối.' })).toBeInTheDocument()
    expect(screen.getByText('Thiếu giấy xác nhận hoàn cảnh khó khăn')).toBeInTheDocument()
    const d = find(APP_REJECTED).reviews[0]
    expect(screen.getByText(formatDateTime(d.decidedAt))).toBeInTheDocument()
    expect(screen.getByText(formatDateTime(d.appealOpenUntil!))).toBeInTheDocument()
    expect(screen.queryByText('Điểm ưu tiên')).not.toBeInTheDocument()
  })

  it('AC-S2-F18-002-02 shows the score of an approval and the outcome of an appeal, never points or a reviewer', async () => {
    const a = find(APP_APPROVED)
    applicationData.appeals.push({
      ...applicationData.appeals[0],
      id: 'p',
      applicationId: a.id,
      status: 'UPHELD',
      decisionNote: 'Đã kiểm tra lại giấy tờ',
      decidedAt: a.submittedAt,
    })
    signInAs(CHAU)
    const { container } = renderApp(`/ho-so-dang-ky/${APP_APPROVED}`)
    expect(await screen.findByText('1/2')).toBeInTheDocument()
    expect(screen.getByText('Được chấp nhận')).toBeInTheDocument()
    expect(screen.getByText('Đã kiểm tra lại giấy tờ')).toBeInTheDocument()
    expect(container).not.toHaveTextContent(a.reviews[0].decidedBy!)
  })

  it("AC-S2-F18-002-02 answers another student's application as not found", async () => {
    signInAs(AN)
    renderApp(`/ho-so-dang-ky/${APP_APPROVED}`)
    expect(await screen.findByText('Không tìm thấy')).toBeInTheDocument()
  })

  it('AC-S2-F18-002-03 shows a queue position with its note, and nothing while it is null', async () => {
    signInAs(CHAU)
    const first = renderApp(`/ho-so-dang-ky/${APP_APPROVED}`)
    expect(await screen.findByText(/Vị trí trong hàng chờ/)).toHaveTextContent('Vị trí trong hàng chờ: 3 · Vị trí có thể thay đổi.')
    first.unmount()
    renderApp(`/ho-so-dang-ky/${APP_SUBMITTED}`)
    await screen.findByRole('heading', { name: 'Hồ sơ đang chờ xét duyệt.' })
    expect(screen.queryByText(/Vị trí/)).not.toBeInTheDocument()
  })
})
