import { act, fireEvent, render, screen, waitFor } from '@testing-library/react'
import { http, HttpResponse } from 'msw'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { server } from '../mocks/server'
import { signInAs } from '../mocks/state'
import { text } from '../shared/messages'
import { renderApp } from '../test/renderApp'
import { DOWNLOAD_TIMEOUT_MS, LazyPage, SPINNER_DELAY_MS } from './lazyPages'
import { cancelReload, reloadPage } from '../shared/newBuild'
import { pageGroup, studentPages } from './pageGroups'

vi.mock('../shared/newBuild', async (original) => ({ ...(await original<typeof import('../shared/newBuild')>()), reloadPage: vi.fn(), cancelReload: vi.fn() }))

const pages = { Rooms: () => <h1>Rooms</h1>, Bills: () => <h1>Bills</h1> }
const lost = () => Promise.reject(new TypeError('Failed to fetch dynamically imported module'))

// index.html as the server sends it now; this tab runs /assets/index-old.js.
const serve = (entry: string) =>
  server.use(http.get('/', () => HttpResponse.html(`<!doctype html><div id="root"></div><script type="module" src="/assets/${entry}"></script>`)))
const serverDown = () => server.use(http.get('/', () => HttpResponse.error()))

let entry: HTMLScriptElement
beforeEach(() => {
  vi.mocked(reloadPage).mockClear()
  vi.mocked(cancelReload).mockClear()
  entry = document.createElement('script')
  entry.type = 'module'
  entry.setAttribute('src', '/assets/index-old.js')
  document.head.append(entry)
})
afterEach(() => {
  entry.remove()
  vi.useRealTimers()
})

describe('pageGroup', () => {
  it('downloads once for several callers and asks again after a failure', async () => {
    const importPages = vi.fn(() => Promise.resolve(pages)).mockImplementationOnce(lost)
    const group = pageGroup(importPages)
    await expect(Promise.all([group.load(), group.load()])).rejects.toThrow()
    expect(importPages).toHaveBeenCalledTimes(1)
    await Promise.all([group.load(), group.load()])
    await group.load()
    expect(importPages).toHaveBeenCalledTimes(2)
    expect(group.pages).toBe(pages)
  })
})

