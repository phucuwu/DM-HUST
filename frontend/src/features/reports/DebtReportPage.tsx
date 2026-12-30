import { ReceiptText, X } from 'lucide-react'
import { useState } from 'react'
import { useSearchParams } from 'react-router'
import { ErrorCode, isApiError } from '../../api/errors'
import type { DebtReport, DebtReportRow, DebtStatus } from '../../api/types'
import { formatDate, formatDateTime, formatMoney, fromLocalInput, toLocalInput } from '../../shared/format'
import { notices, pages } from '../../shared/messages'
import { EmptyState } from '../../shared/ui/EmptyState'
import { ErrorState } from '../../shared/ui/ErrorState'
import { Pager, SelectField } from '../../shared/ui/fields'
import { Notice, TextInput } from '../../shared/ui/form'
import { LoadingState } from '../../shared/ui/LoadingState'
import { PageTitle } from '../../shared/ui/PageTitle'
import { cell, rowClass } from '../housing/helpers'
import { Table } from '../housing/shared'
import { loadProblem } from '../notices/helpers'
import { useDebtReport, type ReportFilters } from './api'
import { ExportCsv } from './ExportCsv'

const t = notices.report
const STATUSES: DebtStatus[] = ['OUTSTANDING', 'SETTLED', 'CREDIT', 'ALL']

// A flagged balance has no amount.
const money = (value: number | null) => (value === null ? '—' : formatMoney(value))
const monthText = (month: string) => month.split('-').reverse().join('/')
const studentName = (row: DebtReportRow) => row.studentName ?? row.studentAccountId

// Applied when the field is left or Enter is pressed, not at each digit typed.
function ReferenceField({ reference, error, onApply }: { reference: string | undefined; error: string | null; onApply: (reference: string | undefined) => void }) {
  const shown = reference && !Number.isNaN(Date.parse(reference)) ? toLocalInput(reference) : ''
  const [local, setLocal] = useState(shown)
  const apply = () => {
    if (local !== shown) onApply(local ? fromLocalInput(local) : undefined)
  }
  return (
    <TextInput
      type="datetime-local"
      label={t.reference}
      hint={t.referenceHint}
      error={error}
      value={local}
      onChange={(e) => setLocal(e.target.value)}
      onBlur={apply}
      onKeyDown={(e) => {
        if (e.key === 'Enter') apply()
      }}
    />
  )
}

function Flags({ flags }: { flags: DebtReport['flags'] }) {
  return (
    <Notice tone="warning">
      <p className="font-medium">{t.flagsTitle}</p>
      <ul className="mt-1 list-disc pl-4">
        {flags.map((flag, i) => (
          <li key={i} className="break-words">
            {flag.scope === 'INVOICE' ? t.oneInvoice(flag.invoiceRef ?? '') : t.wholeReport}: {t.problem[flag.problem]}
            {flag.reasons.length > 0 && ` (${flag.reasons.join(', ')})`}
          </li>
        ))}
      </ul>
    </Notice>
  )
}

