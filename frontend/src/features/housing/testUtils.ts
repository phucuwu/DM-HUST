import { screen } from '@testing-library/react'
import { server } from '../../mocks/server'

// The confirm or form dialog (the mobile menu is also a dialog, without a title).
export const dialog = () => screen.getAllByRole('dialog').find((d) => d.hasAttribute('aria-labelledby'))!

export function capture(method: string, path: RegExp) {
  const box: { url?: URL; body?: unknown } = {}
  server.events.on('request:start', async ({ request }) => {
    const url = new URL(request.url)
    if (request.method === method && path.test(url.pathname)) {
      box.url = url
      box.body = method === 'GET' ? undefined : await request.clone().json().catch(() => null)
    }
  })
  return box
}
