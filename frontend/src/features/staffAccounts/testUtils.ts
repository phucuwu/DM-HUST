import { screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { signInAs } from '../../mocks/state'
import { renderApp } from '../../test/renderApp'

export const ADMIN = 'long.bd@ktx.hust.edu.vn'
export const ADMIN_ID = 'b2e1d3c5-0005-4000-8000-000000000105'
export const HA = 'b2e1d3c5-0001-4000-8000-000000000101'

export function openStaff(path = '/tai-khoan-can-bo', email = ADMIN) {
  signInAs(email)
  const app = renderApp(path)
  return { app, user: userEvent.setup() }
}

// The open modal; the user menu is also a dialog-like element.
export const modal = () => within(screen.getAllByRole('dialog').find((d) => d.hasAttribute('aria-labelledby'))!)

export const tableRows = () => within(screen.getByRole('table')).getAllByRole('row').slice(1)
