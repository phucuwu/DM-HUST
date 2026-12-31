import { expect, it } from 'vitest'
import { formatDate, formatLongDate } from './format'
import { setLanguage } from './language'

it('AC-S1-F11-001-03 keeps both date styles on Vietnam time across language switches', () => {
  const midnight = '2026-11-25T17:00:00Z'
  setLanguage('vi')
  expect(formatDate('2026-11-25T16:59:59Z')).toBe('25/11/2026')
  expect(formatLongDate(new Date(midnight))).toBe('Thứ Năm, 26 tháng 11, 2026')
  setLanguage('en')
  expect(formatDate(midnight)).toBe('26 Nov 2026')
  expect(formatLongDate(new Date(midnight))).toMatch(/^Thursday,? 26 November 2026$/)
  setLanguage('vi')
  expect(formatDate(midnight)).toBe('26/11/2026')
})
