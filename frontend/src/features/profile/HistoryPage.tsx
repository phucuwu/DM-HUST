import { ScrollText } from 'lucide-react'
import { useQueryClient } from '@tanstack/react-query'
import { useEffect, useState } from 'react'
import type { HistoryEntry } from '../../api/types'
import { formatDate } from '../../shared/format'
import { actorRoleLabel, fieldLabel, historyEventLabel, pages, text } from '../../shared/messages'
import { ErrorState } from '../../shared/ui/ErrorState'
import { Pager } from '../../shared/ui/fields'
import { LoadingState } from '../../shared/ui/LoadingState'
import { useOwnHistory } from './api'
import { valueText } from './valueText'
import { EmptyState } from '../../shared/ui/EmptyState'
import { PageTitle } from '../../shared/ui/PageTitle'

function Entry({ entry }: { entry: HistoryEntry }) {
  return (
    <li className="rounded-xl border border-border-strong bg-surface p-4">
      <div className="flex flex-wrap items-baseline justify-between gap-2">
        <p className="font-medium">{historyEventLabel[entry.event]}</p>
        <time className="text-xs text-muted" dateTime={entry.occurredAt}>
          {formatDate(entry.occurredAt)}
        </time>
      </div>
      <p className="mt-0.5 text-xs text-muted">{pages.history.by(actorRoleLabel[entry.actorRole])}</p>
      {entry.changes.length > 0 && (
        <ul className="mt-2 grid gap-1 text-sm">
          {entry.changes.map((c) => (
            <li key={c.field} className="break-words">
              <span className="text-muted">{fieldLabel[c.field] ?? c.field}: </span>
              {valueText(c.field, c.oldValue)} → {valueText(c.field, c.newValue)}
            </li>
          ))}
        </ul>
      )}
      {entry.reason && (
        <p className="mt-2 break-words text-sm">
          <span className="text-muted">{pages.common.reason}: </span>
          {entry.reason}
        </p>
      )}
    </li>
  )
}

// Newest first; staff appear only by role (AC-S1-F07-004-01 to 004-03).
export function HistoryPage() {
  const queryClient = useQueryClient()
  const [page, setPage] = useState(0)
  const history = useOwnHistory(page)

  // Opening the history clears the "changed by the office" notice on the backend.
  useEffect(() => {
    if (history.isSuccess) void queryClient.invalidateQueries({ queryKey: ['me', 'home'] })
  }, [history.isSuccess, queryClient])

  return (
    <section className="max-w-3xl">
      <PageTitle icon={ScrollText} kind="students">{pages.history.title}</PageTitle>
      <div className="mt-5">
        {history.isPending ? (
          <LoadingState />
        ) : history.isError ? (
          <ErrorState title={pages.common.loadFailed} detail={text.checkNetwork} onRetry={() => void history.refetch()} />
        ) : history.data.items.length === 0 ? (
          <EmptyState>{pages.history.empty}</EmptyState>
        ) : (
          <>
            <ol className="grid gap-3">
              {history.data.items.map((entry, i) => (
                <Entry key={`${entry.occurredAt}-${i}`} entry={entry} />
              ))}
            </ol>
            <Pager page={page} totalPages={history.data.totalPages} onPage={setPage} />
          </>
        )}
      </div>
    </section>
  )
}
