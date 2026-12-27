import { useQueryClient } from '@tanstack/react-query'
import { FileText } from 'lucide-react'
import { useCallback, useState } from 'react'
import { useLocation, useParams } from 'react-router'
import { isApiError } from '../../api/errors'
import type { OwnApplication } from '../../api/types'
import { formatDateTime } from '../../shared/format'
import { appealStatusLabel, applications, applicationStatusLabel, messageFor, pages } from '../../shared/messages'
import { Field } from '../../shared/ui/Field'
import { StatusBadge } from '../../shared/ui/fields'
import { Notice } from '../../shared/ui/form'
import { PageTitle } from '../../shared/ui/PageTitle'
import { paths } from '../auth/permissions'
import { BackLink, DetailState } from '../housing/shared'
import { button, primary } from '../housing/helpers'
import { applicationKeys, editApplication, useMyApplication } from './api'
import { AppealDialog } from './forms/AppealDialog'
import { ApplicationForm } from './forms/ApplicationForm'
import { WithdrawDialog } from './forms/WithdrawDialog'
import { appealTone, canAppeal, canChange, card, claimsText, isStale, statusTone, stayText } from './helpers'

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
  const queryClient = useQueryClient()
  const [mode, setMode] = useState<'view' | 'edit' | 'withdraw' | 'appeal'>('view')
  const [notice, setNotice] = useState<{ tone: 'success' | 'danger'; text: string } | null>(submitted ? { tone: 'success', text: t.submitted } : null)
  const close = useCallback(() => setMode('view'), [])

  const open = (next: typeof mode) => {
    setNotice(null)
    setMode(next)
  }

  // Back to the page with the current record, after a command or a refusal (FR-002).
  const finish = (tone: 'success' | 'danger', text: string) => {
    setMode('view')
    setNotice({ tone, text })
    void queryClient.invalidateQueries({ queryKey: applicationKeys.mine })
  }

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
                {notice && <Notice tone={notice.tone}>{notice.text}</Notice>}
                <Result application={a} />
                {a.appeal && <Appeal appeal={a.appeal} />}
                {mode !== 'edit' && (canChange(a) || canAppeal(a)) && (
                  <div className="flex flex-wrap gap-2">
                    {canChange(a) && (
                      <>
                        <button type="button" className={button} onClick={() => open('edit')}>
                          {t.edit}
                        </button>
                        <button type="button" className="h-10 rounded-xl bg-danger-bg px-4 text-sm font-medium text-danger hover:bg-danger-bg-hover" onClick={() => open('withdraw')}>
                          {t.withdraw}
                        </button>
                      </>
                    )}
                    {canAppeal(a) && (
                      <button type="button" className={primary} onClick={() => open('appeal')}>
                        {t.fileAppeal}
                      </button>
                    )}
                  </div>
                )}
                {mode === 'withdraw' && (
                  <WithdrawDialog application={a} onDone={() => finish('success', t.withdrawn)} onRefused={(m) => finish('danger', m)} onClose={close} />
                )}
                {mode === 'appeal' && (
                  <AppealDialog application={a} onDone={() => finish('success', t.appealed)} onRefused={(m) => finish('danger', m)} onClose={close} />
                )}
                {mode === 'edit' ? (
                  <section aria-labelledby="edit-title" className={card}>
                    <h2 id="edit-title" className="font-medium">
                      {t.editTitle}
                    </h2>
                    <p className="mb-4 mt-1 text-sm text-muted">{t.editNote}</p>
                    <ApplicationForm
                      initial={a}
                      submitLabel={t.save}
                      busyLabel={t.saving}
                      askDeclaration={false}
                      send={async (input) => {
                        try {
                          await editApplication(a.id, { ...input, revision: a.revision })
                          finish('success', t.edited)
                        } catch (cause) {
                          if (!isStale(cause)) throw cause
                          finish('danger', messageFor(isApiError(cause) ? cause.code : ''))
                        }
                      }}
                    />
                    <button type="button" className={`${button} mt-3`} onClick={close}>
                      {pages.common.cancel}
                    </button>
                  </section>
                ) : (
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
                )}
              </div>
            </>
          )
        }}
      </DetailState>
    </section>
  )
}
