import { fireEvent, render, screen, waitFor } from '@testing-library/react'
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

  describe('while the page on screen still loads its data', () => {
    let answer = () => {}
    beforeEach(async () => {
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
      await new Promise((resolve) => setTimeout(resolve, 200))
      expect(askedGroups()).toEqual([])
    })
    afterEach(() => answer())

    it('waits for the data', async () => {
      answer()
      await waitFor(() => expect(askedGroups()).toEqual(['student']))
    })

    it.each([['pointer', fireEvent.pointerOver], ['focus', fireEvent.focusIn]])('starts when the %s reaches a link', (_, reach) => {
      reach(screen.getAllByRole('button')[0])
      expect(askedGroups()).toEqual([])
      const label = screen.getAllByRole('link', { name: text.nav.profile })[0].querySelector('span')
      reach(label!)
      expect(askedGroups()).toEqual(['student'])
    })
  })
})
