import { Blob as NodeBlob } from 'node:buffer'
import { screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { expect, vi } from 'vitest'
import { server } from '../../mocks/server'
import { signInAs } from '../../mocks/state'
import { useNativeForms as nativeForms } from '../../test/nativeForms'
import { renderApp } from '../../test/renderApp'
import { dialog } from '../housing/testUtils'

export const FINANCE = 'lan.vt@ktx.hust.edu.vn'
export const ADMIN = 'long.bd@ktx.hust.edu.vn'

// Evidence is sent as a Blob, so the tests need the Blob and File that the fetch of Node can read.
export async function stubNativeFiles() {
  await nativeForms()
  vi.stubGlobal('Blob', NodeBlob)
}

export function open(path: string, email = FINANCE) {
  signInAs(email)
  const app = renderApp(path)
  return { app, user: userEvent.setup() }
}

export interface Sent {
  method: string
  path: string
  query: URLSearchParams
  type: string
  body: string
}

// Every finance request from here on, with its body as text.
export function record(): Sent[] {
  const sent: Sent[] = []
  server.events.on('request:start', ({ request }) => {
    const url = new URL(request.url)
    if (!url.pathname.startsWith('/api/finance/')) return
    const entry = { method: request.method, path: url.pathname.slice('/api/finance'.length), query: url.searchParams, type: request.headers.get('Content-Type') ?? '', body: '' }
    sent.push(entry)
    void request.clone().text().then((text) => (entry.body = text))
  })
  return sent
}

export const posts = (sent: Sent[]) => sent.filter((s) => s.method === 'POST')
export const json = (entry: Sent) => JSON.parse(entry.body) as Record<string, unknown>

export const inDialog = () => within(dialog())
export const noDialog = () => waitFor(() => expect(screen.queryAllByRole('dialog').some((d) => d.hasAttribute('aria-labelledby'))).toBe(false))
export const rows = (table: HTMLElement = screen.getByRole('table')) => within(table).getAllByRole('row').slice(1)
