import { useQuery } from '@tanstack/react-query'
import { ReceiptText } from 'lucide-react'
import { useState } from 'react'
import { Link, useSearchParams } from 'react-router'
import { isApiError } from '../../api/errors'
import type { InvoicePageData } from '../../api/types'
import { formatDate, formatDateTime } from '../../shared/format'
import { finance as t, messageFor } from '../../shared/messages'
import { SelectField } from '../../shared/ui/fields'
import { Notice, TextInput } from '../../shared/ui/form'
import { PageTitle } from '../../shared/ui/PageTitle'
import { paths } from '../auth/permissions'
import { button, cell, rowClass } from '../housing/helpers'
import { Table } from '../housing/shared'
import { usePageParam } from '../residency/helpers'
import { PagedList } from '../residency/PagedList'
import { Amount, Incomplete } from './amounts'
import { finance, financeKeys } from './api'
import { monthText } from './helpers'
import { StudentName } from './names'
import { useStudentLookup, useStudents } from './queries'
import { ReferenceControl } from './ReferenceControl'
import { StudentSearch } from './StudentPicker'

const NEWEST = 'issuedAt,desc'

export function InvoicesPage() {
  const [params, setParams] = useSearchParams()
  const [page, setPage] = usePageParam()
  const month = params.get('month') ?? ''
  const student = params.get('student') ?? ''
  const sort = params.get('sort') === 'issuedAt,asc' ? 'issuedAt,asc' : NEWEST
  const reference = params.get('reference') ?? ''
  const list = useQuery({
    queryKey: [...financeKeys.all, 'invoices', month, student, sort, reference, page],
    queryFn: () =>
      finance<InvoicePageData>('/invoices', {
        query: { page, size: 20, sort, billingMonth: month ? `${month}-01` : undefined, studentAccountId: student || undefined, referenceId: reference || undefined },
      }),
  })

  // A new filter starts again at the first page.
  const filter = (name: string, value: string) => {
    const next = new URLSearchParams(params)
    if (value) next.set(name, value)
    else next.delete(name)
    next.delete('page')
    setParams(next)
  }

  return (
    <section>
      <PageTitle icon={ReceiptText} kind="rooms">
        {t.nav.invoices}
      </PageTitle>
      <div className="mt-5 grid gap-4">
        <div className="grid min-w-0 gap-4 rounded-xl border border-border-strong bg-surface p-4">
          <div className="grid gap-4 sm:grid-cols-2">
            <TextInput type="month" label={t.invoice.month} value={month} onChange={(e) => filter('month', e.target.value)} />
            <SelectField label={t.invoice.sort} allowEmpty={false} options={{ [NEWEST]: t.invoice.newest, 'issuedAt,asc': t.invoice.oldest }} value={sort} onChange={(e) => filter('sort', e.target.value)} />
          </div>
          <StudentFilter chosen={student} onChoose={(id) => filter('student', id)} />
          <ReferenceControl reference={reference} onChange={(id) => filter('reference', id)} />
        </div>
        {reference && isApiError(list.error) && list.error.status < 500 && list.error.status > 0 ? (
          <Notice tone="danger">{list.error.status === 404 ? t.reference.unknown : messageFor(list.error.code)}</Notice>
        ) : (
          <PagedList query={list} page={page} onPage={setPage} empty={t.invoice.empty}>
            {(_, data) => <InvoiceTable data={data} reference={reference} />}
          </PagedList>
        )}
      </div>
    </section>
  )
}

function InvoiceTable({ data, reference }: { data: InvoicePageData; reference: string }) {
  const students = useStudents([...new Set(data.items.map((i) => i.studentAccountId))])
  return (
    <>
      <p className="mb-2 text-sm text-muted">{t.invoice.asOf(formatDateTime(data.financialReference.asOf))}</p>
      <Table head={[t.invoice.reference, t.invoice.student, t.invoice.month, t.invoice.due, t.invoice.total, t.invoice.outstandingVnd, t.invoice.creditVnd]}>
        {data.items.map((i) => (
          <tr key={i.id} className={`${rowClass} align-top`}>
            <td className={cell}>
              <Link to={`${paths.invoice(i.id)}${reference ? `?reference=${reference}` : ''}`} className="whitespace-nowrap font-medium text-primary hover:underline">
                {i.reference}
              </Link>
              <Incomplete invoice={i} />
            </td>
            <td className={cell}>
              <StudentName id={i.studentAccountId} student={students.get(i.studentAccountId)} />
            </td>
            <td className={cell}>{monthText(i.billingMonth)}</td>
            <td className={cell}>{formatDate(i.dueDate)}</td>
            <td className={cell}>
              <Amount value={i.originalTotalVnd} />
            </td>
            <td className={cell}>
              <Amount value={i.outstandingVnd} />
            </td>
            <td className={cell}>
              <Amount value={i.creditVnd} />
            </td>
          </tr>
        ))}
      </Table>
    </>
  )
}

function StudentFilter({ chosen, onChoose }: { chosen: string; onChoose: (id: string) => void }) {
  const [search, setSearch] = useState('')
  const found = useStudentLookup(search, 0, 10, search !== '' && !chosen)
  const names = useStudents(chosen ? [chosen] : [])

  if (chosen) {
    const who = names.get(chosen)
    return (
      <div className="flex flex-wrap items-center gap-3 text-sm">
        <span>{t.invoice.of(who ? `${who.fullName} (${who.studentId})` : chosen)}</span>
        <button
          type="button"
          className={button}
          onClick={() => {
            setSearch('')
            onChoose('')
          }}
        >
          {t.invoice.allStudents}
        </button>
      </div>
    )
  }
  return (
    <div className="grid min-w-0 gap-2">
      <StudentSearch onSearch={setSearch} />
      {found.data?.items.length === 0 && <p className="text-sm text-muted">{t.picker.empty}</p>}
      <div className="flex flex-wrap gap-2">
        {found.data?.items.map((s) => (
          <button key={s.accountId} type="button" className={button} onClick={() => onChoose(s.accountId)}>
            {s.fullName} · {s.studentId}
          </button>
        ))}
      </div>
    </div>
  )
}
