import { render, screen, waitFor } from '@testing-library/react'
import { http } from 'msw'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { server } from '../mocks/server'
import { signInAs } from '../mocks/state'
import { text } from '../shared/messages'
import { App } from './App'
import { reloadPage } from '../shared/newBuild'
import { financePages, staffPages, studentPages } from './pageGroups'

vi.mock('../shared/newBuild', async (original) => ({ ...(await original<typeof import('../shared/newBuild')>()), reloadPage: vi.fn() }))

const groups = { student: studentPages, staff: staffPages, finance: financePages }
// Every group asked for, in the order of the first request.
const asked = new Set<string>()
const askedGroups = () => [...asked]

beforeEach(() => {
  asked.clear()
  window.history.replaceState(null, '', '/')
  for (const [name, group] of Object.entries(groups)) {
    vi.spyOn(group, 'load').mockImplementation(() => {
      asked.add(name)
      return Promise.reject(new Error('offline'))
    })
  }
})
afterEach(() => vi.restoreAllMocks())

describe('PrefetchPages', () => {
  it.each([
    ['an.nv213001@sis.hust.edu.vn', ['student']],
    ['huy.dq@ktx.hust.edu.vn', ['staff']],
    ['lan.vt@ktx.hust.edu.vn', ['finance', 'staff']],
  ])('gets the groups of %s after home, and a failure changes nothing', async (email, expected) => {
    signInAs(email)
    render(<App />)
    await waitFor(() => expect(askedGroups()).toEqual(expected))
    expect(screen.queryByText(text.pageLoadFailed)).not.toBeInTheDocument()
    expect(reloadPage).not.toHaveBeenCalled()
  })

  it('gets the student group on the sign-in page', async () => {
    render(<App />)
    expect(await screen.findByRole('button', { name: text.login.submit })).toBeInTheDocument()
    await waitFor(() => expect(askedGroups()).toEqual(['student']))
  })

  it('starts the first group next to the data of the page, and the others after it', async () => {
    let answer = () => {}
    server.use(
      http.get('/api/me/google-identity', async () => {
        await new Promise<void>((resolve) => (answer = resolve))
        // no return: the normal handler answers
      }),
    )
    window.history.replaceState(null, '', '/tai-khoan-google')
    signInAs('lan.vt@ktx.hust.edu.vn')
    render(<App />)
    await waitFor(() => expect(askedGroups()).toEqual(['finance']))
    await new Promise((resolve) => setTimeout(resolve, 700))
    expect(askedGroups()).toEqual(['finance'])
    answer()
    await waitFor(() => expect(askedGroups()).toEqual(['finance', 'staff']))
  })
})
