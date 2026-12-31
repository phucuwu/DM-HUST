import { screen, waitFor } from '@testing-library/react'
import axe from 'axe-core'
import { describe, expect, it } from 'vitest'
import { financeData, METER_E, mockInvoice } from '../mocks/finance'
import { APP_REJECTED, APP_SUBMITTED, INTAKE_OPEN } from '../mocks/applications'
import { BUILDING_B5, ROOM_B5_305, TYPE_8 } from '../mocks/housing'
import { addResidencyDemo, RESERVED_AN, RESERVED_THAO } from '../mocks/residency'
import { addNoticesDemo } from '../mocks/notices'
import { addPaymentsDemo, INVOICE_OPEN } from '../mocks/payments'
import { signInAs } from '../mocks/state'
import { renderApp } from './renderApp'

// S3-F20 AC-S3-F20-005-02, layer 1 (research R-6): every route of the UI test log (P01 to P22)
// rendered with a role allowed to open it, checked with axe against WCAG 2.1 A and AA. jsdom has
// no layout, so colour contrast and target size are checked in the browser run of the UI test log.

const STUDENT = 'an.nv213001@sis.hust.edu.vn'
const MANAGER = 'ha.pt@ktx.hust.edu.vn'
const ACCOMMODATION = 'huy.dq@ktx.hust.edu.vn'
const ADMIN = 'long.bd@ktx.hust.edu.vn'
const FINANCE = 'lan.vt@ktx.hust.edu.vn'
const IMPORT = 'f5000000-0000-4000-8000-000000000001'
const READING = 'f4000000-0000-4000-8000-000000000001'
const INVOICE = 'f6000000-0000-4000-8000-000000000001'
const RESULT = 'f7000000-0000-4000-8000-000000000001'

function addFinanceData() {
  financeData.imports.push({ id: IMPORT, revision: 1, accepted: false, rows: [{ row: 1, status: 'VALID', reason: null }], values: [] })
  financeData.readings.push({ id: 'r1', readingId: READING, meterId: METER_E, observedAt: '2026-11-30T03:00:00Z', registerValue: '120', unit: 'kWh', revision: '1', recordedAt: '2026-11-30T04:00:00Z', supersedesRevision: null, sourceCorrectionId: null, reason: null })
  financeData.invoices.push(mockInvoice('a1f0c2d4-0001-4000-8000-000000000001', '2026-11-01', { id: INVOICE }))
  financeData.results.push({ id: 'm1', resultId: RESULT, revision: '1', state: 'NO_CHARGE', sourceCorrectionId: null, recordedAt: '2026-12-01T03:00:00Z', studentAccountId: 'a1f0c2d4-0001-4000-8000-000000000001', billingMonth: '2026-11-01', invoiceId: null })
}

