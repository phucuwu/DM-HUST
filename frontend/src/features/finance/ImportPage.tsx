import { useQuery, useQueryClient } from '@tanstack/react-query'
import { ListChecks } from 'lucide-react'
import { useState } from 'react'
import { useNavigate, useParams } from 'react-router'
import type { ImportRow, MeterImport, Page } from '../../api/types'
import { finance as t } from '../../shared/messages'
import { Field } from '../../shared/ui/Field'
import { StatusBadge } from '../../shared/ui/fields'
import { Notice } from '../../shared/ui/form'
import { PageTitle } from '../../shared/ui/PageTitle'
import { paths } from '../auth/permissions'
import { cell, primary, rowClass } from '../housing/helpers'
import { BackLink, DetailState, Table } from '../housing/shared'
import { usePageParam } from '../residency/helpers'
import { PagedList } from '../residency/PagedList'
import { finance, financeKeys, post } from './api'
import { evidenceProblem, useEvidence } from './evidence'
import { FileField } from './FileField'
import { FinanceDialog } from './FinanceDialog'
import { useRequestId } from './useRequestId'
import { useSubmit } from './useSubmit'

const tone = { VALID: 'success', DUPLICATE: 'muted', EXCEPTION: 'danger' } as const

export function ImportPage() {
  const { importId = '' } = useParams()
  const report = useQuery({ queryKey: [...financeKeys.all, 'import', importId], queryFn: () => finance<MeterImport>(`/meter-imports/${importId}`) })
  return (
    <section className="grid gap-4">
      <BackLink to={paths.readings} />
      <PageTitle icon={ListChecks} kind="rooms">
        {t.report.title}
      </PageTitle>
      <DetailState query={report}>{() => <Report key={importId} report={report.data!} />}</DetailState>
    </section>
  )
}

function Report({ report }: { report: MeterImport }) {
  const client = useQueryClient()
  const run = useRequestId()
  const [page, setPage] = usePageParam()
  const [accepting, setAccepting] = useState(false)
  const rows = useQuery({
    queryKey: [...financeKeys.all, 'importRows', report.id, page],
    queryFn: () => finance<Page<ImportRow>>(`/meter-imports/${report.id}/rows`, { query: { page, size: 20 } }),
  })
  const reason = (code: string) => (t.report.reason as Record<string, string>)[code] ?? code

  const accept = () => {
    const body = { expectedRevision: report.revision }
    return run(body, ({ requestId }) => post<MeterImport>(`/meter-imports/${report.id}/accept`, { requestId, ...body }))
  }

  return (
    <>
      <dl className="grid grid-cols-2 gap-4 rounded-xl border border-border-strong bg-surface p-4 sm:grid-cols-4">
        <Field label={t.report.total} value={String(report.totalRows)} />
        <Field label={t.report.status.VALID} value={String(report.validRows)} />
        <Field label={t.report.status.DUPLICATE} value={String(report.duplicateRows)} />
        <Field label={t.report.status.EXCEPTION} value={String(report.exceptionRows)} />
      </dl>
      {report.accepted && <Notice tone="success">{t.report.accepted}</Notice>}
      {!report.accepted && report.exceptionRows === 0 && (
        <button type="button" className={`justify-self-start ${primary}`} onClick={() => setAccepting(true)}>
          {t.report.accept}
        </button>
      )}
      {report.exceptionRows > 0 && <Resubmit importId={report.id} />}
      <PagedList query={rows} page={page} onPage={setPage} empty={t.report.noRows}>
        {(items) => (
          <Table head={[t.report.row, t.report.state, t.report.why]}>
            {/* The API counts data rows from zero, without the header. */}
            {items.map((r) => (
              <tr key={r.row} className={rowClass}>
                <td className={`${cell} tabular-nums`}>{r.row + 1}</td>
                <td className={cell}>
                  <StatusBadge tone={tone[r.status]}>{t.report.status[r.status]}</StatusBadge>
                </td>
                <td className={cell}>{r.reason ? reason(r.reason) : '—'}</td>
              </tr>
            ))}
          </Table>
        )}
      </PagedList>
      {accepting && (
        <FinanceDialog
          title={t.report.acceptTitle}
          detail={<p>{t.report.acceptDetail}</p>}
          confirmLabel={t.report.accept}
          send={accept}
          onDone={() => {
            void client.invalidateQueries({ queryKey: financeKeys.all })
            setAccepting(false)
          }}
          onClose={() => setAccepting(false)}
        />
      )}
    </>
  )
}

function Resubmit({ importId }: { importId: string }) {
  const navigate = useNavigate()
  const upload = useEvidence()
  const run = useRequestId()
  const sending = useSubmit()
  const [file, setFile] = useState<File | null>(null)
  const [problem, setProblem] = useState<string | null>(null)

  const send = () => {
    const found = evidenceProblem(file, 'csv')
    setProblem(found)
    if (found) return
    void sending.submit(async () => {
      const evidence = await upload('READING_SOURCE', file!)
      const body = { sourceReference: evidence.id, parentImportId: importId }
      const next = await run(body, ({ requestId }) => post<MeterImport>(`/meter-imports/${importId}/resubmissions`, { requestId, ...body }))
      void navigate(paths.meterImport(next.id))
    })
  }

  return (
    <div className="grid min-w-0 gap-3 rounded-xl border border-border-strong bg-surface p-4">
      {sending.message && <Notice tone="danger">{sending.message}</Notice>}
      <p className="text-sm text-muted">{t.report.fix}</p>
      <FileField
        label={t.reading.csv}
        accept=".csv"
        file={file}
        error={problem}
        onFile={(chosen) => {
          setFile(chosen)
          setProblem(evidenceProblem(chosen, 'csv'))
          sending.reset()
        }}
      />
      <button type="button" className={`justify-self-start ${primary}`} disabled={sending.busy} onClick={send}>
        {sending.retry ? t.retry : t.report.resubmit}
      </button>
    </div>
  )
}
