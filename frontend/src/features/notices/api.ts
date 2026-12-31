import { useQuery } from '@tanstack/react-query'
import { request } from '../../api/client'
import type { NoticeFailure, NoticeFailureRetry, NoticeInbox, NoticeTarget, NoticeTeam, NotificationPreference, Page } from '../../api/types'
import { paths } from '../auth/permissions'
import { noticeTarget, UUID } from './helpers'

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

// The page of a notice's record. An adjustment, a payment action and a move first ask the backend for
// the invoice or room they belong to, which rechecks the student's access.
export async function findPage(target: NoticeTarget): Promise<string | null> {
  if (!UUID.test(target.recordRef)) return noticeTarget(target)
  switch (target.recordType) {
    case 'ADJUSTMENT': {
      const { invoiceId } = await request<{ invoiceId: string }>(`/api/me/adjustments/${target.recordRef}/invoice`)
      return paths.myInvoice(invoiceId)
    }
    case 'PAYMENT_ACTION': {
      const effects = await request<{ invoiceId: string; effect: 'CREDITED' | 'REVERSED' }[]>(`/api/me/payment-actions/${target.recordRef}/invoices`)
      return paths.myInvoice((effects.find((e) => e.effect === 'CREDITED') ?? effects[0]).invoiceId)
    }
    case 'RESIDENCY_EVENT': {
      const { id } = await request<{ id: string }>(`/api/me/residency-events/${target.recordRef}/room-assignment`)
      return paths.myAssignment(id)
    }
    default:
      return noticeTarget(target)
  }
}

export const markRead = (id: string) => request<void>(`/api/me/notices/${id}/read`, { method: 'POST' })

export function usePreference() {
  return useQuery({
    queryKey: noticeKeys.preference,
    queryFn: () => request<NotificationPreference>('/api/me/notification-preference'),
  })
}

export const savePreference = (businessEmails: boolean) =>
  request<NotificationPreference>('/api/me/notification-preference', { method: 'PUT', body: { businessEmails } })

// Failed emails of a team

export const failureKeys = { all: ['notice-failures'] as const }

export function useFailures(team: NoticeTeam, page: number) {
  return useQuery({
    queryKey: [...failureKeys.all, team, page],
    queryFn: () => request<Page<NoticeFailure>>('/api/notice-failures', { query: { team, page, size: 20 } }),
  })
}

export const retryFailure = (deliveryId: string) => request<NoticeFailureRetry>(`/api/notice-failures/${deliveryId}/retry`, { method: 'POST' })
