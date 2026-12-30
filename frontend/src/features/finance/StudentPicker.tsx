import { useQuery } from '@tanstack/react-query'
import { useState } from 'react'
import { request } from '../../api/client'
import type { Page, StudentProfileView } from '../../api/types'
import { finance as t, pages, text } from '../../shared/messages'
import { EmptyState } from '../../shared/ui/EmptyState'
import { ErrorState } from '../../shared/ui/ErrorState'
import { Pager } from '../../shared/ui/fields'
import { TextInput } from '../../shared/ui/form'
import { LoadingState } from '../../shared/ui/LoadingState'
import { button } from '../housing/helpers'

// A number is a student number, anything else a name.
export function useStudentLookup(search: string, page: number, size: number, enabled = true) {
  const query = /^\d+$/.test(search) ? { studentId: search } : { name: search || undefined }
  return useQuery({
    queryKey: ['students', 'lookup', search, page, size],
    queryFn: () => request<Page<StudentProfileView>>('/api/students', { query: { ...query, page, size } }),
    enabled,
  })
}

export function StudentSearch({ onSearch }: { onSearch: (search: string) => void }) {
  const [typed, setTyped] = useState('')
  return (
    <form
      className="flex flex-wrap items-end gap-3"
      onSubmit={(e) => {
        e.preventDefault()
        onSearch(typed.trim())
      }}
    >
      <TextInput className="min-w-0 flex-1 sm:max-w-sm" label={t.picker.search} value={typed} onChange={(e) => setTyped(e.target.value)} />
      <button type="submit" className={button}>
        {t.picker.find}
      </button>
    </form>
  )
}

interface Props {
  chosen: string[]
  onChange: (chosen: string[]) => void
}

export function StudentPicker({ chosen, onChange }: Props) {
  const [search, setSearch] = useState('')
  const [page, setPage] = useState(0)
  const list = useStudentLookup(search, page, 100)
  const picked = new Set(chosen)
  const items = list.data?.items ?? []

  return (
    <div className="grid min-w-0 gap-3">
      <StudentSearch
        onSearch={(value) => {
          setSearch(value)
          setPage(0)
        }}
      />
      {list.isPending ? (
        <LoadingState />
      ) : list.isError ? (
        <ErrorState title={pages.common.loadFailed} detail={text.checkNetwork} onRetry={() => void list.refetch()} />
      ) : items.length === 0 ? (
        <EmptyState>{t.picker.empty}</EmptyState>
      ) : (
        <div className="min-w-0">
          <div className="flex flex-wrap items-center gap-3">
            <button type="button" className={button} onClick={() => onChange([...new Set([...chosen, ...items.map((s) => s.accountId)])])}>
              {t.picker.wholePage}
            </button>
            <button type="button" className={button} disabled={chosen.length === 0} onClick={() => onChange([])}>
              {t.picker.clear}
            </button>
          </div>
          <ul className="mt-3 max-h-72 overflow-y-auto rounded-xl border border-border-strong">
            {items.map((s) => (
              <li key={s.accountId} className="border-b border-border-strong last:border-0">
                <label className="flex min-h-11 items-center gap-3 px-3 py-2 text-sm">
                  <input
                    type="checkbox"
                    className="size-4 shrink-0"
                    checked={picked.has(s.accountId)}
                    onChange={(e) => onChange(e.target.checked ? [...chosen, s.accountId] : chosen.filter((id) => id !== s.accountId))}
                  />
                  <span className="min-w-0 flex-1 break-words">{s.fullName}</span>
                  <span className="tabular-nums text-muted">{s.studentId}</span>
                </label>
              </li>
            ))}
          </ul>
          <Pager page={page} totalPages={list.data.totalPages} onPage={setPage} />
        </div>
      )}
      <p role="status" className="text-sm font-medium">
        {t.picker.chosen(chosen.length)}
      </p>
    </div>
  )
}
