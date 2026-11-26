import { getLanguage } from './language'

// Business timezone is Asia/Ho_Chi_Minh (constitution V). Vietnamese: 25/11/2026,
// English: 25 Nov 2026 (AC-S1-F11-001-03).
const dateFormats = {
  vi: new Intl.DateTimeFormat('vi-VN', { day: '2-digit', month: '2-digit', year: 'numeric', timeZone: 'Asia/Ho_Chi_Minh' }),
  en: new Intl.DateTimeFormat('en-GB', { day: 'numeric', month: 'short', year: 'numeric', timeZone: 'Asia/Ho_Chi_Minh' }),
}

export function formatDate(iso: string): string {
  return dateFormats[getLanguage()].format(new Date(iso))
}

// Money in VND: 350.000 đ / 350,000 VND.
export function formatMoney(value: number): string {
  return getLanguage() === 'en'
    ? `${new Intl.NumberFormat('en-GB').format(value)} VND`
    : `${new Intl.NumberFormat('vi-VN').format(value)} đ`
}
