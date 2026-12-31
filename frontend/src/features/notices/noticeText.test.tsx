import { screen, waitFor, within } from '@testing-library/react'
import { http } from 'msw'
import { afterEach, describe, expect, it } from 'vitest'
import { NOTICE_KINDS } from '../../api/types'
import { server } from '../../mocks/server'
import { formatDateTime } from '../../shared/format'
import { setLanguage } from '../../shared/language'
import { ok } from '../../mocks/financeHandlers'
import { AN, open } from '../residency/testUtils'

// The whole text of each kind: the action only. The record is reached by opening the notice.
const TEXTS = {
  APPLICATION_APPROVED: ['Hồ sơ đăng ký của bạn đã được duyệt', 'Your application was approved'],
  APPLICATION_REJECTED: ['Hồ sơ đăng ký của bạn bị từ chối', 'Your application was rejected'],
  APPEAL_DECIDED: ['Khiếu nại của bạn đã có quyết định', 'Your appeal was decided'],
  ROOM_ALLOCATED: ['Bạn đã được xếp phòng', 'A room was allocated to you'],
  ROOM_TRANSFERRED: ['Bạn đã được chuyển phòng', 'You were moved to another room'],
  ASSIGNMENT_CANCELLED: ['Chỗ ở của bạn đã bị hủy', 'Your room place was cancelled'],
  CANCELLATION_REQUEST_DECIDED: ['Yêu cầu hủy chỗ của bạn đã có quyết định', 'Your cancellation request was decided'],
  INVOICE_ISSUED: ['Bạn có hóa đơn mới', 'You have a new invoice'],
  CHARGE_ADJUSTED: ['Một khoản phí của bạn đã được điều chỉnh', 'One of your charges was adjusted'],
  PAYMENT_CLAIM_CONFIRMED: ['Khoản thanh toán của bạn đã được xác nhận', 'Your payment was confirmed'],
  PAYMENT_CLAIM_REJECTED: ['Khoản thanh toán của bạn không được chấp nhận', 'Your payment was not accepted'],
  PAYMENT_POSTING_CORRECTED: ['Một khoản thu của bạn đã được ghi sửa lại', 'One of your payments was corrected'],
  REMINDER_BEFORE_DUE: ['Hóa đơn của bạn sắp đến hạn', 'An invoice is due soon'],
  REMINDER_FIRST_OVERDUE: ['Hóa đơn của bạn đã quá hạn', 'An invoice is overdue'],
}

const CREATED = '2026-12-30T03:00:00Z'
const ID = 'c1000001-0000-4000-8000-000000000001'

// One notice of this kind and record; the answer also holds details that must never show.
const answer = (kind: string, recordType: string, recordRef: string) => {
  const notice = { id: ID, kind, recordType, recordRef, createdAt: CREATED, read: false, amount: 1234567, reason: 'Lý do riêng', studentName: 'Trần Văn Khác' }
  server.use(
    http.get('/api/me/notices', () => ok({ items: [notice], page: 0, size: 20, totalElements: 1, totalPages: 1, unreadCount: 1 })),
    http.post(`/api/me/notices/${ID}/open`, () => ok({ ...notice })),
  )
}

afterEach(() => setLanguage('vi'))

describe('AC-S2-F17-001-05 in-app notice text', () => {
  it('AC-S2-F17-001-05 covers every notice kind', () => {
    expect(Object.keys(TEXTS).sort()).toEqual([...NOTICE_KINDS].sort())
  })

  it.each(
    Object.entries(TEXTS).flatMap(([kind, [vi, en]]) => [
      { kind, lang: 'vi' as const, text: vi, unread: 'Chưa đọc' },
      { kind, lang: 'en' as const, text: en, unread: 'Unread' },
    ]),
  )('AC-S2-F17-001-05 $kind ($lang) shows only its action, the time and the unread mark', async ({ kind, lang, text, unread }) => {
    setLanguage(lang)
    answer(kind, 'INVOICE', 'REF-1')
    open('/thong-bao', AN)
    const button = await screen.findByRole('button', { name: new RegExp(`^${text}`) })
    expect(button.textContent).toBe(`${text}${formatDateTime(CREATED)}${unread}`)
    const row = button.closest('li')!
    expect(within(row).getAllByRole('button')).toHaveLength(2)
    expect(row.textContent).not.toMatch(/1[.,]?234[.,]?567|Lý do riêng|Trần Văn Khác/)
  })

  it.each([
    ['CHARGE_ADJUSTED', 'ADJUSTMENT', 'Điều chỉnh phí ADJ-1'],
    ['PAYMENT_CLAIM_CONFIRMED', 'PAYMENT_ACTION', 'Thao tác thanh toán ADJ-1'],
  ])('AC-S2-F17-001-05 %s opened without a page names only the record reference', async (kind, recordType, record) => {
    answer(kind, recordType, 'ADJ-1')
    const { user, app } = open('/thong-bao', AN)
    await user.click(await screen.findByRole('button', { name: new RegExp(`^${TEXTS[kind as keyof typeof TEXTS][0]}`) }))
    expect(await screen.findByText(`Nội dung này chưa có trang riêng. Mã tham chiếu: ${record}.`)).toBeInTheDocument()
    await waitFor(() => expect(app.location()).toBe('/thong-bao'))
    expect(document.body.textContent).not.toMatch(/1[.,]?234[.,]?567|Lý do riêng|Trần Văn Khác/)
  })
})
