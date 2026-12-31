import { useIsFetching } from '@tanstack/react-query'
import { useEffect, useRef } from 'react'
import { useAuth } from '../features/auth/useAuth'
import { groupsFor } from './pageGroups'

// Long enough for the page on screen to start its own requests first.
const IDLE_MS = 50

// Downloads the visitor's page groups before a click asks for them. They start once the page on
// screen has its data: starting next to that data made the accommodation home table 0.1 s later on
// slow 4G. They start at once when a pointer or the focus reaches a link, because the user is about
// to leave that page. A failure stays silent here: opening the page asks again and reports it.
export function PrefetchPages() {
  const auth = useAuth()
  const latest = useRef(auth)
  latest.current = auth
  const idle = useIsFetching() === 0

  useEffect(() => {
    if (!idle) return
    const timer = setTimeout(() => {
      const [first, ...others] = groupsFor(latest.current)
      const loadOthers = () => others.forEach((group) => group.load().catch(() => {}))
      first?.load().then(loadOthers, loadOthers)
    }, IDLE_MS)
    return () => clearTimeout(timer)
  }, [idle, auth.status])

  useEffect(() => {
    const onIntent = (event: Event) => {
      if (event.target instanceof Element && event.target.closest('a[href^="/"]')) {
        groupsFor(latest.current).forEach((group) => group.load().catch(() => {}))
      }
    }
    // A touch also sends pointerover, before the click.
    document.addEventListener('pointerover', onIntent)
    document.addEventListener('focusin', onIntent)
    return () => {
      document.removeEventListener('pointerover', onIntent)
      document.removeEventListener('focusin', onIntent)
    }
  }, [])

  return null
}
