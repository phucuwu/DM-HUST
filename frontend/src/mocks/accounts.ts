import { BUILDING_B5, BUILDING_B6 } from './housing'

// Data behind the S2-F25 mock routes. Test values only.
export const LINK_TOKEN = 'mock-link-usable'
export const DEAD_LINK_TOKEN = 'mock-link-unusable'
export const RATE_LIMITED_EMAIL = 'nhieu.lan@sis.hust.edu.vn'
export const COMMON_PASSWORD = 'password123'
export const GOOGLE_AUTH_URL = 'https://accounts.google.example/authorize?state=mock'

export interface AccountData {
  inactive: Set<string>
  buildings: Map<string, string[]>
  usedTokens: Set<string>
  google: { available: boolean; linkedAt: string | null }
}

export const accountData = {} as AccountData

export function resetAccountData() {
  accountData.inactive = new Set()
  accountData.buildings = new Map([
    ['b2e1d3c5-0002-4000-8000-000000000102', [BUILDING_B5]],
    ['b2e1d3c5-0006-4000-8000-000000000106', [BUILDING_B5, BUILDING_B6]],
  ])
  accountData.usedTokens = new Set()
  accountData.google = { available: true, linkedAt: null }
}

resetAccountData()
