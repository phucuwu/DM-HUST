import { useQuery } from '@tanstack/react-query'
import { request } from '../../api/client'
import type { NoticeInbox } from '../../api/types'
import { gateFor } from '../auth/permissions'
import { useCurrentUser } from '../auth/useAuth'
import { noticeKeys } from './api'

// The number beside "Thông báo". It asks by itself, so it is always a background request and
// never keeps the session alive.
export function useUnreadCount(): number {
  const user = useCurrentUser()
  const enabled = user.classification === 'STUDENT' && gateFor(user) === null
  const query = useQuery({
    queryKey: noticeKeys.unread,
    queryFn: () => request<NoticeInbox>('/api/me/notices', { query: { page: 0, size: 1 }, background: true, noGateEvent: true }),
    enabled,
    refetchInterval: 60_000,
    refetchIntervalInBackground: false,
  })
  return enabled && !query.isError ? (query.data?.unreadCount ?? 0) : 0
}
