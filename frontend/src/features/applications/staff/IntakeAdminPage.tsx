import { useQueryClient } from '@tanstack/react-query'
import { CalendarCog } from 'lucide-react'
import { useState } from 'react'
import { Link, useNavigate, useSearchParams } from 'react-router'
import { formatDateTime } from '../../../shared/format'
import { applications, intakeStatusLabel, pages, text } from '../../../shared/messages'
import { EmptyState } from '../../../shared/ui/EmptyState'
import { ErrorState } from '../../../shared/ui/ErrorState'
import { Pager, StatusBadge } from '../../../shared/ui/fields'
import { LoadingState } from '../../../shared/ui/LoadingState'
import { PageTitle } from '../../../shared/ui/PageTitle'
import { paths } from '../../auth/permissions'
import { button, cell, primary, rowClass } from '../../housing/helpers'
import { Table } from '../../housing/shared'
import { applicationKeys, createIntake, useIntakes } from '../api'
import { card, intakeTone } from '../helpers'
import { IntakeForm } from './IntakeForm'

const t = applications.intakeAdmin

// All intakes with their status and dates, and a new draft (AC-S2-F18-005-01).
export function IntakeAdminPage() {
  const [params, setParams] = useSearchParams()
  const page = Number(params.get('page') ?? 0)
  const list = useIntakes(page)
  const [creating, setCreating] = useState(false)
  const queryClient = useQueryClient()
  const navigate = useNavigate()
  const time = (iso: string | null) => (iso ? formatDateTime(iso) : t.notSet)

  return (
    <section>
      <div className="flex flex-wrap items-center justify-between gap-3">
        <PageTitle icon={CalendarCog} kind="students">
          {creating ? t.create : applications.nav.intakeAdmin}
        </PageTitle>
        <button type="button" className={creating ? button : primary} onClick={() => setCreating(!creating)}>
          {creating ? pages.common.cancel : t.create}
        </button>
      </div>
      <div className="mt-5">
        {creating ? (
          <div className={`max-w-3xl ${card}`}>
            <IntakeForm
              send={async (draft) => {
                const created = await createIntake(draft)
                await queryClient.invalidateQueries({ queryKey: applicationKeys.staffIntakes })
                await navigate(paths.intakeAdminOne(created.id))
              }}
            />
          </div>
        ) : list.isPending ? (
          <LoadingState />
        ) : list.isError ? (
          <ErrorState title={pages.common.loadFailed} detail={text.checkNetwork} onRetry={() => void list.refetch()} />
        ) : list.data.items.length === 0 ? (
          <EmptyState>{applications.intake.empty}</EmptyState>
        ) : (
          <>
            <Table head={[t.name, t.status, applications.intakeForm.opensAt, applications.intakeForm.closesAt, applications.intake.allocationClosesAt]}>
              {list.data.items.map((i) => (
                <tr key={i.id} className={rowClass}>
                  <td className={cell}>
                    <Link to={paths.intakeAdminOne(i.id)} className="font-medium text-primary hover:underline">
                      {i.name}
                    </Link>
                  </td>
                  <td className={cell}>
                    <StatusBadge tone={intakeTone[i.status]}>{intakeStatusLabel[i.status]}</StatusBadge>
                  </td>
                  <td className={cell}>{time(i.opensAt)}</td>
                  <td className={cell}>{time(i.closesAt)}</td>
                  <td className={cell}>{time(i.allocationClosesAt)}</td>
                </tr>
              ))}
            </Table>
            <Pager page={page} totalPages={list.data.totalPages} onPage={(p) => setParams({ page: String(p) })} />
          </>
        )}
      </div>
    </section>
  )
}
