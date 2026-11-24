import { QueryClient } from '@tanstack/react-query'

// No refetch on window focus or reconnect: the client sends no request the user did not ask for,
// except the start-up `Me` check, which is marked as background (AC-S1-F06-005-05).
export function createQueryClient() {
  return new QueryClient({
    defaultOptions: {
      queries: { retry: false, refetchOnWindowFocus: false, refetchOnReconnect: false },
    },
  })
}
