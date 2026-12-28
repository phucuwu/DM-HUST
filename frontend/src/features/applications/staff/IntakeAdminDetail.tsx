import { useQueryClient } from '@tanstack/react-query'
import { CalendarCog } from 'lucide-react'
import { useCallback, useState } from 'react'
import { useParams } from 'react-router'
import { ErrorCode } from '../../../api/errors'
import type { Intake } from '../../../api/types'
import { formatDate, formatDateTime } from '../../../shared/format'
import { applications, intakeStatusLabel, pages } from '../../../shared/messages'
import { ConfirmDialog } from '../../../shared/ui/Dialog'
import { Field } from '../../../shared/ui/Field'
import { StatusBadge } from '../../../shared/ui/fields'
import { Notice } from '../../../shared/ui/form'
import { PageTitle } from '../../../shared/ui/PageTitle'
import { paths } from '../../auth/permissions'
import { button, primary } from '../../housing/helpers'
import { BackLink, DetailState } from '../../housing/shared'
import { applicationKeys, cancelIntake, editIntake, publishIntake, useIntake } from '../api'
import { card, commandError, intakeTone } from '../helpers'
import { IntakeForm } from './IntakeForm'

const t = applications.intakeAdmin

const canCancel = (i: Intake) => i.status === 'PUBLISHED' && Date.now() < Date.parse(i.opensAt!)

// One intake: edit and publish a draft, cancel before it opens (AC-S2-F18-005-01 to 005-03).
export function IntakeAdminDetail() {
  const { intakeId = '' } = useParams()
  const query = useIntake(intakeId)
  const queryClient = useQueryClient()
  const [mode, setMode] = useState<'view' | 'edit' | 'publish' | 'cancel'>('view')
  const [busy, setBusy] = useState(false)
  const [notice, setNotice] = useState<{ tone: 'success' | 'danger'; text: string } | null>(null)
  const close = useCallback(() => setMode('view'), [])

  const open = (next: typeof mode) => {
    setNotice(null)
    setMode(next)
  }

  const finish = (tone: 'success' | 'danger', text: string) => {
    setMode('view')
    setNotice({ tone, text })
    void queryClient.invalidateQueries({ queryKey: applicationKeys.staffIntakes })
  }

  const run = async (command: typeof publishIntake, done: string) => {
    if (busy) return
    setBusy(true)
    try {
      await command(query.data!.id, query.data!.version)
      finish('success', done)
    } catch (cause) {
      finish('danger', commandError(cause).notice ?? pages.common.checkInput)
    } finally {
      setBusy(false)
    }
  }

  return (
    <section className="max-w-3xl">
      <BackLink to={paths.intakeAdmin} />
      <DetailState query={query}>
        {() => {
          const i = query.data!
          const time = (iso: string | null) => (iso ? formatDateTime(iso) : t.notSet)
          const documents = (c: 'DISABILITY' | 'FINANCIAL_HARDSHIP') => i.documentRules?.[c]?.join('; ') || t.notSet
          return (
            <>
              <div className="mt-3 flex flex-wrap items-center gap-3">
                <PageTitle icon={CalendarCog} kind="students" className="break-words">
                  {i.name}
                </PageTitle>
                <StatusBadge tone={intakeTone[i.status]}>{intakeStatusLabel[i.status]}</StatusBadge>
              </div>
              <div className="mt-5 grid gap-4">
                {notice && <Notice tone={notice.tone}>{notice.text}</Notice>}
                {mode === 'edit' ? (
                  <div className={card}>
                    <IntakeForm
                      intake={i}
                      send={async (draft) => {
                        try {
                          await editIntake(i.id, { ...draft, version: i.version })
                          finish('success', t.saved)
                        } catch (cause) {
                          const { code, notice: message } = commandError(cause)
                          if (code !== ErrorCode.INTAKE_VERSION_CHANGED && code !== ErrorCode.INTAKE_PUBLISHED) throw cause
                          finish('danger', message!)
                        }
                      }}
                    />
                    <button type="button" className={`${button} mt-3`} onClick={close}>
                      {pages.common.cancel}
                    </button>
                  </div>
                ) : (
                  <dl className={`grid gap-x-4 gap-y-3 sm:grid-cols-2 ${card}`}>
                    <Field label={applications.intakeForm.opensAt} value={time(i.opensAt)} />
                    <Field label={applications.intakeForm.closesAt} value={time(i.closesAt)} />
                    <Field label={applications.field.stayStart} value={i.stayStart ? formatDate(i.stayStart) : t.notSet} />
                    <Field label={applications.field.stayEnd} value={i.stayEnd ? formatDate(i.stayEnd) : t.notSet} />
                    <Field label={applications.intake.reviewDeadline} value={i.reviewDeadline ? formatDateTime(i.reviewDeadline) : t.defaultDeadline} />
                    <Field label={applications.intake.allocationClosesAt} value={time(i.allocationClosesAt)} />
                    <div className="sm:col-span-2">
                      <Field label={applications.intake.eligibility} value={i.eligibilityText ?? t.notSet} />
                    </div>
                    <Field label={applications.intakeForm.documentsFor(applications.category.DISABILITY)} value={documents('DISABILITY')} />
                    <Field label={applications.intakeForm.documentsFor(applications.category.FINANCIAL_HARDSHIP)} value={documents('FINANCIAL_HARDSHIP')} />
                    {i.publishedAt && <Field label={t.publishedAt} value={formatDateTime(i.publishedAt)} />}
                    {i.cancelledAt && <Field label={t.cancelledAt} value={formatDateTime(i.cancelledAt)} />}
                  </dl>
                )}
                {mode !== 'edit' && i.status === 'DRAFT' && (
                  <div className="flex flex-wrap gap-2">
                    <button type="button" className={button} onClick={() => open('edit')}>
                      {t.edit}
                    </button>
                    <button type="button" className={primary} onClick={() => open('publish')}>
                      {t.publish}
                    </button>
                  </div>
                )}
                {canCancel(i) && (
                  <button type="button" className="h-10 w-fit rounded-xl bg-danger-bg px-4 text-sm font-medium text-danger hover:bg-danger-bg-hover" onClick={() => open('cancel')}>
                    {t.cancel}
                  </button>
                )}
              </div>
              {mode === 'publish' && (
                <ConfirmDialog title={t.confirmPublish} detail={t.publishDetail} confirmLabel={t.publish} busy={busy} onClose={close} onConfirm={() => void run(publishIntake, t.published)} />
              )}
              {mode === 'cancel' && (
                <ConfirmDialog title={t.confirmCancel} detail={t.cancelDetail} confirmLabel={t.cancel} danger busy={busy} onClose={close} onConfirm={() => void run(cancelIntake, t.cancelled)} />
              )}
            </>
          )
        }}
      </DetailState>
    </section>
  )
}
