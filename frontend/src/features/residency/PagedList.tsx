import type { UseQueryResult } from '@tanstack/react-query'
import { useEffect, type ReactNode } from 'react'
import type { Page } from '../../api/types'
import { pages, text } from '../../shared/messages'
import { EmptyState } from '../../shared/ui/EmptyState'
import { ErrorState } from '../../shared/ui/ErrorState'
import { Pager } from '../../shared/ui/fields'
import { LoadingState } from '../../shared/ui/LoadingState'

interface Props<P extends Page<unknown>> {
  query: UseQueryResult<P>
  page: number
  onPage: (page: number) => void
  empty: string
  children: (items: P['items'], data: P) => ReactNode
}

// Loading, error, empty and paging of one list.
export function PagedList<P extends Page<unknown>>({ query, page, onPage, empty, children }: Props<P>) {
  const { data } = query
  // The last item of this page was just decided: go back to the last page that has items.
  const beyond = !!data && data.items.length === 0 && page > 0
  useEffect(() => {
    if (beyond) onPage(Math.max(0, Math.min(page - 1, data.totalPages - 1)))
    // eslint-disable-next-line react-hooks/exhaustive-deps -- `onPage` is new on every render
  }, [beyond, data])

  if (query.isPending || beyond) return <LoadingState />
  if (query.isError) return <ErrorState title={pages.common.loadFailed} detail={text.checkNetwork} onRetry={() => void query.refetch()} />
  if (!data || data.items.length === 0) return <EmptyState>{empty}</EmptyState>
  return (
    <div className="min-w-0">
      {children(data.items, data)}
      <Pager page={page} totalPages={data.totalPages} onPage={onPage} />
    </div>
  )
}
