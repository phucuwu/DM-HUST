import { screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { http, HttpResponse } from 'msw'
import { expect } from 'vitest'
import { residencyData } from '../../mocks/residency'
import { server } from '../../mocks/server'
import { signInAs } from '../../mocks/state'
import { renderApp } from '../../test/renderApp'
import { dialog } from '../housing/testUtils'

export const STAFF = 'huy.dq@ktx.hust.edu.vn'
export const AN = 'an.nv213001@sis.hust.edu.vn'

export function open(path: string, email = STAFF) {
  signInAs(email)
  const app = renderApp(path)
  return { app, user: userEvent.setup() }
}

export const assignmentOf = (id: string) => residencyData.assignments.find((a) => a.id === id)!

// The backend refuses this route from now on.
export function refuse(method: 'get' | 'post', path: string, code: string, status = 409) {
  server.use(http[method](path, () => HttpResponse.json({ success: false, data: null, error: { code, message: 'server text', details: [] } }, { status })))
}

export const inDialog = () => within(dialog())

export const noDialog = () => waitFor(() => expect(screen.queryAllByRole('dialog').some((d) => d.hasAttribute('aria-labelledby'))).toBe(false))

// The value shown under a label.
export const fact = (label: string, root: HTMLElement = document.body) => within(root).getAllByText(label, { selector: 'dt' })[0].nextElementSibling

// The rows of a table without its header.
export const rows = () => screen.getAllByRole('row').slice(1)
