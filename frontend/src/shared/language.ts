import { useSyncExternalStore } from 'react'

// The interface language (S1-F11). Only the code `vi` or `en` is stored, never a credential
// (AC-S1-F11-001-02, Principle X).
export type Language = 'vi' | 'en'

const KEY = 'dms.lang'
const listeners = new Set<() => void>()

function stored(): Language {
  try {
    return localStorage.getItem(KEY) === 'en' ? 'en' : 'vi'
  } catch {
    return 'vi'
  }
}

let current: Language = stored()
document.documentElement.lang = current

export function getLanguage(): Language {
  return current
}

export function setLanguage(next: Language) {
  if (next === current) return
  current = next
  try {
    localStorage.setItem(KEY, next)
  } catch {
    // storage blocked: the choice lasts for this page only
  }
  document.documentElement.lang = next
  listeners.forEach((listener) => listener())
}

// Test helper: back to the stored value (or Vietnamese).
export function reloadLanguage() {
  current = stored()
  document.documentElement.lang = current
  listeners.forEach((listener) => listener())
}

export function subscribeLanguage(listener: () => void) {
  listeners.add(listener)
  return () => listeners.delete(listener)
}

export function useLanguage(): Language {
  return useSyncExternalStore(subscribeLanguage, getLanguage, getLanguage)
}
