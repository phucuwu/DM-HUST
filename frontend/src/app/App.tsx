import { QueryClientProvider } from '@tanstack/react-query'
import { useState } from 'react'
import { BrowserRouter } from 'react-router'
import { AuthProvider } from '../features/auth/AuthProvider'
import { PrefetchPages } from './PrefetchPages'
import { createQueryClient } from './queryClient'
import { AppRoutes } from './routes'

export function App() {
  const [queryClient] = useState(createQueryClient)

  return (
    <QueryClientProvider client={queryClient}>
      <BrowserRouter>
        <AuthProvider>
          <AppRoutes />
          <PrefetchPages />
        </AuthProvider>
      </BrowserRouter>
    </QueryClientProvider>
  )
}
