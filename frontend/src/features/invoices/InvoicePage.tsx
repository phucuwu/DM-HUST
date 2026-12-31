import { ReceiptText } from 'lucide-react'
import { useParams } from 'react-router'
import type { MyInvoice } from '../../api/types'
import { formatDate, formatDateTime, formatVndText } from '../../shared/format'
import { finance, invoices as t } from '../../shared/messages'
import { Field } from '../../shared/ui/Field'
import { StatusBadge } from '../../shared/ui/fields'
import { PageTitle } from '../../shared/ui/PageTitle'
import { paths } from '../auth/permissions'
import { card } from '../applications/helpers'
import { cell, rowClass } from '../housing/helpers'
import { BackLink, DetailState, Table } from '../housing/shared'
import { useMyInvoice } from './api'
import { ClaimList } from './ClaimList'
import { settlementTone } from './helpers'
import { InvoiceState } from './InvoiceState'
import { TransferBlock } from './TransferBlock'

export function InvoicePage() {
  const { invoiceId = '' } = useParams()
  const invoice = useMyInvoice(invoiceId)
  return (
    <section className="grid max-w-3xl grid-cols-1 gap-4">
      <BackLink to={paths.myInvoices} />
      <InvoiceState query={invoice}>
        <DetailState query={invoice}>{() => <Details key={invoiceId} invoice={invoice.data!} />}</DetailState>
      </InvoiceState>
    </section>
  )
}

// The backend names a charge by its kind; any other label is shown as sent.
const chargeName = (label: string) => (finance.kind as Record<string, string>)[label] ?? label

const money = (value: string) => <span className="whitespace-nowrap tabular-nums">{formatVndText(value)}</span>

function Details({ invoice }: { invoice: MyInvoice }) {
  return (
    <>
      <PageTitle icon={ReceiptText} kind="rooms" className="break-all">
        {invoice.invoiceReference}
      </PageTitle>
      <div className="flex flex-wrap gap-1.5">
        <StatusBadge tone={settlementTone[invoice.settlement]}>{t.settlement[invoice.settlement]}</StatusBadge>
        {invoice.overdue && <StatusBadge tone="danger">{t.overdue}</StatusBadge>}
      </div>
      <dl className={`${card} grid grid-cols-2 gap-4 sm:grid-cols-3`}>
        <Field label={t.outstanding} value={money(invoice.outstandingVnd)} />
        <Field label={t.confirmed} value={money(invoice.netConfirmedVnd)} />
        <Field label={t.credit} value={money(invoice.creditVnd)} />
        <Field label={t.original} value={money(invoice.originalVnd)} />
        <Field label={t.adjusted} value={money(invoice.adjustedVnd)} />
        <Field label={t.due} value={formatDate(invoice.dueDate)} />
        <Field label={t.issuedAt} value={formatDate(invoice.issuedAt)} />
      </dl>

      <TransferBlock invoiceId={invoice.id} />
      <ClaimList invoice={invoice} />

      <h2 className="text-base font-semibold">{t.postings}</h2>
      {invoice.postings.length === 0 ? (
        <p className="text-sm text-muted">{t.noPostings}</p>
      ) : (
        <div className="min-w-0">
          <Table head={[t.time, t.kind, t.amount]}>
            {invoice.postings.map((p) => (
              <tr key={p.id} className={rowClass}>
                <td className={cell}>{formatDateTime(p.postedAt)}</td>
                <td className={cell}>{t.postingKind[p.kind]}</td>
                <td className={cell}>{money(p.deltaVnd)}</td>
              </tr>
            ))}
          </Table>
        </div>
      )}

      <h2 className="text-base font-semibold">{t.lines}</h2>
      <div className="min-w-0">
        <Table head={[t.line, t.amount]}>
          {invoice.lines.map((line) => (
            <tr key={line.id} className={rowClass}>
              <td className={cell}>{chargeName(line.label)}</td>
              <td className={cell}>{money(line.amountVnd)}</td>
            </tr>
          ))}
        </Table>
      </div>

      <h2 className="text-base font-semibold">{t.adjustments}</h2>
      {invoice.adjustments.length === 0 ? (
        <p className="text-sm text-muted">{t.noAdjustments}</p>
      ) : (
        <div className="min-w-0">
          <Table head={[t.time, t.amount, t.reason]}>
            {invoice.adjustments.map((a) => (
              <tr key={a.id} className={rowClass}>
                <td className={cell}>{formatDateTime(a.postedAt)}</td>
                <td className={cell}>{money(a.deltaVnd)}</td>
                <td className={cell}>{a.reason}</td>
              </tr>
            ))}
          </Table>
        </div>
      )}
    </>
  )
}
