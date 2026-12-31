import { QueryClientProvider } from '@tanstack/react-query'
import { render } from '@testing-library/react'
import { MemoryRouter, useLocation } from 'react-router'
import { financePages, staffPages, studentPages } from '../app/pageGroups'
import { createQueryClient } from '../app/queryClient'
import { AppRoutes } from '../app/routes'
import { AuthProvider } from '../features/auth/AuthProvider'

// Every page is here before the first test, as after the idle download. src/app/lazyPages.test.tsx
// covers pages that are not here yet.
await Promise.all([studentPages, staffPages, financePages].map((group) => group.load()))

let currentLocation = ''

function LocationSpy() {
  const location = useLocation()
  currentLocation = location.pathname + location.search
  return null
}

// The whole app (routes, guards, auth) at one path, backed by the MSW mocks.
export function renderApp(path: string) {
  const queryClient = createQueryClient()
  const result = render(
    <QueryClientProvider client={queryClient}>
      <MemoryRouter initialEntries={[path]}>
        <AuthProvider>
          <AppRoutes />
          <LocationSpy />
        </AuthProvider>
      </MemoryRouter>
    </QueryClientProvider>,
  )
  return { ...result, queryClient, location: () => currentLocation }
}
