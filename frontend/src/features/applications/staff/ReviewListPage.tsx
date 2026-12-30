import { ClipboardList } from 'lucide-react'
import { Link, useSearchParams } from 'react-router'
import type { ApplicationStatus } from '../../../api/types'
import { formatDateTime } from '../../../shared/format'
import { applications, applicationStatusLabel, pages, text } from '../../../shared/messages'
import { EmptyState } from '../../../shared/ui/EmptyState'
import { ErrorState } from '../../../shared/ui/ErrorState'
import { Pager, SelectField, StatusBadge } from '../../../shared/ui/fields'
import { LoadingState } from '../../../shared/ui/LoadingState'
import { PageTitle } from '../../../shared/ui/PageTitle'
import { paths } from '../../auth/permissions'
import { cell, rowClass } from '../../housing/helpers'
import { Table } from '../../housing/shared'
import { useApplications, useIntakes } from '../api'
import { claimsText, statusTone } from '../helpers'
import { FilterTabs } from './FilterTabs'

const t = applications.review

// Applications by intake and status, oldest submission first (AC-S2-F18-006-01).
export function ReviewListPage() {
  const [params, setParams] = useSearchParams()
  const page = Number(params.get('page') ?? 0)
  const asked = params.get('status') ?? 'SUBMITTED'
  const status = (asked in applicationStatusLabel ? asked : 'ALL') as ApplicationStatus | 'ALL'
  const intakeId = params.get('intake') ?? ''
  const intakes = useIntakes(0, 100)
  const list = useApplications({ intakeId: intakeId || undefined, status: status === 'ALL' ? undefined : status }, page)

  // A new filter starts again at the first page.
  const filter = (next: { status?: string; intake?: string }) => {
    const all = { status, intake: intakeId, ...next }
    setParams(all.intake ? all : { status: all.status })
  }

  return (
    <section>
      <PageTitle icon={ClipboardList} kind="students">
        {applications.nav.review}
      </PageTitle>
      <div className="mt-5 grid gap-4">
        <div className="grid gap-4 rounded-xl border border-border-strong bg-surface p-4">
          <FilterTabs label={t.status} options={{ ...applicationStatusLabel, ALL: t.all }} value={status} onChange={(s) => filter({ status: s })} />
          <SelectField
            className="sm:max-w-sm"
            label={applications.field.intake}
            allowEmpty={false}
            options={{ '': t.allIntakes, ...Object.fromEntries((intakes.data?.items ?? []).filter((i) => i.status !== 'DRAFT').map((i) => [i.id, i.name])) }}
            value={intakeId}
            onChange={(e) => filter({ intake: e.target.value })}
          />
        </div>
        {list.isPending ? (
          <LoadingState />
        ) : list.isError ? (
          <ErrorState title={pages.common.loadFailed} detail={text.checkNetwork} onRetry={() => void list.refetch()} />
        ) : list.data.items.length === 0 ? (
          <EmptyState>{t.empty}</EmptyState>
        ) : (
          <div className="min-w-0">
            <p className="mb-2 text-sm text-muted">{t.total(list.data.totalElements)}</p>
            <Table head={[applications.field.reference, t.student, applications.field.intake, applications.field.claims, applications.field.submittedAt, t.status]}>
              {list.data.items.map((a) => (
                <tr key={a.id} className={rowClass}>
                  <td className={cell}>
                    <Link to={paths.reviewApplication(a.id)} className="whitespace-nowrap font-medium tabular-nums text-primary hover:underline">
                      {a.reference}
                    </Link>
                  </td>
                  <td className={cell}>
                    {a.studentName}
                    <span className="block text-xs tabular-nums text-muted">{a.studentId}</span>
                  </td>
                  <td className={cell}>{a.intakeName}</td>
                  <td className={cell}>{claimsText(a)}</td>
                  <td className={cell}>{formatDateTime(a.submittedAt)}</td>
                  <td className={cell}>
                    <StatusBadge tone={statusTone[a.status]}>{applicationStatusLabel[a.status]}</StatusBadge>
                  </td>
                </tr>
              ))}
            </Table>
            <Pager page={page} totalPages={list.data.totalPages} onPage={(p) => setParams({ status, ...(intakeId && { intake: intakeId }), page: String(p) })} />
          </div>
        )}
      </div>
    </section>
  )
}
