import { act, render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { en } from './messages.en'
import { vi as viTexts } from './messages.vi'

// English as a separate download: fresh modules without the texts that src/test/setup.ts adds.
let download: { arrive: () => void; fail: () => void }
let downloads = 0
const newBuildServed = vi.fn(async () => false)
const reloadPage = vi.fn()

async function fresh(saved?: 'en') {
  if (saved) localStorage.setItem('dms.lang', saved)
  vi.resetModules()
  downloads = 0
  vi.doMock('./messages.en', () => {
    downloads += 1
    return new Promise((resolve, reject) => {
      download = { arrive: () => resolve({ en }), fail: () => reject(new Error('offline')) }
    })
  })
  vi.doMock('./newBuild', () => ({ newBuildServed, reloadPage }))
  const messages = await import('./messages')
  const language = await import('./language')
  const { formatMoney } = await import('./format')
  const { LanguageSwitch } = await import('./ui/LanguageSwitch')
  function Screen() {
    language.useLanguage()
    return (
      <>
        <h1>{messages.text.login.title}</h1>
        <p>{formatMoney(350000)}</p>
        <LanguageSwitch />
        <input aria-label="note" />
      </>
    )
  }
  return { messages, language, formatMoney, Screen }
}

const button = (name: string) => screen.getByRole('button', { name })
const downloading = (count = 1) => vi.waitFor(() => expect(downloads).toBe(count))

function expectVietnamese() {
  expect(screen.getByRole('heading', { name: viTexts.text.login.title })).toBeInTheDocument()
  expect(screen.getByText('350.000 đ')).toBeInTheDocument()
  expect(button('Tiếng Việt')).toHaveAttribute('aria-pressed', 'true')
  expect(document.documentElement.lang).toBe('vi')
}

function expectEnglish() {
  expect(screen.getByRole('heading', { name: en.text.login.title })).toBeInTheDocument()
  expect(screen.getByText('350,000 VND')).toBeInTheDocument()
  expect(button('English')).toHaveAttribute('aria-pressed', 'true')
  expect(document.documentElement.lang).toBe('en')
}

beforeEach(() => {
  localStorage.clear()
  newBuildServed.mockReset().mockResolvedValue(false)
  reloadPage.mockReset()
})
afterEach(() => {
  vi.useRealTimers()
  vi.doUnmock('./messages.en')
  vi.doUnmock('./newBuild')
  vi.resetModules()
})

describe('English texts as a separate download', () => {
  it('AC-S1-F11-001-02 downloads nothing for Vietnamese and has saved English before the first paint', async () => {
    const vietnamese = await fresh()
    await vietnamese.messages.startLanguage()
    expect(downloads).toBe(0)

    const { messages, Screen } = await fresh('en')
    const started = messages.startLanguage()
    await downloading()
    download.arrive()
    await started
    render(<Screen />)
    expectEnglish()
  })

  it('AC-S1-F11-001-02 shows a whole Vietnamese page and keeps the saved choice when English cannot be downloaded', async () => {
    const { messages, Screen } = await fresh('en')
    const started = messages.startLanguage()
    await downloading()
    download.fail()
    await started
    render(<Screen />)
    expectVietnamese()
    expect(localStorage.getItem('dms.lang')).toBe('en')
  })

  it('does not wait forever for saved English', async () => {
    vi.useFakeTimers()
    const { messages, language } = await fresh('en')
    const started = messages.startLanguage()
    await vi.advanceTimersByTimeAsync(messages.ENGLISH_TIMEOUT_MS)
    await started
    expect(language.getLanguage()).toBe('vi')
  })

  it('AC-S1-F11-001-01 changes everything together, once the texts are here', async () => {
    const { Screen } = await fresh()
    render(<Screen />)
    await userEvent.click(button('English'))
    await downloading()
    expectVietnamese()
    await act(async () => download.arrive())
    await vi.waitFor(expectEnglish)
    expect(localStorage.getItem('dms.lang')).toBe('en')
    await userEvent.click(button('Tiếng Việt'))
    expectVietnamese()
    await userEvent.click(button('English'))
    expectEnglish()
    expect(downloads).toBe(1)
  })

  it('follows the last click when the user goes back before the texts are here', async () => {
    const { Screen } = await fresh()
    render(<Screen />)
    await userEvent.click(button('English'))
    await downloading()
    await userEvent.click(button('Tiếng Việt'))
    await act(async () => download.arrive())
    await act(() => new Promise((resolve) => setTimeout(resolve, 20)))
    expectVietnamese()
    expect(localStorage.getItem('dms.lang')).toBeNull()
  })

  it('says so when the texts cannot be downloaded, and a second click works', async () => {
    const { Screen } = await fresh()
    render(<Screen />)
    await userEvent.click(button('English'))
    await downloading()
    await act(async () => download.fail())
    expect(await screen.findByRole('alert')).toHaveTextContent(viTexts.text.englishLoadFailed)
    expectVietnamese()
    expect(localStorage.getItem('dms.lang')).toBeNull()

    await userEvent.click(button('English'))
    await downloading(2)
    await act(async () => download.arrive())
    await vi.waitFor(expectEnglish)
    expect(screen.queryByRole('alert')).not.toBeInTheDocument()
  })

  it('warns before it reloads after a deploy, and keeps typed text until the user agrees', async () => {
    newBuildServed.mockResolvedValue(true)
    const { Screen } = await fresh()
    render(<Screen />)
    await userEvent.type(screen.getByLabelText('note'), 'half a form')
    await userEvent.click(button('English'))
    await downloading()
    await act(async () => download.fail())
    expect(await screen.findByRole('alert')).toHaveTextContent(viTexts.text.englishNeedsReload)
    expect(reloadPage).not.toHaveBeenCalled()
    expect(screen.getByLabelText('note')).toHaveValue('half a form')
    expect(localStorage.getItem('dms.lang')).toBeNull()

    await userEvent.click(button(viTexts.text.reloadInEnglish))
    expect(reloadPage).toHaveBeenCalledTimes(1)
    expect(localStorage.getItem('dms.lang')).toBe('en')
  })

  it('names both languages before English is here', async () => {
    const { messages } = await fresh()
    expect(messages.languageName('en')).toBe(en.languageName)
    expect(messages.languageName('vi')).toBe(viTexts.languageName)
  })
})
