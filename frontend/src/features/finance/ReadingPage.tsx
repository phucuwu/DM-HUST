import { useQuery, useQueryClient } from '@tanstack/react-query'
import { ListChecks } from 'lucide-react'
import { useState } from 'react'
import { useParams } from 'react-router'
import type { Page, Reading } from '../../api/types'
import { formatDateTime } from '../../shared/format'
import { finance as t } from '../../shared/messages'
import { Field } from '../../shared/ui/Field'
import { PageTitle } from '../../shared/ui/PageTitle'
import { paths } from '../auth/permissions'
import { cell, primary, rowClass } from '../housing/helpers'
import { BackLink, DetailState, Table } from '../housing/shared'
import { finance, financeKeys } from './api'
import { CorrectionDialog } from './CorrectionDialog'
import { useAllMeters } from './queries'

export function ReadingPage() {
  const { readingId = '' } = useParams()
  const history = useQuery({
    queryKey: [...financeKeys.all, 'readingHistory', readingId],
    queryFn: () => finance<Page<Reading>>(`/readings/${readingId}/history`, { query: { page: 0, size: 100 } }),
  })
  return (
    <section className="grid gap-4">
      <BackLink to={paths.readings} />
      <PageTitle icon={ListChecks} kind="rooms">
        {t.reading.history}
      </PageTitle>
      <DetailState query={history}>{() => <History key={readingId} items={history.data!.items} />}</DetailState>
    </section>
  )
}

function History({ items }: { items: Reading[] }) {
  const client = useQueryClient()
  const meters = useAllMeters()
  const [correcting, setCorrecting] = useState(false)
  // Newest revision first; revisions are integers sent as strings.
  const revisions = [...items].sort((a, b) => (BigInt(a.revision) < BigInt(b.revision) ? 1 : -1))
  const current = revisions[0]

  return (
    <>
      <dl className="grid grid-cols-2 gap-4 rounded-xl border border-border-strong bg-surface p-4 sm:grid-cols-4">
        <Field label={t.reading.meter} value={meters.data?.find((m) => m.id === current.meterId)?.identifier ?? current.meterId} />
        <Field label={t.reading.time} value={formatDateTime(current.observedAt)} />
        <Field label={t.reading.value} value={`${current.registerValue} ${current.unit}`} />
        <Field label={t.reading.revision} value={current.revision} />
      </dl>
      <button type="button" className={`justify-self-start ${primary}`} onClick={() => setCorrecting(true)}>
        {t.correct.action}
      </button>
      <div className="min-w-0">
        <Table head={[t.reading.revision, t.reading.value, t.reading.time, t.reading.recordedAt, t.correct.reason, t.result.source]}>
          {revisions.map((r) => (
            <tr key={r.id} className={rowClass}>
              <td className={`${cell} tabular-nums`}>{r.revision}</td>
              <td className={`${cell} tabular-nums`}>
                {r.registerValue} {r.unit}
              </td>
              <td className={cell}>{formatDateTime(r.observedAt)}</td>
              <td className={cell}>{formatDateTime(r.recordedAt)}</td>
              <td className={cell}>{r.reason ?? '—'}</td>
              <td className={`${cell} break-all`}>{r.sourceCorrectionId ?? '—'}</td>
            </tr>
          ))}
        </Table>
      </div>
      {correcting && (
        <CorrectionDialog
          current={current}
          onDone={() => {
            void client.invalidateQueries({ queryKey: financeKeys.all })
            setCorrecting(false)
          }}
          onClose={() => setCorrecting(false)}
        />
      )}
    </>
  )
}
