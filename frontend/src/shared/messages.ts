import { getLanguage, subscribeLanguage, type Language } from './language'
import { en } from './messages.en'
import { vi } from './messages.vi'

// Live plain-object views of the texts in the current language (S1-F11). On language change the
// existing objects are updated in place, so reads are direct property accesses (no Proxy) and even
// destructured or cached references stay current. The app re-renders when the language changes
// (routes.tsx), so every text is read again.

// Same keys as Vietnamese, with any string allowed: a missing English text fails `tsc` (FR-001).
type Widen<T> = T extends string
  ? string
  : T extends (...args: infer A) => infer R
    ? (...args: A) => Widen<R>
    : T extends object
      ? { [K in keyof T]: Widen<T[K]> }
      : T

export type Dictionary = Widen<typeof vi>

const dictionaries: Record<Language, Dictionary> = { vi, en }

type AnyFn = (...args: unknown[]) => unknown

interface StringBinding {
  target: Record<string, unknown>
  key: string
  vi: string
  en: string
}

interface ProducedEntry {
  viFn: AnyFn
  enFn: AnyFn
  args: unknown[]
}

// Bound the dynamic-message cache so long sessions cannot grow without limit or retain old user
// strings indefinitely. Active screens render far fewer than 256 distinct dynamic messages at once.
export const MAX_PRODUCED_MESSAGES = 256

// Recent texts produced by a function (with their arguments), so `localize` can render them again
// in the other language. Cleared on sign-out and session expiry so user strings are not kept.
const produced = new Map<string, ProducedEntry>()

function recordProduced(out: string, viFn: AnyFn, enFn: AnyFn, args: unknown[]) {
  if (produced.has(out)) {
    produced.delete(out)
  } else if (produced.size >= MAX_PRODUCED_MESSAGES) {
    const oldest = produced.keys().next().value
    if (oldest !== undefined) produced.delete(oldest)
  }
  produced.set(out, { viFn, enFn, args })
}

export function clearLocalizedMessages() {
  produced.clear()
}

let currentLang: Language = getLanguage()
const stringBindings: StringBinding[] = []

function wrapFunction(viFn: AnyFn, enFn: AnyFn): AnyFn {
  return (...args: unknown[]) => {
    const out = (currentLang === 'en' ? enFn : viFn)(...args)
    if (typeof out === 'string') recordProduced(out, viFn, enFn, args)
    return out
  }
}

function buildLive(viNode: unknown, enNode: unknown): unknown {
  if (typeof viNode === 'function' && typeof enNode === 'function') {
    return wrapFunction(viNode as AnyFn, enNode as AnyFn)
  }
  if (viNode && typeof viNode === 'object') {
    // Shallow-clone via spread so V8 keeps fast hidden-class properties instead of dictionary mode.
    const target: Record<string, unknown> = { ...(viNode as Record<string, unknown>) }
    const enRecord = (enNode && typeof enNode === 'object' ? enNode : {}) as Record<string, unknown>
    for (const [key, viVal] of Object.entries(viNode)) {
      const enVal = enRecord[key]
      if (typeof viVal === 'string') {
        const enText = typeof enVal === 'string' ? enVal : viVal
        stringBindings.push({ target, key, vi: viVal, en: enText })
        target[key] = currentLang === 'en' ? enText : viVal
      } else {
        target[key] = buildLive(viVal, enVal)
      }
    }
    return target
  }
  return viNode
}

const root = buildLive(vi, en) as Dictionary

// Every fixed text of both languages, mapped directly to its Vietnamese and English pair.
// Vietnamese is indexed first, matching the previous `keyOf` precedence on shared strings.
const staticByText = new Map<string, StringBinding>()
for (let i = 0; i < stringBindings.length; i++) {
  const binding = stringBindings[i]
  if (!staticByText.has(binding.vi)) staticByText.set(binding.vi, binding)
}
for (let i = 0; i < stringBindings.length; i++) {
  const binding = stringBindings[i]
  if (!staticByText.has(binding.en)) staticByText.set(binding.en, binding)
}

function syncLanguage() {
  const next = getLanguage()
  if (next === currentLang) return
  currentLang = next
  for (let i = 0; i < stringBindings.length; i++) {
    const binding = stringBindings[i]
    binding.target[binding.key] = next === 'en' ? binding.en : binding.vi
  }
}

subscribeLanguage(syncLanguage)

// A text kept in component state (an error, a notice) in the language that was current when it
// was set, shown in the current language (AC-S1-F11-001-03). Other text is returned as is.
export function localize<T>(value: T): T | string {
  if (typeof value !== 'string') return value
  const entry = produced.get(value)
  if (entry) {
    // Refresh recency so messages currently displayed are not evicted by unrelated churn.
    produced.delete(value)
    produced.set(value, entry)
    return String((currentLang === 'en' ? entry.enFn : entry.viFn)(...entry.args))
  }
  const pair = staticByText.get(value)
  if (pair) return currentLang === 'en' ? pair.en : pair.vi
  return value
}

export const roleLabel = root.roleLabel
export const profileStatusLabel = root.profileStatusLabel
export const errorText = root.errorText
export const fieldErrorText = root.fieldErrorText
export const text = root.text
export const enrollmentLabel = root.enrollmentLabel
export const genderLabel = root.genderLabel
export const accountArea = root.accountArea
export const accountStatusLabel = root.accountStatusLabel
export const requestStatusLabel = root.requestStatusLabel
export const fieldLabel = root.fieldLabel
export const historyEventLabel = root.historyEventLabel
export const actorRoleLabel = root.actorRoleLabel
export const pages = root.pages
export const recordStatusLabel = root.recordStatusLabel
export const roomStatusLabel = root.roomStatusLabel
export const occupancyStatusLabel = root.occupancyStatusLabel
export const housingErrorText = root.housingErrorText
export const housing = root.housing
export const applicationStatusLabel = root.applicationStatusLabel
export const appealStatusLabel = root.appealStatusLabel
export const intakeStatusLabel = root.intakeStatusLabel
export const applications = root.applications
export const residency = root.residency
export const notices = root.notices
export const finance = root.finance
export const invoices = root.invoices
export const payments = root.payments

// One text per error code; server `message` text is never shown (S1-F06 FR-003).
export function messageFor(code: string): string {
  const d = dictionaries[currentLang]
  return d.errorText[code] ?? d.housingErrorText[code] ?? d.genericError
}

// The text for one VALIDATION_FAILED detail code; the generic field text when it has none.
export function fieldMessage(code: string): string {
  const d = dictionaries[currentLang]
  return d.fieldErrorText[code] ?? d.housingErrorText[code] ?? d.text.form.fieldInvalid
}

// The text of a VALIDATION_FAILED detail on the account forms.
export function accountDetail(code: string): string {
  return (dictionaries[currentLang].accountArea.details as Record<string, string>)[code] ?? fieldMessage(code)
}

export const languageName = (lang: Language) => dictionaries[lang].languageName
export const languageLabel = () => dictionaries[currentLang].languageLabel
