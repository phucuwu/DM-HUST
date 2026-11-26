import { getLanguage } from './language'
import { en } from './messages.en'
import { vi } from './messages.vi'

// Live views of the texts in the current language (S1-F11). Components import these names as
// before; each property read returns the current language's value. The app re-renders when the
// language changes (routes.tsx), so every text is read again.

// Same keys as Vietnamese, with any string allowed: a missing English text fails `tsc` (FR-001).
type Widen<T> = T extends string
  ? string
  : T extends (...args: infer A) => infer R
    ? (...args: A) => Widen<R>
    : T extends object
      ? { [K in keyof T]: Widen<T[K]> }
      : T

export type Dictionary = Widen<typeof vi>

const dictionaries: Record<'vi' | 'en', Dictionary> = { vi, en }

const dictionary = () => dictionaries[getLanguage()]

function live<K extends keyof Dictionary>(key: K): Dictionary[K] {
  const target = vi[key] as object
  const now = () => dictionary()[key] as object
  return new Proxy(target, {
    get: (_, prop) => Reflect.get(now(), prop),
    has: (_, prop) => Reflect.has(now(), prop),
    ownKeys: () => Reflect.ownKeys(now()),
    getOwnPropertyDescriptor: (_, prop) => {
      const descriptor = Reflect.getOwnPropertyDescriptor(now(), prop)
      return descriptor && { ...descriptor, configurable: true }
    },
  }) as Dictionary[K]
}

export const roleLabel = live('roleLabel')
export const profileStatusLabel = live('profileStatusLabel')
export const errorText = live('errorText')
export const text = live('text')
export const enrollmentLabel = live('enrollmentLabel')
export const genderLabel = live('genderLabel')
export const accountStatusLabel = live('accountStatusLabel')
export const requestStatusLabel = live('requestStatusLabel')
export const fieldLabel = live('fieldLabel')
export const historyEventLabel = live('historyEventLabel')
export const actorRoleLabel = live('actorRoleLabel')
export const pages = live('pages')
export const recordStatusLabel = live('recordStatusLabel')
export const roomStatusLabel = live('roomStatusLabel')
export const occupancyStatusLabel = live('occupancyStatusLabel')
export const housingErrorText = live('housingErrorText')
export const housing = live('housing')

// One text per error code; server `message` text is never shown (S1-F06 FR-003).
export function messageFor(code: string): string {
  const d = dictionary()
  return d.errorText[code] ?? d.housingErrorText[code] ?? d.genericError
}

export const languageName = (lang: 'vi' | 'en') => dictionaries[lang].languageName
export const languageLabel = () => dictionary().languageLabel
