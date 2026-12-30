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

type Path = string[]

const valueAt = (root: unknown, path: Path): unknown =>
  path.reduce<unknown>((node, key) => (node as Record<string, unknown> | undefined)?.[key], root)

// Texts produced by a function (with their arguments), so `localize` can produce them again in
// the other language.
const produced = new Map<string, { path: Path; args: unknown[] }>()

const proxies = new Map<string, object>()

function liveAt(path: Path): object {
  const id = path.join('.')
  const cached = proxies.get(id)
  if (cached) return cached
  const now = () => valueAt(dictionary(), path) as object
  const proxy = new Proxy(valueAt(vi, path) as object, {
    get: (_, prop) => {
      const value = Reflect.get(now(), prop)
      if (typeof prop !== 'string') return value
      if (typeof value === 'function') {
        return (...args: unknown[]) => {
          const out = (value as (...a: unknown[]) => unknown)(...args)
          if (typeof out === 'string') produced.set(out, { path: [...path, prop], args })
          return out
        }
      }
      if (value && typeof value === 'object') return liveAt([...path, prop])
      return value
    },
    has: (_, prop) => Reflect.has(now(), prop),
    ownKeys: () => Reflect.ownKeys(now()),
    getOwnPropertyDescriptor: (_, prop) => {
      const descriptor = Reflect.getOwnPropertyDescriptor(now(), prop)
      return descriptor && { ...descriptor, configurable: true }
    },
  })
  proxies.set(id, proxy)
  return proxy
}

const live = <K extends keyof Dictionary>(key: K) => liveAt([key]) as Dictionary[K]

// Every fixed text of both languages, mapped back to its key.
const keyOf = new Map<string, Path>()
function index(node: unknown, path: Path) {
  if (typeof node === 'string') {
    if (!keyOf.has(node)) keyOf.set(node, path)
  } else if (node && typeof node === 'object') {
    for (const [key, child] of Object.entries(node)) index(child, [...path, key])
  }
}
index(vi, [])
index(en, [])

// A text kept in component state (an error, a notice) in the language that was current when it
// was set, shown in the current language (AC-S1-F11-001-03). Other text is returned as is.
export function localize<T>(value: T): T | string {
  if (typeof value !== 'string') return value
  const call = produced.get(value)
  if (call) {
    const fn = valueAt(dictionary(), call.path)
    if (typeof fn === 'function') return String((fn as (...a: unknown[]) => unknown)(...call.args))
  }
  const path = keyOf.get(value)
  if (path) {
    const current = valueAt(dictionary(), path)
    if (typeof current === 'string') return current
  }
  return value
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
export const applicationStatusLabel = live('applicationStatusLabel')
export const appealStatusLabel = live('appealStatusLabel')
export const intakeStatusLabel = live('intakeStatusLabel')
export const applications = live('applications')

// One text per error code; server `message` text is never shown (S1-F06 FR-003).
export function messageFor(code: string): string {
  const d = dictionary()
  return d.errorText[code] ?? d.housingErrorText[code] ?? d.genericError
}

export const languageName = (lang: 'vi' | 'en') => dictionaries[lang].languageName
export const languageLabel = () => dictionary().languageLabel
