import { accounts, type MockAccount } from './fixtures'
import { resetAccountData } from './accounts'
import { resetFinance } from './finance'
import { resetApplications } from './applications'
import { resetHousing } from './housing'
import { resetNotices } from './notices'
import { resetPayments } from './payments'
import { resetProfiles } from './profiles'
import { resetResidency } from './residency'

// In-memory backend state for MSW. Tests change it through these helpers.
interface MockState {
  session: string | null
  accessValid: boolean
  refreshValid: boolean
  refreshCalls: number
  failLogout: boolean
  extraAccounts: MockAccount[]
}

const initial = (): MockState => ({
  session: null,
  accessValid: true,
  refreshValid: true,
  refreshCalls: 0,
  failLogout: false,
  extraAccounts: [],
})

export const mockState: MockState = initial()

const original = accounts.map((a) => JSON.stringify(a))

export function resetMockState() {
  Object.assign(mockState, initial())
  accounts.forEach((account, i) => {
    const copy = JSON.parse(original[i]) as MockAccount
    Object.assign(account.me, copy.me)
    if (account.home && copy.home) Object.assign(account.home, copy.home)
  })
  resetAccountData()
  resetProfiles()
  resetHousing()
  resetApplications()
  resetResidency()
  resetNotices()
  resetFinance()
  resetPayments()
}

export function findAccount(email: string): MockAccount | undefined {
  const key = email.trim().toLowerCase()
  return [...accounts, ...mockState.extraAccounts].find((a) => a.me.email.toLowerCase() === key)
}

export function findById(accountId: string): MockAccount | undefined {
  return [...accounts, ...mockState.extraAccounts].find((a) => a.me.accountId === accountId)
}

export function currentAccount(): MockAccount | undefined {
  return mockState.session ? findAccount(mockState.session) : undefined
}

// Test helper: start already signed in.
export function signInAs(email: string) {
  mockState.session = email
  mockState.accessValid = true
  mockState.refreshValid = true
}
