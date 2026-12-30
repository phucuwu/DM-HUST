import { Blob as NodeBlob } from 'node:buffer'
import userEvent from '@testing-library/user-event'
import { vi } from 'vitest'
import { server } from '../../mocks/server'
import { addPaymentsDemo } from '../../mocks/payments'
import { signInAs } from '../../mocks/state'
import { useNativeForms as nativeForms } from '../../test/nativeForms'
import { renderApp } from '../../test/renderApp'

export const AN = 'an.nv213001@sis.hust.edu.vn'
export const FINANCE = 'lan.vt@ktx.hust.edu.vn'

export async function stubNativeFiles() {
  await nativeForms()
  vi.stubGlobal('Blob', NodeBlob)
}

export function open(path: string, email = AN) {
  addPaymentsDemo()
  signInAs(email)
  const app = renderApp(path)
  return { app, user: userEvent.setup({ applyAccept: false }) }
}

// Every request of the payment routes from here on.
export function record(): Request[] {
  const sent: Request[] = []
  server.events.on('request:start', ({ request }) => {
    if (/\/api\/me\/(invoices|payment-claims)/.test(request.url)) sent.push(request.clone())
  })
  return sent
}
