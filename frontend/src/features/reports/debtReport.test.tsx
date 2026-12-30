import { fireEvent, screen, waitFor, within } from '@testing-library/react'
import { http, HttpResponse } from 'msw'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { accounts } from '../../mocks/fixtures'
import { addNoticesDemo, noticeData, STUDENT_CHAU } from '../../mocks/notices'
import { server } from '../../mocks/server'
import { open, refuse, STAFF } from '../residency/testUtils'

const FINANCE = 'lan.vt@ktx.hust.edu.vn'
const PATH = '/api/finance/debt-report'
const CSV = '/api/finance/debt-report.csv'

let sent: URL[] = []
let saved: string[] = []
const collect = ({ request }: { request: Request }) => sent.push(new URL(request.url))
const reports = () => sent.filter((u) => u.pathname === PATH).map((u) => Object.fromEntries(u.searchParams))
const exports = () => sent.filter((u) => u.pathname === CSV).map((u) => Object.fromEntries(u.searchParams))

beforeEach(() => {
  addNoticesDemo()
  sent = []
  saved = []
  server.events.on('request:start', collect)
  URL.createObjectURL = vi.fn(() => 'blob:mock')
  URL.revokeObjectURL = vi.fn()
  vi.spyOn(HTMLAnchorElement.prototype, 'click').mockImplementation(function (this: HTMLAnchorElement) {
    if (this.download) saved.push(this.download)
  })
})
afterEach(() => {
  server.events.removeListener('request:start', collect)
  vi.restoreAllMocks()
})

const openReport = async (path = '/bao-cao-cong-no') => {
  const app = open(path, FINANCE)
  await screen.findByRole('button', { name: 'Xuất CSV' })
  await screen.findByText(/^Số liệu tại/)
  return app
}

const exportButton = () => screen.getByRole('button', { name: 'Xuất CSV' })
const reportRows = () => within(screen.getAllByRole('table')[0]).getAllByRole('row').slice(1)
const flag = () => {
  noticeData.flags = [
    { scope: 'INVOICE', invoiceRef: 'INV-2026-11-0001', problem: 'INCOMPLETE', reasons: ['MISSING_RECEIPT'] },
    { scope: 'REPORT', invoiceRef: null, problem: 'UNRECONCILED', reasons: [] },
  ]
}

describe('US-S2-F26-006 read the debt report', () => {
  it('AC-S2-F26-006-01 shows the report time, the totals and every field of the rows', async () => {
    await openReport()
    expect(screen.getByText(/^Số liệu tại \d{2}:\d{2} \d{2}\/\d{2}\/\d{4}$/)).toBeInTheDocument()
    expect(screen.getByText('Còn nợ', { selector: 'dt' }).nextElementSibling).toHaveTextContent('700.000 đ')
    expect(screen.getByText('Quá hạn', { selector: 'dt' }).nextElementSibling).toHaveTextContent('700.000 đ')
    expect(screen.getByText('Số dư thừa', { selector: 'dt' }).nextElementSibling).toHaveTextContent('0 đ')
    expect(reportRows()).toHaveLength(3)
    for (const value of ['INV-2026-11-0001', 'Nguyễn Văn An', '20213001', '11/2026', '15/11/2026', '400.000 đ', '-50.000 đ', '350.000 đ', '0 đ']) {
      expect(reportRows()[0]).toHaveTextContent(value)
    }
    expect(reports()).toEqual([{ page: '0', size: '20' }])
  })

  it('AC-S2-F26-006-01 says when there is no row', async () => {
    noticeData.rows = []
    await openReport()
    expect(screen.getByText('Không có hóa đơn nào khớp bộ lọc.')).toBeInTheDocument()
  })

  it('AC-S2-F26-006-02 sends each filter from page 0 and keeps them when the page changes', async () => {
    const extra = noticeData.rows[1]
    noticeData.rows.push(...Array.from({ length: 25 }, (_, i) => ({ ...extra, invoiceRef: `INV-X-${i}` })))
    const { user } = await openReport()
    const time = screen.getByLabelText('Thời điểm báo cáo')
    fireEvent.change(time, { target: { value: '2026-12-20T08:00' } })
    fireEvent.blur(time)
    await waitFor(() => expect(reports().pop()).toEqual({ reference: '2026-12-20T01:00:00.000Z', page: '0', size: '20' }))
    fireEvent.change(screen.getByLabelText('Tháng tính phí'), { target: { value: '2026-12' } })
    await user.selectOptions(screen.getByLabelText('Tình trạng số dư'), 'ALL')
    await user.click((await screen.findAllByRole('button', { name: 'Chỉ xem Lê Minh Châu' }))[0])
    const filters = { reference: '2026-12-20T01:00:00.000Z', billingMonth: '2026-12', status: 'ALL', studentId: STUDENT_CHAU, size: '20' }
    await waitFor(() => expect(reports().pop()).toEqual({ ...filters, page: '0' }))
    await user.click(await screen.findByRole('button', { name: /^Trang 2/ }))
    await waitFor(() => expect(reports().pop()).toEqual({ ...filters, page: '1' }))
    await user.click(await screen.findByRole('button', { name: 'Bỏ lọc sinh viên' }))
    await waitFor(() => expect(reports().pop()).toEqual({ reference: filters.reference, billingMonth: '2026-12', status: 'ALL', size: '20', page: '0' }))
  })

  it('AC-S2-F26-006-02 keeps the report time of the shown report when the page changes', async () => {
    const extra = noticeData.rows[1]
    noticeData.rows.push(...Array.from({ length: 25 }, (_, i) => ({ ...extra, invoiceRef: `INV-X-${i}` })))
    const { user } = await openReport()
    await user.click(await screen.findByRole('button', { name: /^Trang 2/ }))
    await waitFor(() => expect(reports()).toHaveLength(2))
    expect(reports()[1].reference).toMatch(/^\d{4}-\d{2}-\d{2}T/)
    expect(reports()[1].page).toBe('1')
  })

  it('AC-S2-F26-006-03 warns about each flag and shows the account id of a student without a label', async () => {
    flag()
    await openReport()
    const warning = screen.getByRole('alert')
    expect(warning).toHaveTextContent('Hóa đơn INV-2026-11-0001: thiếu dữ liệu (MISSING_RECEIPT)')
    expect(warning).toHaveTextContent('Toàn bộ báo cáo: không khớp số liệu')
    expect(warning).toHaveTextContent('Các số tổng không đáng tin cậy và không xuất được CSV.')
    expect(screen.getByText('Còn nợ', { selector: 'dt' }).nextElementSibling).toHaveTextContent('—')
    expect(reportRows()[2]).toHaveTextContent('c5000001-0000-4000-8000-000000000001')
  })

  it('AC-S2-F26-006-04 shows a refused report time at the filter, without an older result', async () => {
    await openReport()
    const time = screen.getByLabelText('Thời điểm báo cáo')
    fireEvent.change(time, { target: { value: '2099-01-01T00:00' } })
    fireEvent.keyDown(time, { key: 'Enter' })
    expect(await screen.findByText('Thời điểm báo cáo không được ở tương lai.')).toBeInTheDocument()
    expect(screen.queryByRole('table')).not.toBeInTheDocument()
    expect(screen.queryByText(/^Số liệu tại/)).not.toBeInTheDocument()
    expect(exportButton()).toBeDisabled()
  })

  it.each([STAFF, 'ha.pt@ktx.hust.edu.vn'])('AC-S2-F26-006-04 gives %s no entry and the forbidden page', async (email) => {
    expect(accounts.find((a) => a.me.email === email)!.me.roles).not.toContain('FINANCE_STAFF')
    open('/bao-cao-cong-no', email)
    expect(await screen.findByText('Bạn không có quyền xem trang này')).toBeInTheDocument()
    expect(screen.queryByRole('link', { name: 'Báo cáo công nợ' })).not.toBeInTheDocument()
    expect(reports()).toEqual([])
  })
})

