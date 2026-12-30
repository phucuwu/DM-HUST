import { useQuery } from '@tanstack/react-query'
import { useEffect, useRef, useState } from 'react'
import { request } from '../../api/client'
import type { GoogleIdentity } from '../../api/types'
import { redirect } from './redirect'

export const googleKey = ['google-identity'] as const

export const useGoogleIdentity = () =>
  useQuery({ queryKey: googleKey, queryFn: () => request<GoogleIdentity>('/api/me/google-identity') })

interface Authorization {
  authorizationUrl: string
}

export const startGoogleSignIn = () => request<Authorization>('/api/auth/google/sign-in-requests', { method: 'POST', skipRefresh: true })
export const startGoogleLink = () => request<Authorization>('/api/me/google-identity/link-requests', { method: 'POST' })

// Sends one start request and leaves for the returned address; `busy` stays on while leaving.
export function useGoogleStart(start: () => Promise<Authorization>, onRefused: (cause: unknown) => void) {
  const [busy, setBusy] = useState(false)
  const busyRef = useRef(false)
  const release = () => {
    busyRef.current = false
    setBusy(false)
  }

  // Coming back with the browser's back button restores the page as it was left.
  useEffect(() => {
    const restored = (event: PageTransitionEvent) => {
      if (event.persisted) release()
    }
    window.addEventListener('pageshow', restored)
    return () => window.removeEventListener('pageshow', restored)
  }, [])

  const go = async () => {
    if (busyRef.current) return
    busyRef.current = true
    setBusy(true)
    try {
      redirect.to((await start()).authorizationUrl)
    } catch (cause) {
      release()
      onRefused(cause)
    }
  }

  return { busy, go: () => void go() }
}
