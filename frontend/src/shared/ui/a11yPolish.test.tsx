import { act, render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { useState } from 'react'
import { afterEach, describe, expect, it } from 'vitest'
import { signInAs } from '../../mocks/state'
import { renderApp } from '../../test/renderApp'
import { setLanguage } from '../language'
import { en } from '../messages.en'
import { vi } from '../messages.vi'
import { ConfirmDialog } from './Dialog'
import { ErrorState } from './ErrorState'
import { Pager } from './fields'
import { TextInput } from './form'

// S3-F20 US-005: keyboard, screen reader and touch polish (DEF-16, DEF-17).

const menuPanel = () => document.querySelector<HTMLElement>('[role="dialog"][aria-modal="true"][tabindex="-1"]:not([aria-labelledby])')!

function DialogHarness() {
  const [open, setOpen] = useState(false)
  return (
    <>
      <button type="button" onClick={() => setOpen(true)}>
        open
      </button>
      {open && <ConfirmDialog title="Xác nhận" confirmLabel="Đồng ý" onConfirm={() => setOpen(false)} onClose={() => setOpen(false)} />}
    </>
  )
}

// A controllable `matchMedia` for the md breakpoint (jsdom has none).
function fakeViewport(desktop: boolean) {
  const listeners = new Set<(e: MediaQueryListEvent) => void>()
  const query = {
    matches: desktop,
    media: '(min-width: 768px)',
    addEventListener: (_: string, l: (e: MediaQueryListEvent) => void) => listeners.add(l),
    removeEventListener: (_: string, l: (e: MediaQueryListEvent) => void) => listeners.delete(l),
  }
  Object.defineProperty(window, 'matchMedia', { value: () => query, configurable: true, writable: true })
  return {
    grow() {
      query.matches = true
      act(() => listeners.forEach((l) => l({ matches: true } as MediaQueryListEvent)))
    },
  }
}

afterEach(() => {
  Reflect.deleteProperty(window, 'matchMedia')
})

describe('US-S3-F20-005 use the app with a keyboard and a screen reader', () => {
  it('AC-S3-F20-005-01 names the phone menu in the selected language', async () => {
    signInAs('an.nv213001@sis.hust.edu.vn')
    renderApp('/')
    await screen.findByRole('heading', { level: 1 })
    expect(menuPanel()).toHaveAttribute('aria-label', vi.text.menu)
    act(() => setLanguage('en'))
    expect(menuPanel()).toHaveAttribute('aria-label', en.text.menu)
  })

  it('AC-S3-F20-005-03 keeps focus inside a dialog, closes it on Escape and returns focus to the opener', async () => {
    const user = userEvent.setup()
    render(<DialogHarness />)
    const opener = screen.getByRole('button', { name: 'open' })
    await user.click(opener)
    const dialog = screen.getByRole('dialog', { name: 'Xác nhận' })
    for (let i = 0; i < 5; i++) {
      await user.tab()
      expect(dialog.contains(document.activeElement)).toBe(true)
    }
    await user.tab({ shift: true })
    expect(dialog.contains(document.activeElement)).toBe(true)
    await user.keyboard('{Escape}')
    expect(screen.queryByRole('dialog', { name: 'Xác nhận' })).not.toBeInTheDocument()
    expect(opener).toHaveFocus()
  })

  it('AC-S3-F20-005-03 keeps focus inside the phone menu and returns it to the menu button', async () => {
    signInAs('an.nv213001@sis.hust.edu.vn')
    renderApp('/')
    await screen.findByRole('heading', { level: 1 })
    const user = userEvent.setup()
    const button = screen.getByRole('button', { name: vi.text.openMenu })
    await user.click(button)
    const panel = menuPanel()
    for (let i = 0; i < 8; i++) {
      await user.tab()
      expect(panel.contains(document.activeElement)).toBe(true)
    }
    await user.keyboard('{Escape}')
    expect(button).toHaveFocus()
  })

  it('AC-S3-F20-005-04 gives the shared controls at least 44 px of height on phones', async () => {
    signInAs('an.nv213001@sis.hust.edu.vn')
    const app = renderApp('/')
    await screen.findByRole('heading', { level: 1 })
    expect(screen.getByRole('button', { name: vi.text.openMenu }).className).toMatch(/\bsize-11\b/)
    for (const link of document.querySelectorAll('nav a')) expect(link.className).toMatch(/max-md:h-11/)
    app.unmount()

    render(
      <>
        <Pager page={1} totalPages={5} onPage={() => {}} />
        <ErrorState title="x" onRetry={() => {}} />
        <TextInput label="Tên" />
        <ConfirmDialog title="Xác nhận" confirmLabel="Đồng ý" onConfirm={() => {}} onClose={() => {}} />
      </>,
    )
    for (const b of screen.getByRole('navigation').querySelectorAll('button')) expect(b.className).toMatch(/max-md:(size|h)-11/)
    expect(screen.getByRole('button', { name: vi.text.retry }).className).toMatch(/max-md:h-11/)
    expect(screen.getByLabelText('Tên').className).toMatch(/\bh-11\b/)
    for (const name of [vi.pages.common.cancel, 'Đồng ý']) {
      expect(screen.getByRole('button', { name }).className).toMatch(/max-md:h-11/)
    }
  })

  it('AC-S3-F20-005-03 closes the phone menu and releases Tab when the window grows to desktop width', async () => {
    const viewport = fakeViewport(false)
    signInAs('an.nv213001@sis.hust.edu.vn')
    renderApp('/')
    await screen.findByRole('heading', { level: 1 })
    const user = userEvent.setup()
    const button = screen.getByRole('button', { name: vi.text.openMenu })
    await user.click(button)
    expect(button).toHaveAttribute('aria-expanded', 'true')

    viewport.grow()

    expect(button).toHaveAttribute('aria-expanded', 'false')
    const panel = menuPanel()
    let leftPanel = false
    for (let i = 0; i < 12; i++) {
      await user.tab()
      if (!panel.contains(document.activeElement)) leftPanel = true
    }
    expect(leftPanel).toBe(true)
  })
})

describe('US-S3-F20-005 pager fits a 320 px phone', () => {
  const PHONE_ONLY = /(^|\s)md:hidden(\s|$)/
  const DESKTOP_ONLY = /max-md:hidden/
  const shownOnPhone = (el: Element) => !DESKTOP_ONLY.test(el.className)
  const shownOnDesktop = (el: Element) => !PHONE_ONLY.test(el.className)

  it('AC-S3-F20-005-04 shows at most 5 targets and 2 narrow gaps on phones, and the five-number window from md', () => {
    render(<Pager page={4} totalPages={10} onPage={() => {}} />)
    const nav = screen.getByRole('navigation')
    const numbers = [...nav.querySelectorAll('button')].filter((b) => /^\d+$/.test(b.textContent ?? ''))
    const gaps = [...nav.querySelectorAll('span[aria-hidden]')]
    const arrows = [screen.getByRole('button', { name: vi.pages.common.prev }), screen.getByRole('button', { name: vi.pages.common.next })]

    expect(numbers.filter(shownOnPhone).map((b) => b.textContent)).toEqual(['1', '5', '10'])
    expect(gaps.filter(shownOnPhone)).toHaveLength(2)
    expect(numbers.filter(shownOnDesktop).map((b) => b.textContent)).toEqual(['1', '4', '5', '6', '10'])
    expect(gaps.filter(shownOnDesktop)).toHaveLength(2)
    // Width on a phone: 44 px per target, 16 px per gap, 4 px between items.
    const targets = numbers.filter(shownOnPhone).length + arrows.length
    const phoneGaps = gaps.filter(shownOnPhone)
    for (const gap of phoneGaps) expect(gap.className).toMatch(/(^|\s)w-4(\s|$)/)
    const width = targets * 44 + phoneGaps.length * 16 + (targets + phoneGaps.length - 1) * 4
    expect(width).toBeLessThanOrEqual(320 - 2 * 16)
    for (const el of [...arrows, ...numbers, ...gaps]) expect(el.className).toMatch(/shrink-0/)
  })

  it('AC-S3-F20-005-04 keeps every page reachable at the edges', () => {
    render(<Pager page={0} totalPages={10} onPage={() => {}} />)
    const numbers = [...screen.getByRole('navigation').querySelectorAll('button')].filter((b) => /^\d+$/.test(b.textContent ?? ''))
    expect(numbers.filter(shownOnPhone).map((b) => b.textContent)).toEqual(['1', '10'])
    expect(numbers.filter(shownOnDesktop).map((b) => b.textContent)).toEqual(['1', '2', '10'])
  })
})
