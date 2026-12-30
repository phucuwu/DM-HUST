import { useRef } from 'react'
import { isRetryable } from './errors'

export interface Ids {
  requestId: string
  // For commands that also need a sourceCorrectionId.
  correctionId: string
}

// One requestId per body (FR-002). It is kept only while the outcome is open, so a retry of the same
// body is a replay, and any other body or a settled command gets a new one.
export function useRequestId() {
  const kept = useRef<(Ids & { key: string }) | null>(null)
  return async function run<T>(body: unknown, send: (ids: Ids) => Promise<T>): Promise<T> {
    const key = JSON.stringify(body)
    if (kept.current?.key !== key) kept.current = { key, requestId: crypto.randomUUID(), correctionId: crypto.randomUUID() }
    const ids = kept.current
    try {
      const result = await send(ids)
      kept.current = null
      return result
    } catch (cause) {
      if (!isRetryable(cause)) kept.current = null
      throw cause
    }
  }
}
