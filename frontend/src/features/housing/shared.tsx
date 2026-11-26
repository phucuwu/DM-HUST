import { ArrowLeft, SearchX } from 'lucide-react'
import type { ReactNode } from 'react'
import { Link } from 'react-router'
import { isApiError } from '../../api/errors'
import { housing, pages, text } from '../../shared/messages'
import { ErrorState } from '../../shared/ui/ErrorState'
import { LoadingState } from '../../shared/ui/LoadingState'
import { StatusPage } from '../../shared/ui/StatusPage'

// Loading, error and 404 for a detail page.
export function DetailState({ query, children }: { query: { isPending: boolean; isError: boolean; error: unknown; refetch: () => unknown }; children: () => ReactNode }) {
  if (query.isPending) return <LoadingState />
  if (query.isError) {
    if (isApiError(query.error) && query.error.status === 404) {
      return <StatusPage icon={SearchX} title={housing.notFound} detail={housing.notFoundDetail} />
    }
    return <ErrorState title={pages.common.loadFailed} detail={text.checkNetwork} onRetry={() => void query.refetch()} />
  }
  return <>{children()}</>
}

export function BackLink({ to }: { to: string }) {
  return (
    <Link to={to} className="inline-flex items-center gap-1 text-sm text-muted hover:text-foreground">
      <ArrowLeft className="size-4" aria-hidden />
      {housing.back}
    </Link>
  )
}

export function Table({ head, children }: { head: string[]; children: ReactNode }) {
  return (
    <div className="overflow-x-auto rounded-xl border border-border-strong bg-surface">
      <table className="w-full min-w-[36rem] text-left text-sm">
        <thead className="border-b border-border-strong text-xs text-muted">
          <tr>
            {head.map((h) => (
              <th key={h} className="whitespace-nowrap px-4 py-3 font-medium">
                {h}
              </th>
            ))}
          </tr>
        </thead>
        <tbody>{children}</tbody>
      </table>
    </div>
  )
}
