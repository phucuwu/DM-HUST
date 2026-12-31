import { useMutation, useQueryClient } from '@tanstack/react-query'
import { Bell } from 'lucide-react'
import { useState } from 'react'
import { useNavigate } from 'react-router'
import type { StudentNotice } from '../../api/types'
import { formatDateTime } from '../../shared/format'
import { notices as t } from '../../shared/messages'
import { Notice } from '../../shared/ui/form'
import { PageTitle } from '../../shared/ui/PageTitle'
import { usePageParam } from '../residency/helpers'
import { PagedList } from '../residency/PagedList'
import { findPage, markRead, noticeKeys, openNotice, useNotices } from './api'
import { EmailPreference } from './EmailPreference'
import { kindText, recordTypeText, refusalText } from './helpers'

// Own notices and the email preference (AC-S2-F26-001 to 003).
export function NoticesPage() {
  const [page, setPage] = usePageParam()
  const list = useNotices(page)
  const queryClient = useQueryClient()
  const navigate = useNavigate()
  // The record of the last opened notice that has no page.
  const [pageless, setPageless] = useState<{ recordType: string; recordRef: string } | null>(null)

  const reload = () => {
    void queryClient.invalidateQueries({ queryKey: noticeKeys.list })
    void queryClient.invalidateQueries({ queryKey: noticeKeys.unread })
  }
  const open = useMutation({
    mutationFn: async (notice: StudentNotice) => {
      const target = await openNotice(notice.id)
      return { target, to: await findPage(target) }
    },
    onSuccess: ({ target, to }) => {
      reload()
      if (to) navigate(to)
      else setPageless(target)
    },
    onError: reload,
  })
  const read = useMutation({ mutationFn: (notice: StudentNotice) => markRead(notice.id), onSuccess: reload, onError: reload })
  const busy = open.isPending || read.isPending
  const clear = () => {
    setPageless(null)
    open.reset()
    read.reset()
  }
  const failure = open.error ?? read.error

  return (
    <section>
      <PageTitle icon={Bell} kind="students">
        {t.nav.notices}
      </PageTitle>
      <div className="mt-5 grid gap-4">
        <EmailPreference />
        {failure && <Notice tone="danger">{refusalText(failure)}</Notice>}
        {pageless && <Notice tone="info">{t.list.noPage(`${recordTypeText(pageless.recordType)} ${pageless.recordRef}`)}</Notice>}
        {list.data && list.data.items.length > 0 && <p className="text-sm text-muted">{t.list.unreadTotal(list.data.unreadCount)}</p>}
        <PagedList query={list} page={page} onPage={setPage} empty={t.list.empty}>
          {(items) => (
            <ul className="divide-y divide-border-strong overflow-hidden rounded-xl border border-border-strong bg-surface">
              {items.map((notice) => (
                <li key={notice.id} className="flex flex-wrap items-center gap-x-4 gap-y-1 px-4 py-3">
                  <button
                    type="button"
                    disabled={busy}
                    onClick={() => {
                      clear()
                      open.mutate(notice)
                    }}
                    className="min-h-11 min-w-0 flex-1 basis-64 text-left"
                  >
                    <span id={`notice-${notice.id}`} className={`block text-sm hover:underline ${notice.read ? '' : 'font-semibold'}`}>
                      {kindText(notice.kind)}
                    </span>
                    <span className="block text-xs text-muted">
                      {formatDateTime(notice.createdAt)}
                      {!notice.read && <span className="ml-2 font-medium text-primary">{t.list.unreadMark}</span>}
                    </span>
                  </button>
                  {!notice.read && (
                    <button
                      type="button"
                      disabled={busy}
                      aria-describedby={`notice-${notice.id}`}
                      onClick={() => {
                        clear()
                        read.mutate(notice)
                      }}
                      className="h-9 max-md:h-11 rounded-lg border border-border-strong px-3 text-sm font-medium hover:bg-item-hover disabled:opacity-60"
                    >
                      {t.list.markRead}
                    </button>
                  )}
                </li>
              ))}
            </ul>
          )}
        </PagedList>
      </div>
    </section>
  )
}
