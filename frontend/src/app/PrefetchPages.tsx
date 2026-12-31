import { useIsFetching } from '@tanstack/react-query'
import { useEffect, useRef } from 'react'
import { useAuth } from '../features/auth/useAuth'
import { groupsFor } from './pageGroups'

const IDLE_MS = 500

// Downloads the visitor's page groups once the page on screen has its data, so the next click does
// not wait. A failure stays silent here: opening the page asks again and reports it.
export function PrefetchPages() {
  const auth = useAuth()
  const latest = useRef(auth)
  latest.current = auth
  const idle = useIsFetching() === 0
  useEffect(() => {
    if (!idle) return
    const timer = setTimeout(() => groupsFor(latest.current).forEach((group) => group.load().catch(() => {})), IDLE_MS)
    return () => clearTimeout(timer)
  }, [idle, auth.status])
  return null
}
