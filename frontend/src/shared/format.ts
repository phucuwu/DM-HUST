import { getLanguage, type Language } from './language'

// Building a formatter is slow, so each one is built when a page first needs it.
function perLanguage(build: Record<Language, () => Intl.DateTimeFormat>): () => Intl.DateTimeFormat {
  const built: Partial<Record<Language, Intl.DateTimeFormat>> = {}
  return () => {
    const language = getLanguage()
    return (built[language] ??= build[language]())
  }
}

// Business timezone is Asia/Ho_Chi_Minh (constitution V). Vietnamese: 25/11/2026,
// English: 25 Nov 2026 (AC-S1-F11-001-03).
const dateFormat = perLanguage({
  vi: () => new Intl.DateTimeFormat('vi-VN', { day: '2-digit', month: '2-digit', year: 'numeric', timeZone: 'Asia/Ho_Chi_Minh' }),
  en: () => new Intl.DateTimeFormat('en-GB', { day: 'numeric', month: 'short', year: 'numeric', timeZone: 'Asia/Ho_Chi_Minh' }),
})

export function formatDate(iso: string): string {
  return dateFormat().format(new Date(iso))
}

const dateTimeFormat = perLanguage({
  vi: () => new Intl.DateTimeFormat('vi-VN', { day: '2-digit', month: '2-digit', year: 'numeric', hour: '2-digit', minute: '2-digit', timeZone: 'Asia/Ho_Chi_Minh' }),
  en: () => new Intl.DateTimeFormat('en-GB', { day: 'numeric', month: 'short', year: 'numeric', hour: '2-digit', minute: '2-digit', timeZone: 'Asia/Ho_Chi_Minh' }),
})

// An instant with its time, for deadlines: 17:00 25/11/2026 / 25 Nov 2026, 17:00.
export function formatDateTime(iso: string): string {
  return dateTimeFormat().format(new Date(iso))
}

// `datetime-local` inputs hold Vietnam time, which has no daylight saving (always +07:00).
export const toLocalInput = (iso: string) => new Date(Date.parse(iso) + 7 * 3_600_000).toISOString().slice(0, 16)
export const fromLocalInput = (value: string) => new Date(`${value}:00+07:00`).toISOString()

const longDateFormat = perLanguage({
  vi: () => new Intl.DateTimeFormat('vi-VN', { weekday: 'long', day: 'numeric', month: 'long', year: 'numeric', timeZone: 'Asia/Ho_Chi_Minh' }),
  en: () => new Intl.DateTimeFormat('en-GB', { weekday: 'long', day: 'numeric', month: 'long', year: 'numeric', timeZone: 'Asia/Ho_Chi_Minh' }),
})

// Today on the home banner: "Thứ Năm, 26 tháng 11, 2026" / "Thursday 26 November 2026".
export function formatLongDate(date: Date): string {
  const text = longDateFormat().format(date)
  return text.charAt(0).toUpperCase() + text.slice(1)
}

// Money in VND: 350.000 đ / 350,000 VND.
const moneyFormats = {
  vi: new Intl.NumberFormat('vi-VN'),
  en: new Intl.NumberFormat('en-GB'),
}

export function formatMoney(value: number): string {
  const language = getLanguage()
  return `${moneyFormats[language].format(value)} ${language === 'en' ? 'VND' : 'đ'}`
}

// A server amount or quantity: digits are grouped, never converted to a number.
export function formatDecimalText(value: string): string {
  const match = /^(-?)(\d+)(?:\.(\d+))?$/.exec(value)
  if (!match) return value
  const [, sign, whole, fraction] = match
  const language = getLanguage()
  const grouped = moneyFormats[language].format(BigInt(whole))
  return `${sign}${grouped}${fraction ? `${language === 'en' ? '.' : ','}${fraction}` : ''}`
}

export function formatVndText(value: string): string {
  return `${formatDecimalText(value)} ${getLanguage() === 'en' ? 'VND' : 'đ'}`
}