describe('US-S2-F26-007 export the report as CSV', () => {
  it('AC-S2-F26-007-01 sends the shown reference, filters and fingerprint and saves the file', async () => {
    const { user, app } = await openReport('/bao-cao-cong-no?month=2026-12&status=ALL')
    await user.click(exportButton())
    await waitFor(() => expect(saved).toHaveLength(1))
    expect(saved[0]).toMatch(/^debt-report-\d{8}T\d{6}Z\.csv$/)
    expect(exports()).toEqual([{ reference: expect.stringMatching(/^\d{4}-/), billingMonth: '2026-12', status: 'ALL', fingerprint: 'fp-1-|2026-12|ALL' }])
    expect(app.location()).toBe('/bao-cao-cong-no?month=2026-12&status=ALL')
  })

  it('AC-S2-F26-007-02 asks to load the report again after REPORT_CHANGED and saves nothing', async () => {
    const { user } = await openReport('/bao-cao-cong-no?status=ALL')
    noticeData.revision += 1
    await user.click(exportButton())
    expect(await screen.findByRole('alert')).toHaveTextContent('Số liệu đã thay đổi từ lúc bạn xem.')
    expect(saved).toEqual([])
    await user.click(screen.getByRole('button', { name: 'Tải lại báo cáo' }))
    await waitFor(() => expect(reports()).toHaveLength(2))
    expect(reports()[1].status).toBe('ALL')
    await waitFor(() => expect(screen.queryByRole('alert')).not.toBeInTheDocument())
    await user.click(await screen.findByRole('button', { name: 'Xuất CSV' }))
    await waitFor(() => expect(saved).toHaveLength(1))
  })

  it('AC-S2-F26-007-03 disables the export of a flagged report with the reason', async () => {
    flag()
    await openReport()
    expect(exportButton()).toBeDisabled()
    expect(exportButton()).toHaveAccessibleDescription('Không xuất được CSV khi báo cáo còn cảnh báo.')
  })

  it.each([
    ['REPORT_INCOMPLETE', 409, 'Còn số liệu thiếu hoặc không khớp nên không xuất được CSV.'],
    ['FORBIDDEN', 403, 'Bạn không có quyền làm việc này.'],
    ['VALIDATION_FAILED', 400, 'Thông tin chưa hợp lệ.'],
    ['NETWORK_ERROR', 0, 'Không kết nối được tới hệ thống.'],
  ])('AC-S2-F26-007-03 shows the message of %s and saves no file', async (code, status, message) => {
    if (status) refuse('get', CSV, code, status)
    else server.use(http.get(CSV, () => HttpResponse.error()))
    const { user } = await openReport()
    await user.click(exportButton())
    expect(await screen.findByRole('alert')).toHaveTextContent(message)
    expect(saved).toEqual([])
  })
})
