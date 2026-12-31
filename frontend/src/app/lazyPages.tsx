import { useEffect, useRef, useState, type ComponentType } from 'react'
import { text } from '../shared/messages'
import { ErrorState } from '../shared/ui/ErrorState'
import { LoadingState } from '../shared/ui/LoadingState'
import { cancelReload, reloadPage, shouldReload } from '../shared/newBuild'
import type { PageGroup } from './pageGroups'

export const SPINNER_DELAY_MS = 150
export const DOWNLOAD_TIMEOUT_MS = 15_000

// One page of a group. It renders at once when the group is here, like a page of the entry script.
// This is not React.lazy with Suspense: React keeps a shown fallback for 300 ms even when the
// download takes 20 ms, and React.lazy never asks again after a failure.
export function LazyPage<Pages extends Record<keyof Pages, ComponentType>>({ group, name }: { group: PageGroup<Pages>; name: keyof Pages & string }) {
  const [, setReady] = useState(0)
  const Page: ComponentType | undefined = group.pages?.[name]
  return Page ? <Page /> : <Download key={name} load={group.load} onReady={() => setReady((n) => n + 1)} />
}

// In place of the page, inside the shell. A quick download shows no spinner.
function Download({ load, onReady }: { load: () => Promise<void>; onReady: () => void }) {
  const [state, setState] = useState<'started' | 'slow' | 'failed'>('started')
  const [attempt, setAttempt] = useState(0)
  const ready = useRef(onReady)
  ready.current = onReady

  useEffect(() => {
    let shown = true
    let reloading: ReturnType<typeof setTimeout> | undefined
    const giveUp = async () => {
      clearTimeout(deadline)
      const reload = await shouldReload(attempt > 0)
      if (!shown) return
      if (!reload) return setState('failed')
      reloadPage()
      reloading = setTimeout(() => {
        reloading = undefined
        cancelReload()
        setState('failed')
      }, DOWNLOAD_TIMEOUT_MS)
    }
    const spinner = setTimeout(() => setState((now) => (now === 'started' ? 'slow' : now)), SPINNER_DELAY_MS)
    const deadline = setTimeout(() => void giveUp(), DOWNLOAD_TIMEOUT_MS)
    load().then(() => shown && ready.current(), giveUp)
    return () => {
      shown = false
      if (reloading) {
        clearTimeout(reloading)
        cancelReload() // the user moved on and may be typing
      }
      clearTimeout(spinner)
      clearTimeout(deadline)
    }
  }, [load, attempt])

  if (state === 'started') return null
  if (state === 'slow') return <LoadingState />
  const retry = () => {
    setState('slow')
    setAttempt((n) => n + 1)
  }
  return <ErrorState title={text.pageLoadFailed} detail={text.home.loadFailedDetail} onRetry={retry} />
}
