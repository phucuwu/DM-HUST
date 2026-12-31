import type { AuthState } from '../features/auth/authContext'

// The pages behind sign-in are downloaded in three groups after the entry script. Sign-in,
// registration, password recovery, Google and the home pages stay in the entry script.

export interface PageGroup<Pages> {
  pages?: Pages
  load: () => Promise<void>
}

export function pageGroup<Pages>(importPages: () => Promise<Pages>): PageGroup<Pages> {
  let loading: Promise<void> | undefined
  const group: PageGroup<Pages> = {
    load() {
      loading ??= importPages().then(
        (pages) => {
          group.pages = pages
        },
        (error: unknown) => {
          loading = undefined // the next call asks again
          throw error
        },
      )
      return loading
    },
  }
  return group
}

export const studentPages = pageGroup(() => import('./pages/student'))
export const staffPages = pageGroup(() => import('./pages/staff'))
export const financePages = pageGroup(() => import('./pages/finance'))

// The groups this visitor may need next. Signed out: most accounts are students, and a new one goes
// from sign-in straight to the profile page.
export function groupsFor(auth: AuthState): PageGroup<unknown>[] {
  if (auth.status === 'signedOut') return [studentPages]
  if (auth.status !== 'signedIn') return []
  if (auth.user.classification === 'STUDENT') return [studentPages]
  return auth.user.roles.includes('FINANCE_STAFF') ? [financePages, staffPages] : [staffPages]
}
