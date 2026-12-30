import { useQueryClient } from '@tanstack/react-query'
import { LogIn } from 'lucide-react'
import { useCallback, useState, type ReactNode } from 'react'
import { Link, Navigate, useLocation, useNavigate, useParams } from 'react-router'
import { ErrorCode, isApiError } from '../../../api/errors'
import type { RoomAssignment, StaffCancellationRequest } from '../../../api/types'
import { formatDate, formatDateTime } from '../../../shared/format'
import { residency } from '../../../shared/messages'
import { Field } from '../../../shared/ui/Field'
import { StatusBadge } from '../../../shared/ui/fields'
import { Notice } from '../../../shared/ui/form'
import { PageTitle } from '../../../shared/ui/PageTitle'
import { card } from '../../applications/helpers'
import { paths } from '../../auth/permissions'
import { button, primary } from '../../housing/helpers'
import { BackLink, DetailState } from '../../housing/shared'
import { residencyKeys, useAssignment } from '../api'
import { Feedback, type FeedbackState } from '../Feedback'
import { requestTone, roomText, stayDates } from '../helpers'
import { CancelDialog } from './CancelDialog'
import { CheckInDialog } from './CheckInDialog'
import { CheckoutDialog } from './CheckoutDialog'
import { CorrectionDialog } from './CorrectionDialog'
import { EventHistory, type EventAction } from './EventHistory'
import { AssignmentStatusBadge, linkClass } from './Labels'
import { TransferDialog } from './TransferDialog'

const t = residency.detail
const f = residency.field
const grid = 'grid gap-x-4 gap-y-3 sm:grid-cols-2'
const when = (time: string | null) => time && formatDateTime(time)

function Card({ id, title, children }: { id: string; title: string; children: ReactNode }) {
  return (
    <section aria-labelledby={id} className={card}>
      <h2 id={id} className="mb-4 font-medium">
        {title}
      </h2>
      {children}
    </section>
  )
}

function Facts({ assignment: a }: { assignment: RoomAssignment }) {
  return (
    <dl className={grid}>
      <Field
        label={f.student}
        value={
          <>
            <Link to={paths.student(a.student.accountId)} className={linkClass}>
              {a.student.fullName ?? residency.unknown}
            </Link>{' '}
            ({a.student.studentId ?? residency.unknown})
          </>
        }
      />
      <Field label={f.room} value={roomText(a.room)} />
      <Field label={f.stay} value={stayDates(a)} />
      <Field label={f.reserved} value={residency.dates(formatDate(a.reservedFrom), a.reservedUntil ? formatDate(a.reservedUntil) : residency.noEndDate)} />
      <Field label={f.createdAt} value={formatDateTime(a.createdAt)} />
      {a.checkedInAt && <Field label={f.checkedInAt} value={when(a.checkedInAt)} />}
      {a.checkedOutAt && <Field label={f.checkedOutAt} value={when(a.checkedOutAt)} />}
      {a.cancelledAt && <Field label={f.cancelledAt} value={when(a.cancelledAt)} />}
      {a.endReason && <Field label={f.endReason} value={residency.endReason[a.endReason]} />}
      {a.cancellationKind && <Field label={f.cancellationKind} value={residency.cancellationKind[a.cancellationKind]} />}
      {a.applicationId && (
        <Field
          label={f.application}
          value={
            <Link to={paths.reviewApplication(a.applicationId)} className={linkClass}>
              {t.open}
            </Link>
          }
        />
      )}
      {a.previousAssignmentId && (
        <Field
          label={f.previous}
          value={
            <Link to={paths.assignment(a.previousAssignmentId)} className={linkClass}>
              {t.open}
            </Link>
          }
        />
      )}
    </dl>
  )
}

function Request({ request: r }: { request: StaffCancellationRequest }) {
  return (
    <li className="border-t border-border-strong pt-4 first:border-0 first:pt-0">
      <StatusBadge tone={requestTone[r.status]}>{residency.requestStatus[r.status]}</StatusBadge>
      <dl className={`mt-3 ${grid}`}>
        <Field label={f.reason} value={r.reason} />
        <Field label={f.submittedAt} value={formatDateTime(r.submittedAt)} />
        {r.withdrawnAt && <Field label={f.withdrawnAt} value={when(r.withdrawnAt)} />}
        {r.decidedAt && <Field label={f.decidedAt} value={when(r.decidedAt)} />}
        {r.decisionReason && <Field label={f.decisionReason} value={r.decisionReason} />}
      </dl>
    </li>
  )
}

type Mode = 'check-in' | 'checkout' | 'cancel' | 'transfer' | EventAction | null

// Status and next actions first, then the facts and the history (AC-S2-F24-004-02, 004-03).
export function AssignmentPage() {
  const { assignmentId = '' } = useParams()
  return <Assignment key={assignmentId} id={assignmentId} />
}