// The Finance debt report and its export (AC-S2-F26-006, 007).
export function DebtReportPage() {
  const [params, setParams] = useSearchParams()
  const page = Math.max(0, Number(params.get('page')) || 0)
  const filters: ReportFilters = {
    reference: params.get('reference') ?? undefined,
    billingMonth: params.get('month') ?? undefined,
    status: STATUSES.find((s) => s === params.get('status')),
    studentId: params.get('student') ?? undefined,
  }
  const report = useDebtReport(filters, page)
  // After an error nothing older is shown as the answer.
  const data = report.isError ? undefined : report.data

  // A new filter starts again at the first page.
  const set = (changes: Record<string, string | undefined>) => {
    const next = new URLSearchParams(params)
    next.delete('page')
    for (const [key, value] of Object.entries(changes)) {
      if (value) next.set(key, value)
      else next.delete(key)
    }
    setParams(next)
  }
  const futureReference =
    isApiError(report.error) && report.error.code === ErrorCode.VALIDATION_FAILED && report.error.details.some((d) => d.field === 'reference')
  const chosen = data?.rows.find((r) => r.studentAccountId === filters.studentId)
  const nameOf = (accountId: string) => {
    const row = data?.rows.find((r) => r.studentAccountId === accountId)
    return row ? studentName(row) : accountId
  }

  return (
    <section>
      <PageTitle icon={ReceiptText} kind="students">
        {notices.nav.debtReport}
      </PageTitle>
      <div className="mt-5 grid gap-4">
        <div className="grid gap-4 rounded-xl border border-border-strong bg-surface p-4">
          <div className="grid gap-4 sm:grid-cols-3">
            <ReferenceField key={filters.reference ?? ''} reference={filters.reference} error={futureReference ? t.futureReference : null} onApply={(reference) => set({ reference })} />
            <TextInput type="month" label={t.billingMonth} value={filters.billingMonth ?? ''} onChange={(e) => set({ month: e.target.value })} />
            <SelectField
              label={t.status}
              allowEmpty={false}
              options={t.statuses}
              value={filters.status ?? 'OUTSTANDING'}
              onChange={(e) => set({ status: e.target.value })}
            />
          </div>
          {filters.studentId && (
            <p className="flex min-w-0 flex-wrap items-center gap-2 text-sm">
              <span className="text-muted">{t.student}:</span>
              <span className="min-w-0 break-all font-medium">{chosen ? studentName(chosen) : filters.studentId}</span>
              <button type="button" aria-label={t.clearStudent} onClick={() => set({ student: undefined })} className="grid size-9 max-md:size-11 place-items-center rounded-lg hover:bg-item-hover">
                <X className="size-4" aria-hidden />
              </button>
            </p>
          )}
          <ExportCsv key={`${JSON.stringify(filters)}${data?.resultFingerprint}`} filters={filters} report={data} />
        </div>

        {report.isError ? (
          !futureReference && <ErrorState title={pages.common.loadFailed} detail={loadProblem(report.error)} onRetry={() => void report.refetch()} />
        ) : !data ? (
          <LoadingState />
        ) : (
          <>
            {data.flags.length > 0 && <Flags flags={data.flags} />}
            <p className="text-sm text-muted">{t.asOf(formatDateTime(data.reference))}</p>
            <dl className="grid gap-4 sm:grid-cols-3">
              {(['outstanding', 'overdue', 'credit'] as const).map((key) => (
                <div key={key} className="min-w-0 rounded-xl border border-border-strong bg-surface p-4">
                  <dt className="text-sm text-muted">{t[key]}</dt>
                  <dd className="mt-1 text-lg font-semibold tabular-nums">{money(data.totals[key])}</dd>
                </div>
              ))}
            </dl>
            {data.rows.length === 0 ? (
              <EmptyState>{t.empty}</EmptyState>
            ) : (
              <div className="grid min-w-0 gap-4">
                <Table head={[t.invoice, t.student, t.billingMonth, t.dueDate, t.originalCharges, t.netAdjustments, t.adjustedCharges, t.netConfirmedReceipts, t.outstanding, t.credit]}>
                  {data.rows.map((row) => (
                    <tr key={row.invoiceRef} className={rowClass}>
                      <td className={`${cell} whitespace-nowrap`}>{row.invoiceRef}</td>
                      <td className={cell}>
                        <button type="button" aria-label={t.onlyStudent(studentName(row))} onClick={() => set({ student: row.studentAccountId })} className="min-h-9 text-left font-medium text-primary hover:underline">
                          {studentName(row)}
                        </button>
                        {row.studentId && <span className="block text-xs tabular-nums text-muted">{row.studentId}</span>}
                      </td>
                      <td className={cell}>{monthText(row.billingMonth)}</td>
                      <td className={cell}>{formatDate(row.dueDate)}</td>
                      {[row.originalCharges, row.netAdjustments, row.adjustedCharges, row.netConfirmedReceipts, row.outstanding, row.credit].map((value, i) => (
                        <td key={i} className={`${cell} whitespace-nowrap tabular-nums`}>
                          {money(value)}
                        </td>
                      ))}
                    </tr>
                  ))}
                </Table>
                <div className="min-w-0">
                  <h2 className="mb-2 text-sm font-semibold">{t.studentTotals}</h2>
                  <Table head={[t.student, t.outstanding, t.credit]}>
                    {data.studentTotals.map((total) => (
                      <tr key={total.studentAccountId} className={rowClass}>
                        <td className={cell}>{nameOf(total.studentAccountId)}</td>
                        <td className={`${cell} tabular-nums`}>{money(total.outstanding)}</td>
                        <td className={`${cell} tabular-nums`}>{money(total.credit)}</td>
                      </tr>
                    ))}
                  </Table>
                </div>
                {/* The next pages are read at the time of the shown report. */}
                <Pager page={page} totalPages={data.totalPages} onPage={(next) => set({ reference: data.reference, page: next > 0 ? String(next) : undefined })} />
              </div>
            )}
          </>
        )}
      </div>
    </section>
  )
}
