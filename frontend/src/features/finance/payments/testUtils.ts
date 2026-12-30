import { screen, within } from '@testing-library/react'
import { server } from '../../../mocks/server'
import { FINANCE, open as openAs } from '../../invoices/testUtils'

export { stubNativeFiles } from '../../invoices/testUtils'

export const open = (path: string, email = FINANCE) => openAs(path, email)

// Every request of the Finance payment routes from here on.
export function record(): Request[] {
  const sent: Request[] = []
  server.events.on('request:start', ({ request }) => {
    if (request.url.includes('/api/finance/')) sent.push(request.clone())
  })
  return sent
}

export const posted = (sent: Request[], path: string | RegExp) =>
  sent.filter((r) => r.method !== 'GET' && (typeof path === 'string' ? r.url.endsWith(path) : path.test(r.url)))

export const gets = (sent: Request[], path: string) => sent.filter((r) => r.method === 'GET' && new URL(r.url).pathname === path)

export const dialog = (name: string) => within(screen.getByRole('dialog', { name }))

export const pdf = (name = 'saoke.pdf') => new File(['%PDF-1.7 test'], name, { type: 'application/pdf' })
