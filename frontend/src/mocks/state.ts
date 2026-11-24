import { accounts, type MockAccount } from './fixtures'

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

export function resetMockState() {
  Object.assign(mockState, initial())
  for (const account of accounts) {
    if (account.me.email === 'binh.nt@ktx.hust.edu.vn') account.me.mustChangePassword = true
  }
}

export function findAccount(email: string): MockAccount | undefined {
  const key = email.trim().toLowerCase()
  return [...accounts, ...mockState.extraAccounts].find((a) => a.me.email.toLowerCase() === key)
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
