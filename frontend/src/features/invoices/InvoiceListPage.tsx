import { ReceiptText } from 'lucide-react'
import { Link } from 'react-router'
import type { MyInvoiceSummary } from '../../api/types'
import { formatDate, formatVndText } from '../../shared/format'
import { invoices as t } from '../../shared/messages'
import { StatusBadge } from '../../shared/ui/fields'
import { PageTitle } from '../../shared/ui/PageTitle'
import { paths } from '../auth/permissions'
import { cell, rowClass } from '../housing/helpers'
import { Table } from '../housing/shared'
import { usePageParam } from '../residency/helpers'
import { PagedList } from '../residency/PagedList'
import { useMyInvoices } from './api'
import { settlementTone } from './helpers'
import { InvoiceState } from './InvoiceState'

export function InvoiceListPage() {
  const [page, setPage] = usePageParam()
  const list = useMyInvoices(page)
  return (
    <section>
      <PageTitle icon={ReceiptText} kind="rooms">
        {t.nav}
      </PageTitle>
      <div className="mt-5 min-w-0">
        <InvoiceState query={list}>
          <PagedList query={list} page={page} onPage={setPage} empty={t.list.empty}>
            {(items) => <InvoiceTable items={items} />}
          </PagedList>
        </InvoiceState>
      </div>
    </section>
  )
}

function InvoiceTable({ items }: { items: MyInvoiceSummary[] }) {
  return (
    <Table head={[t.reference, t.issuedAt, t.due, t.status, t.outstanding, t.credit]}>
      {items.map((i) => (
        <tr key={i.id} className={`${rowClass} align-top`}>
          <td className={cell}>
            <Link to={paths.myInvoice(i.id)} className="whitespace-nowrap font-medium text-primary hover:underline">
              {i.invoiceReference}
            </Link>
          </td>
          <td className={cell}>{formatDate(i.issuedAt)}</td>
          <td className={cell}>{formatDate(i.dueDate)}</td>
          <td className={cell}>
            <div className="flex flex-wrap gap-1.5">
              <StatusBadge tone={settlementTone[i.settlement]}>{t.settlement[i.settlement]}</StatusBadge>
              {i.overdue && <StatusBadge tone="danger">{t.overdue}</StatusBadge>}
            </div>
          </td>
          <td className={`${cell} whitespace-nowrap tabular-nums`}>{formatVndText(i.outstandingVnd)}</td>
          <td className={`${cell} whitespace-nowrap tabular-nums`}>{i.creditVnd !== '0' && formatVndText(i.creditVnd)}</td>
        </tr>
      ))}
    </Table>
  )
}
