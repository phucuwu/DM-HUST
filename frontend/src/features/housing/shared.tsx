import { ArrowLeft, SearchX } from 'lucide-react'
import { useState, type ReactNode } from 'react'
import { Link, useSearchParams } from 'react-router'
import { isApiError } from '../../api/errors'
import { housing, pages, text } from '../../shared/messages'
import { ErrorState } from '../../shared/ui/ErrorState'
import { Pager } from '../../shared/ui/fields'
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

const REPORT_PAGE_SIZE = 50

// Reports arrive as complete snapshots. Only mount the current page of detail rows.
export function ReportTable<T>({ head, rows, children }: {
  head: string[]
  rows: T[]
  children: (row: T, index: number) => ReactNode
}) {
  const [params, setParams] = useSearchParams()
  const [showAll, setShowAll] = useState(false)
  const totalPages = Math.max(1, Math.ceil(rows.length / REPORT_PAGE_SIZE))
  const requested = Number(params.get('page'))
  const page = Number.isSafeInteger(requested) && requested > 0 ? Math.min(requested, totalPages - 1) : 0
  const start = page * REPORT_PAGE_SIZE
  const visibleRows = showAll ? rows : rows.slice(start, start + REPORT_PAGE_SIZE)

  const onPage = (value: number) => {
    const next = new URLSearchParams(params)
    if (value === 0) next.delete('page')
    else next.set('page', String(value))
    setParams(next)
  }

  return (
    <>
      {totalPages > 1 && (
        <label className="mb-2 flex items-center gap-2 text-sm print:hidden">
          <input type="checkbox" checked={showAll} onChange={(e) => setShowAll(e.target.checked)} />
          {pages.common.showAllRows}
        </label>
      )}
      <Table head={head}>{visibleRows.map(children)}</Table>
      {!showAll && <Pager page={page} totalPages={totalPages} onPage={onPage} />}
    </>
  )
}
