import { fireEvent, screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { http, HttpResponse } from 'msw'
import { afterEach, describe, expect, it } from 'vitest'
import { APP_APPROVED, APP_SUBMITTED, APP_WITHDRAWN, applicationData, INTAKE_OPEN } from '../../mocks/applications'
import { server } from '../../mocks/server'
import { signInAs } from '../../mocks/state'
import { renderApp } from '../../test/renderApp'
import { capture, dialog } from '../housing/testUtils'

afterEach(() => server.events.removeAllListeners())

const CHAU = 'chau.lm214502@sis.hust.edu.vn'
const find = (id: string) => applicationData.applications.find((a) => a.id === id)!

function openPage(id: string) {
  signInAs(CHAU)
  renderApp(`/ho-so-dang-ky/${id}`)
  return userEvent.setup()
}

const refuse = (method: 'patch' | 'post', path: string, code: string) =>
  server.use(
    http[method](path, () => HttpResponse.json({ success: false, data: null, error: { code, message: 'server text', details: [] } }, { status: 409 })),
  )

describe('US-S2-F18-003 edit or withdraw', () => {
  it('AC-S2-F18-003-01 edits with the shown revision; an approved application is reviewed again', async () => {
    const a = find(APP_APPROVED)
    a.intakeId = INTAKE_OPEN
    const open = applicationData.intakes.find((i) => i.id === INTAKE_OPEN)!
    Object.assign(a, { revision: 4, stayStart: open.stayStart, stayEnd: open.stayEnd })
    const box = capture('PATCH', /^\/api\/me\/applications\/[^/]+$/)
    const user = openPage(APP_APPROVED)
    await user.click(await screen.findByRole('button', { name: 'Sửa hồ sơ' }))
    // The declaration is asked only on submission.
    expect(screen.queryByLabelText(/cam đoan/)).not.toBeInTheDocument()
    await user.type(screen.getByLabelText('Nguyện vọng'), 'Tầng thấp')
    await user.click(screen.getByRole('button', { name: 'Lưu thay đổi' }))
    expect(await screen.findByRole('heading', { name: 'Hồ sơ đang được xét lại sau khi thay đổi.' })).toBeInTheDocument()
    expect(screen.getByText('Đã lưu thay đổi.')).toBeInTheDocument()
    expect(screen.getByText('Quyết định trước đó')).toBeInTheDocument()
    expect(box.body).toEqual({
      revision: 4,
      stayStart: open.stayStart,
      stayEnd: open.stayEnd,
      preferences: 'Tầng thấp',
      claimsDisability: false,
      claimsHardship: true,
    })
  })

  it('AC-S2-F18-003-02 withdraws after confirming, with an optional reason of at most 500 characters', async () => {
    const box = capture('POST', /\/withdraw$/)
    const user = openPage(APP_SUBMITTED)
    await user.click(await screen.findByRole('button', { name: 'Rút hồ sơ' }))
    expect(box.url).toBeUndefined()
    const field = within(dialog()).getByLabelText('Lý do (không bắt buộc)')
    fireEvent.change(field, { target: { value: 'a'.repeat(501) } })
    await user.click(within(dialog()).getByRole('button', { name: 'Rút hồ sơ' }))
    expect(field).toHaveAccessibleDescription('Tối đa 500 ký tự.')
    expect(field).toBeInvalid()
    expect(box.url).toBeUndefined()
    await user.clear(field)
    await user.click(within(dialog()).getByRole('button', { name: 'Rút hồ sơ' }))
    expect(await screen.findByRole('heading', { name: 'Bạn đã rút hồ sơ này.' })).toBeInTheDocument()
    expect(box.body).toEqual({ revision: 1, reason: null })
    expect(screen.queryByRole('button', { name: 'Rút hồ sơ' })).not.toBeInTheDocument()
  })

  it('AC-S2-F18-003-03 reloads the application when its revision changed', async () => {
    const user = openPage(APP_SUBMITTED)
    await user.click(await screen.findByRole('button', { name: 'Sửa hồ sơ' }))
    Object.assign(find(APP_SUBMITTED), { revision: 2, preferences: 'Sửa từ máy khác' })
    await user.type(screen.getByLabelText('Nguyện vọng'), ' cũ')
    await user.click(screen.getByRole('button', { name: 'Lưu thay đổi' }))
    expect(await screen.findByRole('alert')).toHaveTextContent(/Hồ sơ vừa thay đổi/)
    expect(await screen.findByText('Sửa từ máy khác')).toBeInTheDocument()
    expect(screen.queryByLabelText('Nguyện vọng')).not.toBeInTheDocument()
  })

  it.each([
    ['APPLICATION_ALLOCATED', /đã được xếp phòng nên không sửa hoặc rút được/],
    ['INTAKE_NOT_OPEN', /không trong thời gian nhận hồ sơ/],
    ['APPLICATION_STATE_CONFLICT', /không cho phép thao tác này/],
  ])('AC-S2-F18-003-03 explains %s for an edit and a withdrawal', async (code, message) => {
    refuse('patch', '/api/me/applications/:id', code)
    refuse('post', '/api/me/applications/:id/withdraw', code)
    const user = openPage(APP_SUBMITTED)
    await user.click(await screen.findByRole('button', { name: 'Sửa hồ sơ' }))
    await user.click(screen.getByRole('button', { name: 'Lưu thay đổi' }))
    expect(await screen.findByRole('alert')).toHaveTextContent(message)
    await user.click(screen.getByRole('button', { name: 'Rút hồ sơ' }))
    expect(screen.queryByRole('alert')).not.toBeInTheDocument()
    await user.click(within(dialog()).getByRole('button', { name: 'Rút hồ sơ' }))
    expect(await screen.findByRole('alert')).toHaveTextContent(message)
    expect(screen.queryByText('server text')).not.toBeInTheDocument()
  })

  it('AC-S2-F18-003-03 offers neither when allocated or final', async () => {
    find(APP_APPROVED).allocated = true
    signInAs(CHAU)
    const first = renderApp(`/ho-so-dang-ky/${APP_APPROVED}`)
    await screen.findByRole('heading', { name: 'Hồ sơ đã được xếp phòng.' })
    expect(screen.queryByRole('button', { name: /Sửa hồ sơ|Rút hồ sơ/ })).not.toBeInTheDocument()
    first.unmount()
    renderApp(`/ho-so-dang-ky/${APP_WITHDRAWN}`)
    await screen.findByRole('heading', { name: 'Bạn đã rút hồ sơ này.' })
    expect(screen.queryByRole('button', { name: /Sửa hồ sơ|Rút hồ sơ/ })).not.toBeInTheDocument()
  })
})
