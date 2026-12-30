import { useMutation, useQueryClient } from '@tanstack/react-query'
import { MailWarning } from 'lucide-react'
import { useEffect, useState } from 'react'
import { useSearchParams } from 'react-router'
import type { NoticeFailure, NoticeTeam } from '../../api/types'
import { formatDateTime } from '../../shared/format'
import { notices as t, pages } from '../../shared/messages'
import { ConfirmDialog } from '../../shared/ui/Dialog'
import { EmptyState } from '../../shared/ui/EmptyState'
import { ErrorState } from '../../shared/ui/ErrorState'
import { Pager } from '../../shared/ui/fields'
import { Notice } from '../../shared/ui/form'
import { LoadingState } from '../../shared/ui/LoadingState'
import { PageTitle } from '../../shared/ui/PageTitle'
import { FilterTabs } from '../applications/staff/FilterTabs'
import { useCurrentUser } from '../auth/useAuth'
import { cell, rowClass } from '../housing/helpers'
import { Table } from '../housing/shared'
import { failureKeys, retryFailure, useFailures } from './api'
import { kindText, loadProblem, recordTypeText, refusalText, teamsOf } from './helpers'

// The failed notice emails of the caller's team, with retry (AC-S2-F26-004, 005).
export function FailuresPage() {
  const teams = teamsOf(useCurrentUser().roles)
  const [params, setParams] = useSearchParams()
  const team: NoticeTeam = teams.find((x) => x === params.get('team')) ?? teams[0]
  const page = Math.max(0, Number(params.get('page')) || 0)
  const list = useFailures(team, page)
  const queryClient = useQueryClient()
  const [asked, setAsked] = useState<NoticeFailure | null>(null)
  const retry = useMutation({
    mutationFn: (failure: NoticeFailure) => retryFailure(failure.id),
    onSettled: () => {
      setAsked(null)
      void queryClient.invalidateQueries({ queryKey: failureKeys.all })
    },
  })
  const go = (next: { team: NoticeTeam; page: number }) => setParams({ team: next.team, ...(next.page > 0 && { page: String(next.page) }) })

  // The last failure of a later page was retried: show the last page that has items.
  const beyond = !!list.data && list.data.items.length === 0 && page > 0 && list.data.totalPages > 0
  useEffect(() => {
    if (beyond) go({ team, page: list.data!.totalPages - 1 })
    // eslint-disable-next-line react-hooks/exhaustive-deps -- `go` is new on every render
  }, [beyond])

  return (
    <section>
      <PageTitle icon={MailWarning} kind="students">
        {t.nav.failures}
      </PageTitle>
      <div className="mt-5 grid gap-4">
        {teams.length > 1 && (
          <FilterTabs
            label={t.failures.team}
            options={{ ACCOMMODATION: t.failures.teams.ACCOMMODATION, FINANCE: t.failures.teams.FINANCE }}
            value={team}
            onChange={(next) => {
              retry.reset()
              go({ team: next, page: 0 })
            }}
          />
        )}
        {retry.isSuccess && <Notice tone={retry.data.status === 'FAILED' ? 'warning' : 'success'}>{t.failures.status[retry.data.status]}</Notice>}
        {retry.isError && <Notice tone="danger">{refusalText(retry.error)}</Notice>}
        {list.isPending ? (
          <LoadingState />
        ) : list.isError ? (
          <ErrorState title={pages.common.loadFailed} detail={loadProblem(list.error)} onRetry={() => void list.refetch()} />
        ) : list.data.totalElements === 0 ? (
          <EmptyState>{t.failures.empty}</EmptyState>
        ) : (
          <div className="min-w-0">
            <p className="mb-2 text-sm text-muted">{t.failures.total(list.data.totalElements)}</p>
            <Table head={[t.failures.kind, t.failures.record, t.failures.attempts, t.failures.errorClass, t.failures.failedAt, t.failures.action]}>
              {list.data.items.map((failure) => (
                <tr key={failure.id} className={rowClass}>
                  <td className={cell}>{kindText(failure.kind)}</td>
                  <td className={cell}>
                    {recordTypeText(failure.recordType)}
                    <span className="block text-xs tabular-nums text-muted">{failure.recordRef}</span>
                  </td>
                  <td className={cell}>{failure.attempts}</td>
                  <td className={cell}>{failure.lastErrorClass}</td>
                  <td className={cell}>{formatDateTime(failure.failedAt)}</td>
                  <td className={cell}>
                    <button
                      type="button"
                      disabled={retry.isPending}
                      onClick={() => {
                        retry.reset()
                        setAsked(failure)
                      }}
                      className="h-9 max-md:h-11 whitespace-nowrap rounded-lg border border-border-strong px-3 text-sm font-medium hover:bg-item-hover disabled:opacity-60"
                    >
                      {t.failures.retry}
                    </button>
                  </td>
                </tr>
              ))}
            </Table>
            <Pager page={page} totalPages={list.data.totalPages} onPage={(next) => go({ team, page: next })} />
          </div>
        )}
      </div>
      {asked && (
        <ConfirmDialog
          title={t.failures.retryTitle}
          detail={
            <>
              <p className="font-medium text-foreground">{kindText(asked.kind)}</p>
              <p>{t.failures.retryDetail}</p>
            </>
          }
          confirmLabel={t.failures.retry}
          busy={retry.isPending}
          onConfirm={() => retry.mutate(asked)}
          onClose={() => setAsked(null)}
        />
      )}
    </section>
  )
}
