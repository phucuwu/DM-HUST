import { useQuery } from '@tanstack/react-query'
import { ReceiptText } from 'lucide-react'
import { useState } from 'react'
import { useParams, useSearchParams } from 'react-router'
import type { Invoice, InvoiceAdjustment, Page } from '../../api/types'
import { formatDate, formatDateTime, formatVndText } from '../../shared/format'
import { finance as t } from '../../shared/messages'
import { Field } from '../../shared/ui/Field'
import { PageTitle } from '../../shared/ui/PageTitle'
import { paths } from '../auth/permissions'
import { cell, rowClass } from '../housing/helpers'
import { BackLink, DetailState, Table } from '../housing/shared'
import { PagedList } from '../residency/PagedList'
import { Amount, Incomplete } from './amounts'
import { finance, financeKeys } from './api'
import { LineToggle } from './ChargeLines'
import { monthText } from './helpers'
import { RoomName, StudentName } from './names'
import { useStudents } from './queries'

export function InvoicePage() {
  const { invoiceId = '' } = useParams()
  const reference = useSearchParams()[0].get('reference') ?? ''
  const invoice = useQuery({
    queryKey: [...financeKeys.all, 'invoice', invoiceId, reference],
    queryFn: () => finance<Invoice>(`/invoices/${invoiceId}`, { query: { referenceId: reference || undefined } }),
  })
  return (
    <section className="grid gap-4">
      <BackLink to={reference ? `${paths.invoices}?reference=${reference}` : paths.invoices} />
      <DetailState query={invoice}>{() => <Details key={invoiceId} invoice={invoice.data!} />}</DetailState>
    </section>
  )
}

function Details({ invoice }: { invoice: Invoice }) {
  const students = useStudents([invoice.studentAccountId])
  return (
    <>
      <PageTitle icon={ReceiptText} kind="rooms" className="break-all">
        {invoice.reference}
      </PageTitle>
      <dl className="grid grid-cols-2 gap-4 rounded-xl border border-border-strong bg-surface p-4 sm:grid-cols-4">
        <Field label={t.invoice.student} value={<StudentName id={invoice.studentAccountId} student={students.get(invoice.studentAccountId)} />} />
        <Field label={t.invoice.month} value={monthText(invoice.billingMonth)} />
        <Field label={t.invoice.due} value={formatDate(invoice.dueDate)} />
        <Field label={t.invoice.issuedAt} value={formatDateTime(invoice.issuedAt)} />
        <Field label={t.invoice.total} value={<Amount value={invoice.originalTotalVnd} />} />
        <Field label={t.invoice.netAdjustmentsVnd} value={<Amount value={invoice.netAdjustmentsVnd} />} />
        <Field label={t.invoice.netReceiptsVnd} value={<Amount value={invoice.netReceiptsVnd} />} />
        <Field label={t.invoice.outstandingVnd} value={<Amount value={invoice.outstandingVnd} />} />
        <Field label={t.invoice.creditVnd} value={<Amount value={invoice.creditVnd} />} />
        <Field label={t.invoice.figuresAt} value={formatDateTime(invoice.financialReference.asOf)} />
      </dl>
      <Incomplete invoice={invoice} />

      <h2 className="text-base font-semibold">{t.close.lines}</h2>
      <div className="min-w-0">
        <Table head={[t.invoice.line, t.assignment.room, t.invoice.amount]}>
          {invoice.lines.map((line) => (
            <tr key={line.id} className={`${rowClass} align-top`}>
              <td className={cell}>
                <LineToggle line={line} />
              </td>
              <td className={cell}>
                <RoomName id={line.roomId} />
              </td>
              <td className={`${cell} whitespace-nowrap tabular-nums`}>{formatVndText(line.amountVnd)}</td>
            </tr>
          ))}
        </Table>
      </div>

      <h2 className="text-base font-semibold">{t.invoice.adjustments}</h2>
      <Adjustments invoice={invoice} />
    </>
  )
}

function Adjustments({ invoice }: { invoice: Invoice }) {
  const [page, setPage] = useState(0)
  const referenceId = invoice.financialReference.referenceId
  const list = useQuery({
    queryKey: [...financeKeys.all, 'adjustments', invoice.id, referenceId, page],
    queryFn: () => finance<Page<InvoiceAdjustment>>(`/invoices/${invoice.id}/adjustments`, { query: { referenceId, page, size: 20 } }),
  })
  return (
    <PagedList query={list} page={page} onPage={setPage} empty={t.invoice.noAdjustments}>
      {(items) => (
        <Table head={[t.invoice.postedAt, t.invoice.amount, t.invoice.reason]}>
          {items.map((a) => (
            <tr key={a.id} className={rowClass}>
              <td className={cell}>{formatDateTime(a.postedAt)}</td>
              <td className={`${cell} whitespace-nowrap tabular-nums`}>{formatVndText(a.deltaVnd)}</td>
              <td className={cell}>{a.reason}</td>
            </tr>
          ))}
        </Table>
      )}
    </PagedList>
  )
}
