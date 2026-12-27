import { FileText } from 'lucide-react'
import { useLocation, useParams } from 'react-router'
import type { OwnApplication } from '../../api/types'
import { formatDateTime } from '../../shared/format'
import { appealStatusLabel, applications, applicationStatusLabel } from '../../shared/messages'
import { Field } from '../../shared/ui/Field'
import { StatusBadge } from '../../shared/ui/fields'
import { Notice } from '../../shared/ui/form'
import { PageTitle } from '../../shared/ui/PageTitle'
import { paths } from '../auth/permissions'
import { BackLink, DetailState } from '../housing/shared'
import { useMyApplication } from './api'
import { appealTone, card, claimsText, statusTone, stayText } from './helpers'

const t = applications.mine
const grid = 'mt-4 grid gap-x-4 gap-y-3 sm:grid-cols-2'

// The result first (wireframe option B), then what was sent (AC-S2-F18-002-02, 002-03).
function Result({ application: a }: { application: OwnApplication }) {
  const d = a.decision
  const current = d !== null && d.result === a.status
  return (
    <section aria-labelledby="result-title" className={card}>
      <StatusBadge tone={statusTone[a.status]}>{applicationStatusLabel[a.status]}</StatusBadge>
      <h2 id="result-title" className="mt-3 text-lg font-semibold">
        {a.allocated ? t.allocated : t.headline[a.status]}
      </h2>
      {a.queuePosition !== null && (
        <p className="mt-2 text-sm">
          {t.position}: <span className="font-semibold tabular-nums">{a.queuePosition}</span>
          {a.positionMayChange && <span className="text-muted"> · {t.positionNote}</span>}
        </p>
      )}
      {a.status === 'WITHDRAWN' && (
        <dl className={grid}>
          {a.withdrawnAt && <Field label={t.withdrawnAt} value={formatDateTime(a.withdrawnAt)} />}
          {a.withdrawalReason && <Field label={t.reason} value={a.withdrawalReason} />}
        </dl>
      )}
      {d && (
        <>
          {!current && <h3 className="mt-5 text-sm font-medium text-muted">{t.lastDecision}</h3>}
          <dl className={grid}>
            {!current && <Field label={t.result} value={applicationStatusLabel[d.result]} />}
            {d.result === 'REJECTED' && (
              <div className="sm:col-span-2">
                <Field label={t.reason} value={d.reason} />
              </div>
            )}
            {d.score !== null && <Field label={t.score} value={t.scoreOf(d.score)} />}
            <Field label={t.decidedAt} value={formatDateTime(d.decidedAt)} />
            {current && d.appealOpenUntil && <Field label={t.appealOpenUntil} value={formatDateTime(d.appealOpenUntil)} />}
          </dl>
        </>
      )}
    </section>
  )
}

function Appeal({ appeal }: { appeal: NonNullable<OwnApplication['appeal']> }) {
  return (
    <section aria-labelledby="appeal-title" className={card}>
      <div className="flex flex-wrap items-center justify-between gap-2">
        <h2 id="appeal-title" className="font-medium">
          {t.appeal}
        </h2>
        <StatusBadge tone={appealTone[appeal.status]}>{appealStatusLabel[appeal.status]}</StatusBadge>
      </div>
      <dl className={grid}>
        <Field label={t.filedAt} value={formatDateTime(appeal.filedAt)} />
        {appeal.decidedAt && <Field label={t.decidedAt} value={formatDateTime(appeal.decidedAt)} />}
        {appeal.decisionNote && (
          <div className="sm:col-span-2">
            <Field label={t.note} value={appeal.decisionNote} />
          </div>
        )}
      </dl>
    </section>
  )
}

export function MyApplicationPage() {
  const { applicationId = '' } = useParams()
  const query = useMyApplication(applicationId)
  const submitted = (useLocation().state as { submitted?: boolean } | null)?.submitted ?? false

  return (
    <section className="max-w-3xl">
      <BackLink to={paths.myApplications} />
      <DetailState query={query}>
        {() => {
          const a = query.data!
          return (
            <>
              <div className="mt-3">
                <PageTitle icon={FileText} kind="students" className="tabular-nums">
                  {a.reference}
                </PageTitle>
              </div>
              <div className="mt-5 grid gap-4">
                {submitted && <Notice tone="success">{t.submitted}</Notice>}
                <Result application={a} />
                {a.appeal && <Appeal appeal={a.appeal} />}
                <section aria-labelledby="details-title" className={card}>
                  <h2 id="details-title" className="font-medium">
                    {t.details}
                  </h2>
                  <dl className={grid}>
                    <Field label={applications.field.intake} value={a.intakeName} />
                    <Field label={applications.field.stay} value={stayText(a)} />
                    <Field label={applications.field.claims} value={claimsText(a)} />
                    <Field label={applications.field.preferences} value={a.preferences} />
                    <Field label={applications.field.submittedAt} value={formatDateTime(a.submittedAt)} />
                    {a.applicationTime !== a.submittedAt && <Field label={applications.field.editedAt} value={formatDateTime(a.applicationTime)} />}
                  </dl>
                </section>
              </div>
            </>
          )
        }}
      </DetailState>
    </section>
  )
}
