import { screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { describe, expect, it } from 'vitest'
import { signInAs } from '../mocks/state'
import { renderApp } from '../test/renderApp'
import { formatMoney } from './format'
import { reloadLanguage, setLanguage } from './language'
import {
  clearLocalizedMessages,
  enrollmentLabel,
  localize,
  MAX_PRODUCED_MESSAGES,
  pages,
  text,
} from './messages'
import { en } from './messages.en'
import { vi } from './messages.vi'

const rows = () => within(screen.getByRole('table')).getAllByRole('row').slice(1)

function keys(value: unknown, prefix = ''): string[] {
  if (typeof value !== 'object' || value === null) return [prefix]
  return Object.entries(value).flatMap(([k, v]) => keys(v, prefix ? `${prefix}.${k}` : k))
}

describe('US-S1-F11-001 language switch', () => {
  it('AC-S1-F11-001-01 switches on the sign-in page and in the user menu at once', async () => {
    const user = userEvent.setup()
    const first = renderApp('/dang-nhap')
    expect(await screen.findByRole('heading', { name: vi.text.login.title })).toBeInTheDocument()
    await user.click(screen.getByRole('button', { name: 'English' }))
    expect(screen.getByRole('heading', { name: en.text.login.title })).toBeInTheDocument()
    expect(screen.getByRole('button', { name: en.text.login.submit })).toBeInTheDocument()
    expect(document.documentElement.lang).toBe('en')
    first.unmount()

    signInAs('ha.pt@ktx.hust.edu.vn')
    renderApp('/')
    await user.click(await screen.findByRole('button', { name: /Phạm Thu Hà/ }))
    const menu = screen.getByRole('menu')
    expect(within(menu).getByText(en.text.signOut)).toBeInTheDocument()
    await user.click(within(menu).getByRole('button', { name: 'Tiếng Việt' }))
    expect(within(menu).getByText(vi.text.signOut)).toBeInTheDocument()
    expect(screen.getAllByRole('link', { name: vi.housing.nav.buildings }).length).toBeGreaterThan(0)
    expect(document.documentElement.lang).toBe('vi')
  })

  it('AC-S1-F11-001-02 keeps the choice after reload, defaults to Vietnamese and stores only the code', async () => {
    const first = renderApp('/dang-nhap')
    expect(await screen.findByRole('heading', { name: vi.text.login.title })).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Tiếng Việt' })).toHaveAttribute('aria-pressed', 'true')
    await userEvent.setup().click(screen.getByRole('button', { name: 'English' }))
    expect(localStorage.getItem('dms.lang')).toBe('en')
    expect(Object.keys(localStorage)).toEqual(['dms.lang'])
    first.unmount()
    renderApp('/dang-nhap')
    expect(await screen.findByRole('heading', { name: en.text.login.title })).toBeInTheDocument()
  })

  it('AC-S1-F11-001-03 shows texts, dates and money in English formats', async () => {
    expect(keys(en).sort()).toEqual(keys(vi).sort())
    localStorage.setItem('dms.lang', 'en')
    reloadLanguage()
    signInAs('ha.pt@ktx.hust.edu.vn')
    renderApp('/lich-su-phong')
    await waitFor(() => expect(rows()).toHaveLength(4))
    expect(screen.getByRole('heading', { name: en.housing.history.title })).toBeInTheDocument()
    expect(within(rows()[0]).getByText('300,000 VND')).toBeInTheDocument()
    expect(within(rows()[0]).getByText(/^1 Sept? 2025$/)).toBeInTheDocument()
    expect(within(rows()[3]).getByText(en.housing.history.upcoming)).toBeInTheDocument()
  })

  it('AC-S1-F11-001-03 updates rent separators and currency on each language switch', () => {
    expect(formatMoney(350000)).toBe('350.000 đ')
    setLanguage('en')
    expect(formatMoney(350000)).toBe('350,000 VND')
    setLanguage('vi')
    expect(formatMoney(350000)).toBe('350.000 đ')
  })

  it('AC-S1-F11-001-03 translates errors already shown when the language changes', async () => {
    const user = userEvent.setup()
    renderApp('/dang-nhap')
    await user.click(await screen.findByRole('button', { name: vi.text.login.submit }))
    expect(screen.getByText(vi.text.form.emailRequired)).toBeInTheDocument()
    await user.click(screen.getByRole('button', { name: 'English' }))
    expect(screen.getByText(en.text.form.emailRequired)).toBeInTheDocument()
    expect(screen.queryByText(vi.text.form.emailRequired)).not.toBeInTheDocument()

    await user.type(screen.getByLabelText(en.text.form.email), 'ha.pt@ktx.hust.edu.vn')
    await user.type(screen.getByLabelText(en.text.form.password), 'sai-mat-khau')
    await user.click(screen.getByRole('button', { name: en.text.login.submit }))
    expect(await screen.findByText(en.errorText.AUTH_INVALID_CREDENTIALS)).toBeInTheDocument()
    await user.click(screen.getByRole('button', { name: 'Tiếng Việt' }))
    expect(screen.getByText(vi.errorText.AUTH_INVALID_CREDENTIALS)).toBeInTheDocument()
  })

  it('AC-S1-F11-001-03 translates a text built with values, such as a length limit', async () => {
    const { localize, pages } = await import('./messages')
    const shown = pages.common.tooLong(50)
    expect(shown).toBe(vi.pages.common.tooLong(50))
    localStorage.setItem('dms.lang', 'en')
    reloadLanguage()
    expect(localize(shown)).toBe(en.pages.common.tooLong(50))
  })

  it('AC-S1-F11-001-04 does not translate data people entered', async () => {
    localStorage.setItem('dms.lang', 'en')
    reloadLanguage()
    signInAs('ha.pt@ktx.hust.edu.vn')
    renderApp('/toa-nha')
    expect((await screen.findAllByText('Số 1 Đại Cồ Việt, Hai Bà Trưng, Hà Nội')).length).toBeGreaterThan(0)
    expect(screen.getByRole('columnheader', { name: en.housing.field.address })).toBeInTheDocument()
    expect(screen.getByRole('button', { name: /Phạm Thu Hà/ })).toBeInTheDocument()
  })

  it('updates cached and destructured message references in place on setLanguage', () => {
    const heldText = text
    const { common } = pages
    const heldEnrollment = enrollmentLabel
    const shownDynamic = common.tooLong(50)
    const shownStatic = heldText.form.emailRequired

    setLanguage('en')
    expect(heldText.login.title).toBe(en.text.login.title)
    expect(common.cancel).toBe(en.pages.common.cancel)
    expect(heldEnrollment.STUDYING).toBe(en.enrollmentLabel.STUDYING)
    expect(localize(shownDynamic)).toBe(en.pages.common.tooLong(50))
    expect(localize(shownStatic)).toBe(en.text.form.emailRequired)

    setLanguage('vi')
    expect(heldText.login.title).toBe(vi.text.login.title)
    expect(common.cancel).toBe(vi.pages.common.cancel)
    expect(heldEnrollment.STUDYING).toBe(vi.enrollmentLabel.STUDYING)
    expect(localize(shownDynamic)).toBe(vi.pages.common.tooLong(50))
    expect(localize(shownStatic)).toBe(vi.text.form.emailRequired)
  })

  it('caps cached dynamic messages as a bounded LRU after 10k calls', () => {
    const pinned = pages.common.tooLong(0)
    const evicted = pages.common.tooLong(1)

    for (let i = 2; i <= 10_000; i++) {
      // Touch pinned periodically so LRU keeps actively used strings alive.
      if (i % 100 === 0) localize(pinned)
      pages.common.tooLong(i)
    }
    const latest = pages.common.tooLong(10_001)

    setLanguage('en')
    expect(localize(pinned)).toBe(en.pages.common.tooLong(0))
    expect(localize(evicted)).toBe(evicted)
    expect(localize(latest)).toBe(en.pages.common.tooLong(10_001))

    // Boundary check: filling exactly MAX_PRODUCED_MESSAGES drops the oldest untouched entry.
    setLanguage('vi')
    clearLocalizedMessages()
    const oldest = pages.common.tooLong(1)
    for (let i = 2; i <= MAX_PRODUCED_MESSAGES; i++) pages.common.tooLong(i)
    setLanguage('en')
    expect(localize(oldest)).toBe(en.pages.common.tooLong(1))

    setLanguage('vi')
    // Touch a second entry, then add two more so the untouched oldest entry gets evicted.
    const untouched = pages.common.tooLong(MAX_PRODUCED_MESSAGES + 1)
    for (let i = MAX_PRODUCED_MESSAGES + 2; i <= MAX_PRODUCED_MESSAGES * 2 + 1; i++) {
      pages.common.tooLong(i)
    }
    setLanguage('en')
    expect(localize(untouched)).toBe(untouched)
  })

  it('AC-S3-F20-003-05 drops retained dynamic user strings when clearLocalizedMessages is called', () => {
    const secret = 'Nguyễn Văn Riêng Tư 20219999'
    const greeting = text.home.hello(secret)

    setLanguage('en')
    expect(localize(greeting)).toBe(en.text.home.hello(secret))

    clearLocalizedMessages()
    expect(localize(greeting)).toBe(greeting)

    // Static strings continue to translate after clearing dynamic user entries.
    expect(localize(vi.text.form.emailRequired)).toBe(en.text.form.emailRequired)
  })
})
