import { screen, within } from '@testing-library/react'
import { http, HttpResponse } from 'msw'
import { afterAll, afterEach, beforeAll, describe, expect, it, vi } from 'vitest'
import { request } from '../../api/client'
import { server } from '../../mocks/server'
import { signInAs } from '../../mocks/state'
import { formatVndText } from '../../shared/format'
import { useNativeForms } from '../../test/nativeForms'
import { ADMIN, FINANCE, open, record } from './testUtils'

const ENTRIES = ['Chốt tiền tháng', 'Công tơ và đơn giá', 'Chỉ số công tơ', 'Hóa đơn']

beforeAll(useNativeForms)
afterAll(() => vi.unstubAllGlobals())
afterEach(() => server.events.removeAllListeners())

const menu = async () => within((await screen.findAllByRole('navigation', { name: 'Điều hướng chính' }))[0])

describe('US-S2-F27-001 Finance pages', () => {
  it('AC-S2-F27-001-01 shows Finance the four entries and each opens its page', async () => {
    const { user } = open('/')
    const nav = await menu()
    for (const name of ENTRIES) {
      await user.click(nav.getByRole('link', { name }))
      expect(await screen.findByRole('heading', { level: 1, name })).toBeInTheDocument()
    }
  })

  it('AC-S2-F27-001-02 gives others no entry, the forbidden page and no finance request', async () => {
    const sent = record()
    for (const path of ['/tai-chinh/chot-thang', '/tai-chinh/cong-to', '/tai-chinh/chi-so', '/tai-chinh/hoa-don']) {
      const { app } = open(path, ADMIN)
      expect(await screen.findByText('Bạn không có quyền xem trang này')).toBeInTheDocument()
      const nav = await menu()
      for (const name of ENTRIES) expect(nav.queryByRole('link', { name })).not.toBeInTheDocument()
      app.unmount()
    }
    expect(sent).toEqual([])
  })

  it('sends a file as it is, with its own type', async () => {
    let got: [string, string] | null = null
    server.use(
      http.post('/api/finance/evidence', async ({ request: r }) => {
        got = [r.headers.get('Content-Type') ?? '', await r.text()]
        return HttpResponse.json({ success: true, data: null, message: null }, { status: 201 })
      }),
    )
    signInAs(FINANCE)
    await request('/api/finance/evidence', { method: 'POST', body: new Blob(['a,b\n1,2'], { type: 'text/csv' }) })
    expect(got).toEqual(['text/csv', 'a,b\n1,2'])
  })

  it('groups the digits of an amount without turning it into a number', () => {
    expect(formatVndText('350000')).toBe('350.000 đ')
    expect(formatVndText('-12345678901234567890')).toBe('-12.345.678.901.234.567.890 đ')
    expect(formatVndText('1500.250000')).toBe('1.500,250000 đ')
  })
})
