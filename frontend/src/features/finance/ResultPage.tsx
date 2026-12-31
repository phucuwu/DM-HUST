import { useQuery, useQueryClient } from '@tanstack/react-query'
import { Calculator } from 'lucide-react'
import { useState } from 'react'
import { Link, useParams } from 'react-router'
import { ErrorCode } from '../../api/errors'
import type { MonthResult, MonthResultRevision, Page } from '../../api/types'
import { formatDateTime } from '../../shared/format'
import { finance as t } from '../../shared/messages'
import { Field } from '../../shared/ui/Field'
import { PageTitle } from '../../shared/ui/PageTitle'
import { paths } from '../auth/permissions'
import { cell, primary, rowClass } from '../housing/helpers'
import { BackLink, DetailState, Table } from '../housing/shared'
import { PagedList } from '../residency/PagedList'
import { finance, financeKeys, post } from './api'
import { FinanceDialog } from './FinanceDialog'
import { monthText } from './helpers'
import { StudentName } from './names'
import { useStudents } from './queries'
import { useSource } from './SourceFields'
import { useRequestId } from './useRequestId'

export function ResultPage() {
  const { resultId = '' } = useParams()
  const result = useQuery({
    queryKey: [...financeKeys.all, 'result', resultId],
    queryFn: () => finance<MonthResult>(`/billing-results/${resultId}`),
  })
  return (
    <section className="grid gap-4">
      <BackLink to={paths.monthClose} />
      <PageTitle icon={Calculator} kind="rooms">
        {t.result.title}
      </PageTitle>
      <DetailState query={result}>{() => <Details key={resultId} result={result.data!} />}</DetailState>
    </section>
  )
}

function Details({ result }: { result: MonthResult }) {
  const client = useQueryClient()
  const students = useStudents([result.studentAccountId])
  const [reopening, setReopening] = useState(false)
  return (
    <>
      <dl className="grid grid-cols-2 gap-4 rounded-xl border border-border-strong bg-surface p-4 sm:grid-cols-4">
        <Field label={t.close.student} value={<StudentName id={result.studentAccountId} student={students.get(result.studentAccountId)} />} />
        <Field label={t.close.month} value={monthText(result.billingMonth)} />
        <Field label={t.close.state} value={t.resultState[result.state]} />
        <Field label={t.result.data} value={result.complete ? t.result.complete : t.incomplete} />
        <Field
          label={t.result.invoice}
          value={
            result.invoiceId ? (
              <Link to={paths.invoice(result.invoiceId)} className="inline-flex min-h-9 items-center font-medium underline">
                {t.result.open}
              </Link>
            ) : (
              t.result.none
            )
          }
        />
      </dl>
      {result.state !== 'PREVIEW' && (
        <button type="button" className={`justify-self-start ${primary}`} onClick={() => setReopening(true)}>
          {t.result.reopen}
        </button>
      )}
      <h2 className="text-base font-semibold">{t.result.history}</h2>
      <History resultId={result.id} />
      {reopening && (
        <ReopenDialog
          result={result}
          onDone={() => {
            void client.invalidateQueries({ queryKey: financeKeys.all })
            setReopening(false)
          }}
          onClose={() => setReopening(false)}
        />
      )}
    </>
  )
}

function History({ resultId }: { resultId: string }) {
  const [page, setPage] = useState(0)
  const list = useQuery({
    queryKey: [...financeKeys.all, 'resultHistory', resultId, page],
    queryFn: () => finance<Page<MonthResultRevision>>(`/billing-results/${resultId}/history`, { query: { page, size: 20 } }),
  })
  return (
    <PagedList query={list} page={page} onPage={setPage} empty={t.result.empty}>
      {(items) => (
        <Table head={[t.reading.revision, t.close.state, t.reading.recordedAt, t.result.source]}>
          {items.map((r) => (
            <tr key={r.id} className={rowClass}>
              <td className={`${cell} tabular-nums`}>{r.revision}</td>
              <td className={cell}>{t.resultState[r.state]}</td>
              <td className={cell}>{formatDateTime(r.recordedAt)}</td>
              <td className={`${cell} break-all`}>{r.sourceCorrectionId ?? '—'}</td>
            </tr>
          ))}
        </Table>
      )}
    </PagedList>
  )
}

function ReopenDialog({ result, onDone, onClose }: { result: MonthResult; onDone: () => void; onClose: () => void }) {
  const run = useRequestId()
  const source = useSource()
  const send = () => {
    const body = { expectedRevision: result.revision, ...source.body }
    return run(body, ({ requestId }) => post<unknown>(`/billing-results/${result.id}/reopen`, { requestId, ...body }))
  }
  return (
    <FinanceDialog
      title={t.result.reopenTitle}
      detail={<p>{t.result.reopenWarning}</p>}
      confirmLabel={t.result.reopen}
      check={source.check}
      send={send}
      refusals={{ [ErrorCode.CORRECTION_CONFLICT]: t.result.mismatch }}
      onDone={onDone}
      onClose={onClose}
    >
      {source.fields}
    </FinanceDialog>
  )
}
