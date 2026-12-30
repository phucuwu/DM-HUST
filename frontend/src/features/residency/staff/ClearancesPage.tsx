import { useQueryClient } from '@tanstack/react-query'
import { BadgeCheck } from 'lucide-react'
import { useCallback, useState } from 'react'
import { useSearchParams } from 'react-router'
import type { ClearanceReviewItem, ClearanceStatus } from '../../../api/types'
import { formatDateTime } from '../../../shared/format'
import { residency, text } from '../../../shared/messages'
import { StatusBadge } from '../../../shared/ui/fields'
import { Notice } from '../../../shared/ui/form'
import { PageTitle } from '../../../shared/ui/PageTitle'
import { FilterTabs } from '../../applications/staff/FilterTabs'
import { paths } from '../../auth/permissions'
import { button, cell, rowClass } from '../../housing/helpers'
import { Table } from '../../housing/shared'
import { residencyKeys, resolveReviewItem, useClearances, useReviewItems } from '../api'
import { CommandDialog } from '../CommandDialog'
import { Feedback, type FeedbackState } from '../Feedback'
import { blockingText, clearanceTone, roomText, usePageParam } from '../helpers'
import { PagedList } from '../PagedList'
import { Student } from './Labels'

const t = residency.clearances
const f = residency.field

// Items raised after a clearance became final (AC-S2-F24-010-03, 010-04).
function ReviewItems() {
  const [page, setPage] = useState(0)
  const list = useReviewItems(page)
  const queryClient = useQueryClient()
  const [chosen, setChosen] = useState<ClearanceReviewItem | null>(null)
  const [feedback, setFeedback] = useState<FeedbackState>(null)
  const close = useCallback(() => setChosen(null), [])
  const finish = (state: FeedbackState) => {
    setChosen(null)
    setFeedback(state)
    void queryClient.invalidateQueries({ queryKey: residencyKeys.staff })
  }
  return (
    <section aria-labelledby="review-title" className="grid min-w-0 gap-3">
      <div>
        <h2 id="review-title" className="font-medium">
          {t.reviewTitle}
        </h2>
        <p className="text-sm text-muted">{t.reviewHint}</p>
      </div>
      <Feedback state={feedback} staff />
      <PagedList query={list} page={page} onPage={setPage} empty={t.reviewEmpty}>
        {(items) => (
          <Table head={[f.student, f.room, t.raisedAt, t.blocking, '']}>
            {items.map((i) => (
              <tr key={i.id} className={rowClass}>
                <td className={cell}>
                  <Student student={i.student} />
                </td>
                <td className={cell}>{roomText(i.room)}</td>
                <td className={cell}>{formatDateTime(i.raisedAt)}</td>
                <td className={cell}>{blockingText(i.blockingCategories)}</td>
                <td className={cell}>
                  <button
                    type="button"
                    className={`${button} whitespace-nowrap`}
                    onClick={() => {
                      setFeedback(null)
                      setChosen(i)
                    }}
                  >
                    {t.resolve}
                  </button>
                </td>
              </tr>
            ))}
          </Table>
        )}
      </PagedList>
      {chosen && (
        <CommandDialog
          title={t.resolveTitle}
          detail={<p>{t.resolveDetail}</p>}
          reason={{ label: t.note1000, optional: true }}
          confirmLabel={t.resolve}
          send={(note) => resolveReviewItem(chosen.id, note)}
          onDone={() => finish({ text: t.resolved })}
          onRefused={(code) => finish({ refused: code })}
          onClose={close}
        />
      )}
    </section>
  )
}

// Clearances after departure; no amount and no way to finalize by hand (AC-S2-F24-010-01, 010-02).
export function ClearancesPage() {
  const [params, setParams] = useSearchParams()
  const [page, setPage] = usePageParam()
  const asked = params.get('status') ?? 'PENDING'
  const status = (asked in residency.clearanceStatus ? asked : 'ALL') as ClearanceStatus | 'ALL'
  const list = useClearances(status === 'ALL' ? undefined : status, page)
  return (
    <section>
      <PageTitle icon={BadgeCheck} kind="students">
        {residency.nav.clearances}
      </PageTitle>
      <div className="mt-5 grid gap-6">
        <div className="grid min-w-0 gap-4">
          <Notice tone="info">{t.note}</Notice>
          <div className="rounded-xl border border-border-strong bg-surface p-4">
            <FilterTabs label={f.status} options={{ ...residency.clearanceStatus, ALL: residency.all }} value={status} onChange={(s) => setParams({ status: s })} />
          </div>
          <PagedList query={list} page={page} onPage={setPage} empty={t.empty}>
            {(items) => (
              <Table head={[f.student, f.room, t.openedAt, t.blocking, t.referenceTime, f.status]}>
                {items.map((c) => (
                  <tr key={c.id} className={rowClass}>
                    <td className={cell}>
                      <Student student={c.student} to={paths.student(c.student.accountId)} />
                    </td>
                    <td className={cell}>{roomText(c.room)}</td>
                    <td className={cell}>{formatDateTime(c.openedAt)}</td>
                    <td className={cell}>{blockingText(c.blockingCategories)}</td>
                    <td className={cell}>{c.referenceTime ? formatDateTime(c.referenceTime) : text.emptyValue}</td>
                    <td className={cell}>
                      <StatusBadge tone={clearanceTone[c.status]}>{residency.clearanceStatus[c.status]}</StatusBadge>
                    </td>
                  </tr>
                ))}
              </Table>
            )}
          </PagedList>
        </div>
        <ReviewItems />
      </div>
    </section>
  )
}
