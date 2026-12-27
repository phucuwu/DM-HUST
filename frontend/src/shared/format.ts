import { getLanguage, type Language } from './language'

// Business timezone is Asia/Ho_Chi_Minh (constitution V). Vietnamese: 25/11/2026,
// English: 25 Nov 2026 (AC-S1-F11-001-03).
const locales = { vi: 'vi-VN', en: 'en-GB' }
const dateFormats: Partial<Record<Language, Intl.DateTimeFormat>> = {}
const longDateFormats: Partial<Record<Language, Intl.DateTimeFormat>> = {}

export function formatDate(iso: string): string {
  const lang = getLanguage()
  dateFormats[lang] ??= new Intl.DateTimeFormat(locales[lang], {
    day: lang === 'vi' ? '2-digit' : 'numeric',
    month: lang === 'vi' ? '2-digit' : 'short',
    year: 'numeric',
    timeZone: 'Asia/Ho_Chi_Minh',
  })
  return dateFormats[lang].format(new Date(iso))
}

// Today on the home banner: "Thứ Năm, 26 tháng 11, 2026" / "Thursday 26 November 2026".
export function formatLongDate(date: Date): string {
  const lang = getLanguage()
  longDateFormats[lang] ??= new Intl.DateTimeFormat(locales[lang], {
    weekday: 'long',
    day: 'numeric',
    month: 'long',
    year: 'numeric',
    timeZone: 'Asia/Ho_Chi_Minh',
  })
  const text = longDateFormats[lang].format(date)
  return text.charAt(0).toUpperCase() + text.slice(1)
}

// Money in VND: 350.000 đ / 350,000 VND.
export function formatMoney(value: number): string {
  return getLanguage() === 'en'
    ? `${new Intl.NumberFormat('en-GB').format(value)} VND`
    : `${new Intl.NumberFormat('vi-VN').format(value)} đ`
}