describe('LazyPage', () => {
  it('renders in the first pass when the group is here', async () => {
    const group = pageGroup(() => Promise.resolve(pages))
    await group.load()
    render(<LazyPage group={group} name="Rooms" />)
    expect(screen.getByRole('heading', { name: 'Rooms' })).toBeInTheDocument()
  })

  it('shows no spinner for a quick download and one for a slow download', async () => {
    vi.useFakeTimers()
    let arrive = () => {}
    const group = pageGroup(() => new Promise<typeof pages>((resolve) => (arrive = () => resolve(pages))))
    render(<LazyPage group={group} name="Rooms" />)
    act(() => vi.advanceTimersByTime(SPINNER_DELAY_MS - 1))
    expect(screen.queryByRole('status')).not.toBeInTheDocument()
    act(() => vi.advanceTimersByTime(1))
    expect(screen.getByRole('status')).toBeInTheDocument()
    await act(async () => arrive())
    expect(screen.getByRole('heading', { name: 'Rooms' })).toBeInTheDocument()
    expect(screen.queryByRole('status')).not.toBeInTheDocument()
  })

  it('offers a retry after a dropped connection and the retry shows the page', async () => {
    serve('index-old.js')
    const group = pageGroup(vi.fn(() => Promise.resolve(pages)).mockImplementationOnce(lost))
    render(<LazyPage group={group} name="Rooms" />)
    fireEvent.click(await screen.findByRole('button', { name: text.retry }))
    expect(await screen.findByRole('heading', { name: 'Rooms' })).toBeInTheDocument()
    expect(reloadPage).not.toHaveBeenCalled()
  })

  it('reloads once when a deploy removed the files, then offers a retry instead of a loop', async () => {
    serve('index-new.js')
    const first = render(<LazyPage group={pageGroup(lost)} name="Rooms" />)
    await waitFor(() => expect(reloadPage).toHaveBeenCalledTimes(1))
    first.unmount()

    // As after that reload: a new document, the same tab storage, and the file is still missing.
    render(<LazyPage group={pageGroup(lost)} name="Rooms" />)
    expect(await screen.findByRole('button', { name: text.retry })).toBeInTheDocument()
    expect(reloadPage).toHaveBeenCalledTimes(1)
  })

  it('does not reload by itself when tab storage is blocked', async () => {
    serve('index-new.js')
    const blocked = vi.spyOn(Storage.prototype, 'getItem').mockImplementation(() => {
      throw new DOMException('blocked', 'SecurityError')
    })
    render(<LazyPage group={pageGroup(lost)} name="Rooms" />)
    expect(await screen.findByRole('button', { name: text.retry })).toBeInTheDocument()
    expect(reloadPage).not.toHaveBeenCalled()
    blocked.mockRestore()
  })

  it('never reloads while the server is unreachable, also when the user asks', async () => {
    serverDown()
    const load = vi.fn(lost)
    render(<LazyPage group={pageGroup(load)} name="Rooms" />)
    fireEvent.click(await screen.findByRole('button', { name: text.retry }))
    await waitFor(() => expect(load).toHaveBeenCalledTimes(2))
    expect(await screen.findByRole('button', { name: text.retry })).toBeInTheDocument()
    expect(reloadPage).not.toHaveBeenCalled()
  })

  it('reloads on retry when the server answers but the file still fails', async () => {
    serve('index-old.js')
    render(<LazyPage group={pageGroup(lost)} name="Rooms" />)
    const retry = await screen.findByRole('button', { name: text.retry })
    expect(reloadPage).not.toHaveBeenCalled()
    fireEvent.click(retry)
    await waitFor(() => expect(reloadPage).toHaveBeenCalledTimes(1))
  })

  it('ends a stuck download in the retry screen', async () => {
    vi.useFakeTimers({ toFake: ['setTimeout', 'clearTimeout'] })
    serverDown()
    render(<LazyPage group={pageGroup(() => new Promise<typeof pages>(() => {}))} name="Rooms" />)
    act(() => vi.advanceTimersByTime(DOWNLOAD_TIMEOUT_MS))
    vi.useRealTimers()
    expect(await screen.findByRole('button', { name: text.retry })).toBeInTheDocument()
  })

  it('does not reload a page the user has moved on to', async () => {
    let answer = () => {}
    const asked = vi.fn()
    server.use(
      http.get('/', async () => {
        asked()
        await new Promise<void>((resolve) => (answer = resolve))
        return HttpResponse.html('<script type="module" src="/assets/index-new.js"></script>')
      }),
    )
    const here = pageGroup(() => Promise.resolve(pages))
    await here.load()
    const { rerender } = render(<LazyPage group={pageGroup(lost)} name="Rooms" />)
    await waitFor(() => expect(asked).toHaveBeenCalled())
    rerender(<LazyPage group={here} name="Bills" />)
    answer()
    await new Promise((resolve) => setTimeout(resolve, 50))
    expect(screen.getByRole('heading', { name: 'Bills' })).toBeInTheDocument()
    expect(reloadPage).not.toHaveBeenCalled()
  })

  it('cancels a reload the server has not answered when the user moves on', async () => {
    serve('index-new.js')
    const here = pageGroup(() => Promise.resolve(pages))
    await here.load()
    const { rerender } = render(<LazyPage group={pageGroup(lost)} name="Rooms" />)
    await waitFor(() => expect(reloadPage).toHaveBeenCalledTimes(1))
    expect(cancelReload).not.toHaveBeenCalled()
    rerender(<LazyPage group={here} name="Bills" />)
    expect(cancelReload).toHaveBeenCalledTimes(1)
  })

  it('ends a reload the server never answers in the retry screen', async () => {
    serve('index-new.js')
    vi.useFakeTimers({ toFake: ['setTimeout', 'clearTimeout'] })
    render(<LazyPage group={pageGroup(lost)} name="Rooms" />)
    await vi.waitFor(() => expect(reloadPage).toHaveBeenCalledTimes(1))
    act(() => vi.advanceTimersByTime(DOWNLOAD_TIMEOUT_MS))
    expect(cancelReload).toHaveBeenCalledTimes(1)
    expect(screen.getByRole('button', { name: text.retry })).toBeInTheDocument()
  })

  it('keeps the shell and the session while a page is missing', async () => {
    const { pages: loaded, load } = studentPages
    let failed = false
    studentPages.pages = undefined
    studentPages.load = () => {
      if (!failed) {
        failed = true
        return lost()
      }
      studentPages.pages = loaded
      return Promise.resolve()
    }
    try {
      serve('index-old.js')
      signInAs('an.nv213001@sis.hust.edu.vn')
      const app = renderApp('/thong-bao')
      expect(await screen.findByText(text.pageLoadFailed)).toBeInTheDocument()
      expect(screen.getAllByRole('navigation', { name: text.mainNav }).length).toBeGreaterThan(0)
      fireEvent.click(screen.getByRole('button', { name: text.retry }))
      expect(await screen.findByRole('heading', { level: 1 })).toBeInTheDocument()
      expect(app.location()).toBe('/thong-bao')
    } finally {
      studentPages.pages = loaded
      studentPages.load = load
    }
  })
})
