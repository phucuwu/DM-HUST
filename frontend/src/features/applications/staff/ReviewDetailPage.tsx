import { useQueryClient } from '@tanstack/react-query'
import { ClipboardList } from 'lucide-react'
import { useCallback, useState } from 'react'
import { Link, useParams } from 'react-router'
import type { ApplicationReview, StaffApplication } from '../../../api/types'
import { formatDateTime } from '../../../shared/format'
import { appealStatusLabel, applications, applicationStatusLabel } from '../../../shared/messages'
import { Field } from '../../../shared/ui/Field'
import { StatusBadge } from '../../../shared/ui/fields'
import { Notice } from '../../../shared/ui/form'
import { PageTitle } from '../../../shared/ui/PageTitle'
import { paths } from '../../auth/permissions'
import { primary } from '../../housing/helpers'
import { BackLink, DetailState } from '../../housing/shared'
import { applicationKeys, useStaffApplication } from '../api'
import { appealTone, card, claimsText, statusTone, stayText } from '../helpers'
import { ApproveDialog, RejectDialog } from './DecisionDialog'

const t = applications.review
const grid = 'grid gap-x-4 gap-y-3 sm:grid-cols-2'

const canDecide = (a: StaffApplication) => a.status === 'SUBMITTED' || a.status === 'UNDER_REVIEW'

function ReviewItem({ review: r }: { review: ApplicationReview }) {
  return (
    <li className="border-t border-border-strong pt-4 first:border-0 first:pt-0">
      <div className="flex flex-wrap items-center gap-2 text-sm">
        <StatusBadge tone={statusTone[r.result]}>{applicationStatusLabel[r.result]}</StatusBadge>
        <span className="text-muted">
          {formatDateTime(r.decidedAt)} · {r.viaAppealId ? t.viaAppeal : r.decidedBy ? t.byStaff : t.automatic}
        </span>
      </div>
      <dl className={`mt-3 ${grid}`}>
        <Field label={t.revision} value={r.revision} />
        {/* A rejection comes with 0 points, which say nothing about the claims. */}
        {r.result === 'APPROVED' && r.score !== null && (
          <Field label={applications.mine.score} value={`${applications.mine.scoreOf(r.score)} (${applications.category.DISABILITY} ${r.disabilityPoint}, ${applications.category.FINANCIAL_HARDSHIP} ${r.hardshipPoint})`} />
        )}
        {r.reason && <Field label={applications.mine.reason} value={r.reason} />}
        {r.appealOpenUntil && <Field label={applications.mine.appealOpenUntil} value={formatDateTime(r.appealOpenUntil)} />}
      </dl>
    </li>
  )
}

