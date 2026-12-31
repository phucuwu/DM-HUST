import { useState } from 'react'
import type { BillingBatch } from '../../api/types'
import { formatDateTime, formatVndText } from '../../shared/format'
import { finance as t } from '../../shared/messages'
import { Field } from '../../shared/ui/Field'
import { Pager, StatusBadge } from '../../shared/ui/fields'
import { cell, rowClass } from '../housing/helpers'
import { Table } from '../housing/shared'
import { LineToggle } from './ChargeLines'
import { monthText, reasonText } from './helpers'
import { StudentName } from './names'
import { useStudents } from './queries'

const PER_PAGE = 20
const tone = { PREVIEW: 'warning', NO_CHARGE: 'muted', ISSUED: 'success' } as const

export function BatchReview({ batch, refused }: { batch: BillingBatch; refused: boolean }) {
  const [page, setPage] = useState(0)
  // Incomplete cases first; the order of the server otherwise.
  const cases = [...batch.cases].sort((a, b) => Number(a.complete) - Number(b.complete))
  const shown = cases.slice(page * PER_PAGE, (page + 1) * PER_PAGE)
  const students = useStudents(shown.map((c) => c.studentAccountId))

  return (
    <div className="grid min-w-0 gap-3">
      <dl className="grid grid-cols-2 gap-4 rounded-xl border border-border-strong bg-surface p-4 sm:grid-cols-4">
        <Field label={t.close.month} value={monthText(batch.billingMonth)} />
        <Field label={t.close.preparedAt} value={formatDateTime(batch.preparedAt)} />
        {/* Both describe a batch that can still be issued. Its own issue makes it stale, and a refused
            issue found source changes that these two facts do not cover. */}
        {!refused && batch.cases.some((c) => c.state === 'PREVIEW') && (
          <>
            <Field label={t.close.ready} value={batch.ready ? t.yes : t.no} />
            <Field label={t.close.stale} value={batch.stale ? t.yes : t.no} />
          </>
        )}
      </dl>
      <div className="min-w-0">
        <Table head={[t.close.student, t.close.state, t.close.lines, t.close.total, t.close.reasons]}>
          {shown.map((c) => {
            const student = students.get(c.studentAccountId)
            return (
              <tr key={c.studentAccountId} className={`${rowClass} align-top`}>
                <td className={cell}>
                  <StudentName id={c.studentAccountId} student={student} />
                </td>
                <td className={cell}>
                  <StatusBadge tone={c.complete ? tone[c.state] : 'danger'}>{c.complete ? t.resultState[c.state] : t.incomplete}</StatusBadge>
                </td>
                <td className={cell}>
                  {c.lines.length === 0 ? '—' : c.lines.map((line) => <LineToggle key={line.id} line={line} who={student?.fullName ?? c.studentAccountId} />)}
                </td>
                <td className={`${cell} whitespace-nowrap tabular-nums`}>{c.totalVnd === null ? t.incomplete : formatVndText(c.totalVnd)}</td>
                <td className={cell}>
                  {c.reasons.map((r) => (
                    <p key={r}>{reasonText(r)}</p>
                  ))}
                </td>
              </tr>
            )
          })}
        </Table>
        <Pager page={page} totalPages={Math.ceil(cases.length / PER_PAGE)} onPage={setPage} />
      </div>
    </div>
  )
}
