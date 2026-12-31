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

function show(next: Language) {
  current = next
  document.documentElement.lang = next
  listeners.forEach((listener) => listener())
}

// For the next page load.
export function saveLanguage(next: Language) {
  try {
    localStorage.setItem(KEY, next)
  } catch {
    // storage blocked: the choice lasts for this page only
  }
}

// The app switches with `chooseLanguage` (messages.ts), which first makes sure the texts are here.
export function setLanguage(next: Language) {
  if (next === current) return
  saveLanguage(next)
  show(next)
}

// The saved English cannot be downloaded now: this page is Vietnamese, the saved choice stays.
export function showVietnameseForNow() {
  show('vi')
}

// Test helper: back to the stored value (or Vietnamese).
export function reloadLanguage() {
  show(stored())
}

export function subscribeLanguage(listener: () => void) {
  listeners.add(listener)
  return () => listeners.delete(listener)
}

export function useLanguage(): Language {
  return useSyncExternalStore(subscribeLanguage, getLanguage, getLanguage)
}
