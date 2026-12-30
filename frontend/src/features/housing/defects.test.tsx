import { act, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { http, HttpResponse } from 'msw'
import { afterEach, describe, expect, it } from 'vitest'
import { ROOM_B5_305, TYPE_OLD } from '../../mocks/housing'
import { server } from '../../mocks/server'
import { signInAs } from '../../mocks/state'
import { setLanguage } from '../../shared/language'
import { housing } from '../../shared/messages'
import { en } from '../../shared/messages.en'
import { vi } from '../../shared/messages.vi'
import { renderApp } from '../../test/renderApp'
import { actionError } from './helpers'
import { ApiError } from '../../api/errors'

// S3-F20 US-004: refusals in housing say what happened (DEF-10, DEF-12, DEF-13).

afterEach(() => server.events.removeAllListeners())

async function open(path: string) {
  signInAs('ha.pt@ktx.hust.edu.vn')
  renderApp(path)
  await screen.findByRole('heading', { level: 1 })
  return userEvent.setup()
}

describe('US-S3-F20-004 say what went wrong', () => {
  it('AC-S3-F20-004-01 the capacity hint names the billed-month rule in both languages', async () => {
    const user = await open(`/loai-phong/${TYPE_OLD}`)
    await user.click(screen.getByRole('button', { name: housing.reviseCapacity }))
    expect(screen.getByText(vi.housing.capacityNote)).toBeInTheDocument()
    expect(vi.housing.capacityNote).toMatch(/hóa đơn/)
    act(() => setLanguage('en'))
    expect(await screen.findByText(en.housing.capacityNote)).toBeInTheDocument()
    expect(en.housing.capacityNote).toMatch(/billed/)
  })

  it('AC-S3-F20-004-02 says a renamed room no longer exists and reloads', async () => {
    let reads = 0
    server.events.on('request:start', ({ request }) => {
      if (request.method === 'GET' && new URL(request.url).pathname.startsWith('/api/rooms')) reads += 1
    })
    server.use(
      http.patch('/api/rooms/:id', () =>
        HttpResponse.json({ success: false, data: null, error: { code: 'NOT_FOUND', message: 'x' } }, { status: 404 }),
      ),
    )
    const user = await open(`/phong/${ROOM_B5_305}`)
    const before = reads
    await user.click(screen.getByRole('button', { name: 'Đổi số phòng' }))
    await user.type(screen.getByLabelText('Số phòng'), 'A')
    await user.click(screen.getByRole('button', { name: 'Lưu' }))
    expect(await screen.findByText(vi.errorText.NOT_FOUND)).toBeInTheDocument()
    expect(reads).toBeGreaterThan(before)
  })

  it('AC-S3-F20-004-03 shows the reason of each validation detail under its field', () => {
    const refused = (code: string) =>
      actionError(new ApiError(400, 'VALIDATION_FAILED', 'x', [{ field: 'f', code, message: 'x' }])).fields.f
    for (const code of ['FIELD_NOT_EDITABLE', 'INVALID', 'TOO_LARGE', 'TOO_MANY', 'UNSUPPORTED_TYPE']) {
      expect(refused(code)).toBe(vi.fieldErrorText[code])
    }
    expect(refused('FLOOR_OUT_OF_RANGE')).toBe(vi.housingErrorText.FLOOR_OUT_OF_RANGE)
    expect(refused('SOMETHING_ELSE')).toBe(vi.text.form.fieldInvalid)
  })
})
