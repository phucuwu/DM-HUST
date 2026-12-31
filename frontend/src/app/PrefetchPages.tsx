import { useIsFetching } from '@tanstack/react-query'
import { useEffect, useRef } from 'react'
import { useAuth } from '../features/auth/useAuth'
import { groupsFor } from './pageGroups'

const IDLE_MS = 500

// Downloads the visitor's page groups before a click asks for them. The first one starts as soon as
// the account is known, next to the data of the page on screen, because people click the menu right
// after home appears. The others wait until that data is here. A failure stays silent here: opening
// the page asks again and reports it.
export function PrefetchPages() {
  const auth = useAuth()
  const latest = useRef(auth)
  latest.current = auth
  const idle = useIsFetching() === 0

  useEffect(() => {
    groupsFor(latest.current)[0]?.load().catch(() => {})
  }, [auth.status])

  useEffect(() => {
    if (!idle) return
    const timer = setTimeout(() => groupsFor(latest.current).forEach((group) => group.load().catch(() => {})), IDLE_MS)
    return () => clearTimeout(timer)
  }, [idle, auth.status])

  return null
}