// One application for the reviewer: content, decisions, revisions, appeal (AC-S2-F18-006-01 to 006-03).
export function ReviewDetailPage() {
  const { applicationId = '' } = useParams()
  const query = useStaffApplication(applicationId)
  const queryClient = useQueryClient()
  const [mode, setMode] = useState<'view' | 'approve' | 'reject'>('view')
  const [notice, setNotice] = useState<{ tone: 'success' | 'danger'; text: string } | null>(null)
  const close = useCallback(() => setMode('view'), [])

  const open = (next: typeof mode) => {
    setNotice(null)
    setMode(next)
  }

  const finish = (tone: 'success' | 'danger', text: string) => {
    setMode('view')
    setNotice({ tone, text })
    void queryClient.invalidateQueries({ queryKey: applicationKeys.review })
  }

  return (
    <section className="max-w-3xl">
      <BackLink to={paths.reviewList} />
      <DetailState query={query}>
        {() => {
          const a = query.data!
          return (
            <>
              <div className="mt-3 flex flex-wrap items-center gap-3">
                <PageTitle icon={ClipboardList} kind="students" className="tabular-nums">
                  {a.reference}
                </PageTitle>
                <StatusBadge tone={statusTone[a.status]}>{applicationStatusLabel[a.status]}</StatusBadge>
              </div>
              <div className="mt-5 grid gap-4">
                {notice && <Notice tone={notice.tone}>{notice.text}</Notice>}
                <section aria-labelledby="content-title" className={card}>
                  <h2 id="content-title" className="mb-4 font-medium">
                    {applications.mine.details}
                  </h2>
                  <dl className={grid}>
                    <div className="min-w-0">
                      <dt className="text-xs text-muted">{t.student}</dt>
                      <dd className="mt-0.5 break-words text-sm">
                        <Link to={paths.student(a.studentAccountId)} className="font-medium text-primary hover:underline">
                          {a.studentName}
                        </Link>{' '}
                        ({a.studentId})
                      </dd>
                    </div>
                    <Field label={applications.field.intake} value={a.intakeName} />
                    <Field label={applications.field.stay} value={stayText(a)} />
                    <Field label={applications.field.claims} value={claimsText(a)} />
                    <Field label={applications.field.preferences} value={a.preferences} />
                    <Field label={applications.field.submittedAt} value={formatDateTime(a.submittedAt)} />
                    {a.applicationTime !== a.submittedAt && <Field label={applications.field.editedAt} value={formatDateTime(a.applicationTime)} />}
                    {a.withdrawnAt && <Field label={applications.mine.withdrawnAt} value={formatDateTime(a.withdrawnAt)} />}
                    {a.withdrawalReason && <Field label={applications.mine.reason} value={a.withdrawalReason} />}
                  </dl>
                  {canDecide(a) && (
                    <div className="mt-5 flex flex-wrap gap-2">
                      <button type="button" className={primary} onClick={() => open('approve')}>
                        {t.approve}
                      </button>
                      <button type="button" className="h-10 rounded-xl bg-danger-bg px-4 text-sm font-medium text-danger hover:bg-danger-bg-hover" onClick={() => open('reject')}>
                        {t.reject}
                      </button>
                    </div>
                  )}
                </section>
                {a.appeal && (
                  <section aria-labelledby="appeal-title" className={card}>
                    <div className="mb-4 flex flex-wrap items-center justify-between gap-2">
                      <h2 id="appeal-title" className="font-medium">
                        {applications.mine.appeal}
                      </h2>
                      <StatusBadge tone={appealTone[a.appeal.status]}>{appealStatusLabel[a.appeal.status]}</StatusBadge>
                    </div>
                    <dl className={grid}>
                      <Field label={applications.mine.reason} value={a.appeal.reason} />
                      <Field label={applications.mine.filedAt} value={formatDateTime(a.appeal.filedAt)} />
                      {a.appeal.decisionNote && <Field label={applications.mine.note} value={a.appeal.decisionNote} />}
                      {a.appeal.decidedAt && <Field label={applications.mine.decidedAt} value={formatDateTime(a.appeal.decidedAt)} />}
                    </dl>
                  </section>
                )}
                <section aria-labelledby="reviews-title" className={card}>
                  <h2 id="reviews-title" className="mb-4 font-medium">
                    {t.reviews}
                  </h2>
                  {a.reviews.length === 0 ? (
                    <p className="text-sm text-muted">{t.noReviews}</p>
                  ) : (
                    <ol className="grid gap-4">
                      {a.reviews.map((r) => (
                        <ReviewItem key={r.id} review={r} />
                      ))}
                    </ol>
                  )}
                </section>
                <section aria-labelledby="revisions-title" className={card}>
                  <h2 id="revisions-title" className="mb-4 font-medium">
                    {t.revisions}
                  </h2>
                  <ol className="grid gap-4">
                    {a.revisions.map((r) => (
                      <li key={r.revision} className="border-t border-border-strong pt-4 text-sm first:border-0 first:pt-0">
                        <p className="text-muted">
                          {t.revision} {r.revision} · {formatDateTime(r.changedAt)}
                        </p>
                        <p className="mt-1 break-words">
                          {stayText(r)} · {applications.field.claims}: {claimsText(r)}
                          {r.preferences && ` · ${r.preferences}`}
                        </p>
                      </li>
                    ))}
                  </ol>
                </section>
              </div>
              {mode === 'approve' && <ApproveDialog application={a} onDone={() => finish('success', t.approved)} onRefused={(m) => finish('danger', m)} onClose={close} />}
              {mode === 'reject' && <RejectDialog application={a} onDone={() => finish('success', t.rejected)} onRefused={(m) => finish('danger', m)} onClose={close} />}
            </>
          )
        }}
      </DetailState>
    </section>
  )
}
