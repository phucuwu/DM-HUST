import { useQuery } from '@tanstack/react-query'
import { request } from '../../api/client'
import type { NoticeInbox, NoticeTarget, NotificationPreference } from '../../api/types'

export const noticeKeys = {
  all: ['notices'] as const,
  list: ['notices', 'list'] as const,
  unread: ['notices', 'unread'] as const,
  preference: ['notices', 'preference'] as const,
}

export function useNotices(page: number) {
  return useQuery({
    queryKey: [...noticeKeys.list, page],
    queryFn: () => request<NoticeInbox>('/api/me/notices', { query: { page, size: 20 } }),
  })
}

export const openNotice = (id: string) => request<NoticeTarget>(`/api/me/notices/${id}/open`, { method: 'POST' })

export const markRead = (id: string) => request<void>(`/api/me/notices/${id}/read`, { method: 'POST' })

export function usePreference() {
  return useQuery({
    queryKey: noticeKeys.preference,
    queryFn: () => request<NotificationPreference>('/api/me/notification-preference'),
  })
}

export const savePreference = (businessEmails: boolean) =>
  request<NotificationPreference>('/api/me/notification-preference', { method: 'PUT', body: { businessEmails } })
