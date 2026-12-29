import { useQueryClient } from '@tanstack/react-query'
import { MessageSquareWarning } from 'lucide-react'
import { useCallback, useState } from 'react'
import { Link, useSearchParams } from 'react-router'
import type { Appeal, AppealStatus } from '../../../api/types'
import { formatDateTime } from '../../../shared/format'
import { appealStatusLabel, applications, pages, text } from '../../../shared/messages'
import { EmptyState } from '../../../shared/ui/EmptyState'
import { ErrorState } from '../../../shared/ui/ErrorState'
import { Field } from '../../../shared/ui/Field'
import { Pager, StatusBadge } from '../../../shared/ui/fields'
import { Notice } from '../../../shared/ui/form'
import { LoadingState } from '../../../shared/ui/LoadingState'
import { PageTitle } from '../../../shared/ui/PageTitle'
import { paths } from '../../auth/permissions'
import { primary } from '../../housing/helpers'
import { applicationKeys, useAppeals } from '../api'
import { appealTone, card } from '../helpers'
import { AppealFiles } from './AppealFiles'
import { DismissDialog, UpholdDialog } from './AppealDecisionDialog'
import { FilterTabs } from './FilterTabs'

const t = applications.appeals

// Appeals by status, oldest first, each decided once (AC-S2-F18-007-01, 007-02).
export function AppealsPage() {
  const [params, setParams] = useSearchParams()
  const page = Number(params.get('page') ?? 0)
  const asked = params.get('status') ?? 'PENDING'
  const status = (asked in appealStatusLabel ? asked : 'ALL') as AppealStatus | 'ALL'
  const list = useAppeals(status === 'ALL' ? undefined : status, page)
  const queryClient = useQueryClient()
  const [action, setAction] = useState<{ kind: 'uphold' | 'dismiss'; appeal: Appeal } | null>(null)
  const [notice, setNotice] = useState<{ tone: 'success' | 'danger'; text: string } | null>(null)
  const close = useCallback(() => setAction(null), [])

  const open = (kind: 'uphold' | 'dismiss', appeal: Appeal) => {
    setNotice(null)
    setAction({ kind, appeal })
  }

  const finish = (tone: 'success' | 'danger', message: string) => {
    setAction(null)
    setNotice({ tone, text: message })
    void queryClient.invalidateQueries({ queryKey: applicationKeys.review })
  }

  return (
    <section className="max-w-3xl">
      <PageTitle icon={MessageSquareWarning} kind="students">
        {applications.nav.appeals}
      </PageTitle>
      <div className="mt-5 grid gap-4">
        <FilterTabs label={applications.review.status} options={{ ...appealStatusLabel, ALL: applications.review.all }} value={status} onChange={(s) => setParams({ status: s })} />
        {notice && <Notice tone={notice.tone}>{notice.text}</Notice>}
        {list.isPending ? (
          <LoadingState />
        ) : list.isError ? (
          <ErrorState title={pages.common.loadFailed} detail={text.checkNetwork} onRetry={() => void list.refetch()} />
        ) : list.data.items.length === 0 ? (
          <EmptyState>{t.empty}</EmptyState>
        ) : (
          <div>
            <ul className="grid gap-4">
              {list.data.items.map((a) => (
                <li key={a.id} className={card}>
                  <div className="flex flex-wrap items-center justify-between gap-2">
                    <Link to={paths.reviewApplication(a.applicationId)} className="font-medium tabular-nums text-primary hover:underline">
                      {a.reference}
                    </Link>
                    <StatusBadge tone={appealTone[a.status]}>{appealStatusLabel[a.status]}</StatusBadge>
                  </div>
                  <dl className="mt-4 grid gap-x-4 gap-y-3 sm:grid-cols-2">
                    <Field label={applications.review.student} value={a.studentName} />
                    <Field label={applications.mine.filedAt} value={formatDateTime(a.filedAt)} />
                    <div className="sm:col-span-2">
                      <Field label={applications.appealForm.reason} value={a.reason} />
                    </div>
                    {a.decidedAt && <Field label={applications.mine.decidedAt} value={formatDateTime(a.decidedAt)} />}
                    {a.decisionNote && <Field label={applications.mine.note} value={a.decisionNote} />}
                  </dl>
                  <div className="mt-4">
                    <AppealFiles appeal={a} />
                  </div>
                  {a.status === 'PENDING' && (
                    <div className="mt-4 flex flex-wrap gap-2">
                      <button type="button" className={primary} onClick={() => open('uphold', a)}>
                        {t.uphold}
                      </button>
                      <button type="button" className="h-10 rounded-xl bg-danger-bg px-4 text-sm font-medium text-danger hover:bg-danger-bg-hover" onClick={() => open('dismiss', a)}>
                        {t.dismiss}
                      </button>
                    </div>
                  )}
                </li>
              ))}
            </ul>
            <Pager page={page} totalPages={list.data.totalPages} onPage={(p) => setParams({ status, page: String(p) })} />
          </div>
        )}
      </div>
      {action?.kind === 'uphold' && <UpholdDialog appeal={action.appeal} onDone={() => finish('success', t.upheld)} onRefused={(m) => finish('danger', m)} onClose={close} />}
      {action?.kind === 'dismiss' && <DismissDialog appeal={action.appeal} onDone={() => finish('success', t.dismissed)} onRefused={(m) => finish('danger', m)} onClose={close} />}
    </section>
  )
}
