import { getLanguage } from '../../shared/language'

// The backend's pattern for prices and register values: 12 integer and 6 fraction digits, zero allowed.
export const DECIMAL = /^(?:0|[1-9]\d{0,11})(?:\.\d{1,6})?$/

// A month sent as YYYY-MM-01: 12/2026, or Dec 2026.
export function monthText(date: string): string {
  const [year, month] = date.split('-')
  if (getLanguage() !== 'en') return `${month}/${year}`
  return `${new Intl.DateTimeFormat('en-GB', { month: 'short', timeZone: 'UTC' }).format(new Date(`${date}T00:00:00Z`))} ${year}`
}

export const meterUnit = { ELECTRICITY: 'kWh', WATER: 'm3' } as const