function Assignment({ id }: { id: string }) {
  const query = useAssignment(id)
  const queryClient = useQueryClient()
  const navigate = useNavigate()
  const given = (useLocation().state as { feedback?: FeedbackState } | null)?.feedback ?? null
  const [mode, setMode] = useState<Mode>(null)
  const [feedback, setFeedback] = useState<FeedbackState>(given)
  const close = useCallback(() => setMode(null), [])

  const open = (next: Mode) => {
    setFeedback(null)
    setMode(next)
  }
  const reload = () => queryClient.invalidateQueries({ queryKey: residencyKeys.staff })
  const finish = (state: FeedbackState) => {
    setMode(null)
    setFeedback(state)
    void reload()
  }
  const refused = (code: string) => finish({ refused: code })

  // A command found the record gone: say so on the list.
  const gone = query.isError && isApiError(query.error) && query.error.status === 404
  if (gone && feedback && 'refused' in feedback && feedback.refused === ErrorCode.NOT_FOUND) return <Navigate to={paths.assignments} replace state={{ feedback }} />

  return (
    <section className="max-w-3xl">
      <BackLink to={paths.assignments} />
      <DetailState query={query}>
        {() => {
          const { assignment: a, events, cancellationRequests } = query.data!
          const pending = cancellationRequests.some((r) => r.status === 'PENDING')
          const dialog = { assignment: a, onRefused: refused, onClose: close }
          return (
            <>
              <div className="mt-3 flex flex-wrap items-center gap-3">
                <PageTitle icon={LogIn} kind="students">
                  {a.student.fullName ?? residency.unknown}
                </PageTitle>
                <AssignmentStatusBadge status={a.status} />
              </div>
              <div className="mt-5 grid gap-4">
                <Feedback state={feedback} staff />
                {a.status === 'ALLOCATED' && pending && (
                  <Notice tone="warning">
                    {t.pendingCancellation}
                    <Link to={paths.cancellationRequests} className="mt-1 block font-medium underline">
                      {residency.seeRequest}
                    </Link>
                  </Notice>
                )}
                {a.status === 'ALLOCATED' && (
                  <div className="flex flex-wrap gap-2">
                    <button type="button" className={primary} onClick={() => open('check-in')}>
                      {residency.checkIn.action}
                    </button>
                    {!pending && (
                      <button type="button" className={button} onClick={() => open('cancel')}>
                        {residency.cancel.action}
                      </button>
                    )}
                  </div>
                )}
                {a.status === 'CHECKED_IN' && (
                  <div className="flex flex-wrap gap-2">
                    <button type="button" className={primary} onClick={() => open('checkout')}>
                      {residency.checkout.action}
                    </button>
                    <button type="button" className={button} onClick={() => open('transfer')}>
                      {residency.transfer.action}
                    </button>
                  </div>
                )}
                <Card id="facts-title" title={t.facts}>
                  <Facts assignment={a} />
                </Card>
                {cancellationRequests.length > 0 && (
                  <Card id="requests-title" title={t.requests}>
                    <ol className="grid gap-4">
                      {cancellationRequests.map((r) => (
                        <Request key={r.id} request={r} />
                      ))}
                    </ol>
                  </Card>
                )}
                {a.skips.length > 0 && (
                  <Card id="skips-title" title={t.skipped}>
                    <ul className="grid gap-2 text-sm">
                      {a.skips.map((s) => (
                        <li key={s.applicationId}>
                          <Link to={paths.reviewApplication(s.applicationId)} className={linkClass}>
                            {t.position(s.queuePosition)}
                          </Link>
                          : {residency.skip[s.reasonCode]}
                        </li>
                      ))}
                    </ul>
                  </Card>
                )}
                <Card id="history-title" title={t.history}>
                  <EventHistory events={events} onAction={open} />
                </Card>
              </div>
              {mode === 'check-in' && <CheckInDialog {...dialog} onDone={(r) => finish({ text: r.alreadyCompleted ? residency.checkIn.already : residency.checkIn.done })} />}
              {mode === 'checkout' && (
                <CheckoutDialog {...dialog} onDone={() => finish({ text: residency.checkout.done, link: { to: paths.clearances, label: residency.checkout.seeClearance } })} />
              )}
              {mode === 'cancel' && <CancelDialog {...dialog} onDone={() => finish({ text: residency.cancel.done })} />}
              {mode === 'transfer' && (
                <TransferDialog
                  {...dialog}
                  onDone={({ created }) => {
                    void reload()
                    void navigate(paths.assignment(created.id), { state: { feedback: { text: residency.transfer.done } } })
                  }}
                />
              )}
              {mode && typeof mode === 'object' && (
                <CorrectionDialog {...mode} onDone={() => finish({ text: mode.kind === 'correct' ? residency.correction.corrected : residency.correction.reversed })} onRefused={refused} onClose={close} />
              )}
            </>
          )
        }}
      </DetailState>
    </section>
  )
}
