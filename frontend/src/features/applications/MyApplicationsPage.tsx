import { FileText } from 'lucide-react'
import { Link, useSearchParams } from 'react-router'
import { formatDateTime } from '../../shared/format'
import { applications, applicationStatusLabel, pages, text } from '../../shared/messages'
import { EmptyState } from '../../shared/ui/EmptyState'
import { ErrorState } from '../../shared/ui/ErrorState'
import { Field } from '../../shared/ui/Field'
import { Pager, StatusBadge } from '../../shared/ui/fields'
import { LoadingState } from '../../shared/ui/LoadingState'
import { PageTitle } from '../../shared/ui/PageTitle'
import { paths } from '../auth/permissions'
import { useMyApplications } from './api'
import { statusTone, stayText } from './helpers'

// The student's own applications, newest first as the backend returns them (AC-S2-F18-002-01).
export function MyApplicationsPage() {
  const [params, setParams] = useSearchParams()
  const page = Number(params.get('page') ?? 0)
  const list = useMyApplications(page)

  return (
    <section className="max-w-3xl">
      <PageTitle icon={FileText} kind="students">
        {applications.nav.mine}
      </PageTitle>
      <div className="mt-5">
        {list.isPending ? (
          <LoadingState />
        ) : list.isError ? (
          <ErrorState title={pages.common.loadFailed} detail={text.checkNetwork} onRetry={() => void list.refetch()} />
        ) : list.data.items.length === 0 ? (
          <EmptyState>{applications.mine.empty}</EmptyState>
        ) : (
          <>
            <ul className="grid gap-3">
              {list.data.items.map((a) => (
                <li key={a.id} className="rounded-xl border border-border-strong bg-surface p-4">
                  <div className="flex flex-wrap items-center justify-between gap-2">
                    <Link to={paths.myApplication(a.id)} className="font-medium tabular-nums text-primary hover:underline">
                      {a.reference}
                    </Link>
                    <StatusBadge tone={statusTone[a.status]}>{applicationStatusLabel[a.status]}</StatusBadge>
                  </div>
                  <dl className="mt-3 grid gap-3 sm:grid-cols-3">
                    <Field label={applications.field.intake} value={a.intakeName} />
                    <Field label={applications.field.stay} value={stayText(a)} />
                    <Field label={applications.field.submittedAt} value={formatDateTime(a.submittedAt)} />
                  </dl>
                </li>
              ))}
            </ul>
            <Pager page={page} totalPages={list.data.totalPages} onPage={(p) => setParams({ page: String(p) })} />
          </>
        )}
      </div>
    </section>
  )
}
