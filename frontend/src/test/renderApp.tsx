import { QueryClientProvider } from '@tanstack/react-query'
import { render } from '@testing-library/react'
import { MemoryRouter, useLocation } from 'react-router'
import { createQueryClient } from '../app/queryClient'
import { AppRoutes } from '../app/routes'
import { AuthProvider } from '../features/auth/AuthProvider'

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