const ROUTES: [string, string, string | null][] = [
  ['P01', '/dang-nhap', null],
  ['P02', '/dang-ky', null],
  ['P03', '/doi-mat-khau', STUDENT],
  ['P04', '/', STUDENT],
  ['P04', '/', MANAGER],
  ['P05', '/ho-so', STUDENT],
  ['P06', '/ho-so/yeu-cau-sua', STUDENT],
  ['P07', '/ho-so/lich-su', STUDENT],
  ['P08', '/ho-so/giay-to', STUDENT],
  ['P09', '/dot-dang-ky', STUDENT],
  ['P10', '/ho-so-dang-ky', STUDENT],
  ['P10', `/ho-so-dang-ky/${APP_REJECTED}`, STUDENT],
  ['P11', '/duyet-ho-so', MANAGER],
  ['P12', '/yeu-cau-sua-ho-so', ADMIN],
  ['P13', '/sinh-vien', MANAGER],
  ['P14', '/toa-nha', MANAGER],
  ['P14', `/toa-nha/${BUILDING_B5}`, MANAGER],
  ['P15', '/phong', MANAGER],
  ['P15', `/phong/${ROOM_B5_305}`, MANAGER],
  ['P16', '/loai-phong', MANAGER],
  ['P16', `/loai-phong/${TYPE_8}`, MANAGER],
  ['P17', '/tinh-hinh-cho-o', ACCOMMODATION],
  ['P18', '/lich-su-phong', MANAGER],
  ['P19', '/quan-ly-dot', ACCOMMODATION],
  ['P19', `/quan-ly-dot/${INTAKE_OPEN}`, ACCOMMODATION],
  ['P20', '/xet-duyet', ACCOMMODATION],
  ['P20', `/xet-duyet/${APP_SUBMITTED}`, ACCOMMODATION],
  ['P21', '/khieu-nai', ACCOMMODATION],
  ['P22', '/khong-co-trang-nay', STUDENT],
  ['S2-F24', '/phong-cua-toi', STUDENT],
  ['S2-F24', `/phong-cua-toi/${RESERVED_AN}`, STUDENT],
  ['S2-F24', `/xep-phong?building=${BUILDING_B5}&room=${ROOM_B5_305}`, ACCOMMODATION],
  ['S2-F24', '/luu-tru', ACCOMMODATION],
  ['S2-F24', `/luu-tru/${RESERVED_THAO}`, ACCOMMODATION],
  ['S2-F24', '/yeu-cau-huy-cho', ACCOMMODATION],
  ['S2-F24', '/can-xu-ly', ACCOMMODATION],
  ['S2-F24', '/can-xu-ly?list=overstay', ACCOMMODATION],
  ['S2-F24', '/hoan-tat-tra-phong', ACCOMMODATION],
  ['S2-F26', '/thong-bao', STUDENT],
  ['S2-F26', '/thu-gui-loi', ACCOMMODATION],
  ['S2-F26', '/bao-cao-cong-no', FINANCE],
  ['S2-F26', '/lich-su-thay-doi', FINANCE],
  ['S2-F25', '/quen-mat-khau', null],
  ['S2-F25', '/yeu-cau-mat-khau-tam', null],
  ['S2-F25', '/reset-password?token=mock-link-usable', null],
  ['S2-F25', '/temporary-password/confirm?token=mock-link-usable', null],
  ['S2-F25', '/tai-khoan-can-bo', ADMIN],
  ['S2-F25', '/phan-cong-toa-nha', ACCOMMODATION],
  ['S2-F25', '/google/result?outcome=failed&reason=CANCELLED', null],
  ['S2-F25', '/tai-khoan-google', STUDENT],
  ['S2-F27', '/tai-chinh/chot-thang', FINANCE],
  ['S2-F27', '/tai-chinh/cong-to', FINANCE],
  ['S2-F27', `/tai-chinh/cong-to/${METER_E}`, FINANCE],
  ['S2-F27', '/tai-chinh/chi-so', FINANCE],
  ['S2-F27', `/tai-chinh/chi-so/nhap/${IMPORT}`, FINANCE],
  ['S2-F27', `/tai-chinh/chi-so/${READING}`, FINANCE],
  ['S2-F27', '/tai-chinh/hoa-don', FINANCE],
  ['S2-F27', `/tai-chinh/hoa-don/${INVOICE}`, FINANCE],
  ['S2-F27', `/tai-chinh/ket-qua/${RESULT}`, FINANCE],
  ['S2-F28', '/hoa-don', STUDENT],
  ['S2-F28', `/hoa-don/${INVOICE_OPEN}`, STUDENT],
  ['S2-F28', '/tai-chinh/thanh-toan', FINANCE],
  ['S2-F28', '/tai-chinh/giao-dich', FINANCE],
  ['S2-F28', '/tai-chinh/tai-khoan-nhan', FINANCE],
]

async function violations(root: Element) {
  const result = await axe.run(root, {
    runOnly: { type: 'tag', values: ['wcag2a', 'wcag2aa', 'wcag21a', 'wcag21aa'] },
    rules: { 'color-contrast': { enabled: false }, 'target-size': { enabled: false } },
  })
  return result.violations
    .filter((v) => v.impact === 'serious' || v.impact === 'critical')
    .map((v) => `${v.id}: ${v.nodes.map((n) => n.target.join(' ')).join(', ')}`)
}

describe('US-S3-F20-005 accessible pages', () => {
  it.each(ROUTES)('AC-S3-F20-005-02 %s %s has no serious or critical axe violation', async (id, path, account) => {
    if (id === 'S2-F24') addResidencyDemo()
    if (id === 'S2-F26') addNoticesDemo()
    if (id === 'S2-F27') addFinanceData()
    if (id === 'S2-F28') addPaymentsDemo()
    if (account) signInAs(account)
    const { container } = renderApp(path)
    await screen.findByRole('heading', { level: 1 }, { timeout: 5000 })
    await waitFor(() => expect(container.querySelector('[aria-busy="true"], .animate-pulse')).toBeNull(), { timeout: 5000 })
    expect(await violations(container)).toEqual([])
  })
})
