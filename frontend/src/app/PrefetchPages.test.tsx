import { render, screen, waitFor } from '@testing-library/react'
import { http } from 'msw'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { server } from '../mocks/server'
import { signInAs } from '../mocks/state'
import { text } from '../shared/messages'
import { App } from './App'
import { reloadPage } from './newBuild'
import { financePages, staffPages, studentPages } from './pageGroups'

vi.mock('./newBuild', async (original) => ({ ...(await original<typeof import('./newBuild')>()), reloadPage: vi.fn() }))

const groups = { student: studentPages, staff: staffPages, finance: financePages }
const asked: string[] = []

beforeEach(() => {
  asked.length = 0
  window.history.replaceState(null, '', '/')
  for (const [name, group] of Object.entries(groups)) {
    vi.spyOn(group, 'load').mockImplementation(() => {
      asked.push(name)
      return Promise.reject(new Error('offline'))
    })
  }
})
afterEach(() => vi.restoreAllMocks())

describe('PrefetchPages', () => {
  it.each([
    ['an.nv213001@sis.hust.edu.vn', ['student']],
    ['huy.dq@ktx.hust.edu.vn', ['staff']],
    ['lan.vt@ktx.hust.edu.vn', ['staff', 'finance']],
  ])('gets the groups of %s after home, and a failure changes nothing', async (email, expected) => {
    signInAs(email)
    render(<App />)
    await waitFor(() => expect(asked).toEqual(expected))
    expect(screen.queryByText(text.pageLoadFailed)).not.toBeInTheDocument()
    expect(reloadPage).not.toHaveBeenCalled()
  })

  it('gets the student group on the sign-in page', async () => {
    render(<App />)
    expect(await screen.findByRole('button', { name: text.login.submit })).toBeInTheDocument()
    await waitFor(() => expect(asked).toEqual(['student']))
  })

  it('waits until the page on screen has its data', async () => {
    let answer = () => {}
    const waiting = vi.fn()
    server.use(
      http.get('/api/me/home', async () => {
        waiting()
        await new Promise<void>((resolve) => (answer = resolve))
        // no return: the normal handler answers
      }),
    )
    signInAs('an.nv213001@sis.hust.edu.vn')
    render(<App />)
    await waitFor(() => expect(waiting).toHaveBeenCalled())
    await new Promise((resolve) => setTimeout(resolve, 700))
    expect(asked).toEqual([])
    answer()
    await waitFor(() => expect(asked).toEqual(['student']))
  })
})
