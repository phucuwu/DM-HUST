import { fireEvent, screen, waitFor, within } from '@testing-library/react'
import { http } from 'msw'
import { afterEach, describe, expect, it } from 'vitest'
import { financeData } from '../../mocks/finance'
import { server } from '../../mocks/server'
import { failWith } from '../../test/helpers'
import { AN, CHAU, prepareBatch } from './billingTestUtils'
import { inDialog, json, noDialog, open, posts, record } from './testUtils'

afterEach(() => server.events.removeAllListeners())

const ISSUE = '/api/finance/billing-batches/:id/issue'
const issues = (sent: ReturnType<typeof record>) => posts(sent).filter((s) => s.path.endsWith('/issue'))

async function confirmStep(students = [AN], due = '2026-12-31') {
  const app = await prepareBatch(students)
  fireEvent.change(await screen.findByLabelText('Hạn thanh toán'), { target: { value: due } })
  await app.user.click(screen.getByRole('button', { name: 'Phát hành' }))
  return app
}

const confirm = (user: ReturnType<typeof open>['user'], name = 'Phát hành') => user.click(inDialog().getByRole('button', { name }))

describe('US-S2-F27-007 issue', () => {
  it('AC-S2-F27-007-01 confirms month, students and due date, then links the results', async () => {
    financeData.noCharge = [CHAU]
    const sent = record()
    const { user } = await confirmStep([AN, CHAU])
    expect(inDialog().getByText(/Tháng 11\/2026, 2 sinh viên, hạn thanh toán 31\/12\/2026/)).toBeInTheDocument()
    const revision = financeData.batches[0].revision
    await confirm(user)
    await noDialog()
    expect(json(issues(sent)[0])).toEqual({ expectedRevision: revision, dueDate: '2026-12-31', requestId: expect.any(String) })
    expect(await screen.findByRole('link', { name: 'Hóa đơn 1' })).toHaveAttribute('href', `/tai-chinh/hoa-don/${financeData.invoices[0].id}`)
    expect(screen.getByRole('link', { name: /Kết quả không phải thu:/ })).toHaveAttribute('href', `/tai-chinh/ket-qua/${financeData.results[0].resultId}`)
    await waitFor(() => expect(screen.queryByText('Sẵn sàng phát hành')).not.toBeInTheDocument())
    expect(screen.queryByRole('button', { name: 'Phát hành' })).not.toBeInTheDocument()
  })

  it.each([
    ['REVISION_CONFLICT', /Dữ liệu vừa thay đổi/],
    ['BILLING_BATCH_NOT_READY', /Đợt tính còn trường hợp thiếu dữ liệu/],
  ])('AC-S2-F27-007-02 reads the batch again on %s and issues nothing by itself', async (code, message) => {
    failWith('post', ISSUE, 409, code)
    const sent = record()
    const { user } = await confirmStep()
    await confirm(user)
    await noDialog()
    expect(await screen.findByText(message)).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Tính lại' })).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Phát hành' })).toBeDisabled()
    // These facts would contradict the refusal.
    expect(screen.queryByText('Sẵn sàng phát hành')).not.toBeInTheDocument()
    await waitFor(() => expect(sent.some((s) => s.method === 'GET' && s.path === `/billing-batches/${financeData.batches[0].id}`)).toBe(true))
    expect(issues(sent)).toHaveLength(1)
  })

  it.each([
    ['CONCURRENT_RETRY', () => failWith('post', ISSUE, 409, 'CONCURRENT_RETRY')],
    ['no answer', () => server.use(http.post(ISSUE, () => Response.error()))],
  ])('AC-S2-F27-007-03 sends the same issue again after %s', async (_, break_) => {
    const sent = record()
    const { user } = await confirmStep()
    break_()
    await confirm(user)
    const retry = await inDialog().findByRole('button', { name: 'Thử lại' })
    server.resetHandlers()
    await user.dblClick(retry)
    await noDialog()
    expect(issues(sent)).toHaveLength(2)
    expect(issues(sent)[1].body).toBe(issues(sent)[0].body)
    const main = screen.getByRole('main')
    expect(within(main).getByText('Đã phát hành 1 hóa đơn; 0 trường hợp không phải thu.')).toBeInTheDocument()
  })

  it('AC-S2-F27-007-04 keeps the dialog open for a due date before today', async () => {
    const { user } = await confirmStep([AN], '2026-12-01')
    await confirm(user)
    expect(await inDialog().findByText('Hạn thanh toán không được trước hôm nay.')).toBeInTheDocument()
    expect(financeData.invoices).toEqual([])
  })
})
