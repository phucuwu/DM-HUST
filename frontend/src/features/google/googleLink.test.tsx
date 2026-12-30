import { screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { accountData, GOOGLE_AUTH_URL } from '../../mocks/accounts'
import { signInAs } from '../../mocks/state'
import { countCalls, failWith } from '../../test/helpers'
import { renderApp } from '../../test/renderApp'
import { redirect } from './redirect'

afterEach(() => vi.restoreAllMocks())

const STATUS = '/api/me/google-identity'
const LINK = '/api/me/google-identity/link-requests'

function open(path = '/tai-khoan-google', email = 'ha.pt@ktx.hust.edu.vn') {
  signInAs(email)
  return renderApp(path)
}

const linkButton = () => screen.queryByRole('button', { name: 'Liên kết' })
const press = async () => userEvent.setup().click(await screen.findByRole('button', { name: 'Liên kết' }))

describe('US-S2-F25-004 link a Google account', () => {
  it('AC-S2-F25-004-01 reads the status and leaves for the returned address', async () => {
    const to = vi.spyOn(redirect, 'to').mockImplementation(() => {})
    const status = countCalls(STATUS)
    const links = countCalls(LINK)
    open()
    await press()
    await waitFor(() => expect(to).toHaveBeenCalledWith(GOOGLE_AUTH_URL))
    expect([status.value, links.value]).toEqual([1, 1])
    expect(screen.getByRole('menuitem', { name: 'Liên kết Google', hidden: true })).toBeInTheDocument()
  })

  it('AC-S2-F25-004-01 is not offered while a gate is open', async () => {
    const app = open('/tai-khoan-google', 'minhthu.dang@gmail.com')
    await waitFor(() => expect(app.location()).toBe('/ho-so'))
    expect(screen.queryByRole('menuitem', { name: 'Liên kết Google', hidden: true })).not.toBeInTheDocument()
  })

  it('AC-S2-F25-004-02 says it is linked and reads the status again', async () => {
    accountData.google.linkedAt = '2026-12-30T08:00:00+07:00'
    const status = countCalls(STATUS)
    const app = open('/google/result?outcome=linked')
    expect(await screen.findByText('Đã liên kết tài khoản Google.')).toBeInTheDocument()
    await userEvent.setup().click(screen.getByRole('link', { name: 'Về trang Liên kết Google' }))
    expect(await screen.findByText('Đã liên kết')).toBeInTheDocument()
    expect(app.location()).toBe('/tai-khoan-google')
    expect(status.value).toBe(1)
  })

  it.each([
    ['ALREADY_LINKED', 'Tài khoản của bạn đã liên kết với một tài khoản Google.'],
    ['IDENTITY_IN_USE', 'Tài khoản Google này đã liên kết với một tài khoản khác.'],
  ])('AC-S2-F25-004-03 shows the callback reason %s', async (reason, message) => {
    const status = countCalls(STATUS)
    open(`/google/result?outcome=failed&reason=${reason}`)
    expect(await screen.findByText(message)).toBeInTheDocument()
    await userEvent.setup().click(screen.getByRole('link', { name: 'Về trang Liên kết Google' }))
    await waitFor(() => expect(status.value).toBe(1))
  })

  it.each([
    ['GOOGLE_ALREADY_LINKED', 'Tài khoản của bạn đã liên kết với một tài khoản Google.'],
    ['GOOGLE_NOT_CONFIGURED', 'Đăng nhập bằng Google hiện chưa dùng được.'],
  ])('AC-S2-F25-004-03 shows %s of the link request and reads the status again', async (code, message) => {
    failWith('post', LINK, 409, code)
    const status = countCalls(STATUS)
    open()
    await press()
    expect(await screen.findByText(message)).toBeInTheDocument()
    await waitFor(() => expect(status.value).toBe(2))
  })

  it('AC-S2-F25-004-04 shows the link time of a linked account and no button', async () => {
    accountData.google.linkedAt = '2026-12-30T08:00:00+07:00'
    open()
    expect(await screen.findByText('Đã liên kết')).toBeInTheDocument()
    expect(screen.getByText(/30\/12\/2026/)).toBeInTheDocument()
    expect(linkButton()).not.toBeInTheDocument()
    expect(screen.queryByRole('button', { name: /hủy liên kết/i })).not.toBeInTheDocument()
  })

  it('AC-S2-F25-004-04 says Google is not available and shows no button', async () => {
    accountData.google.available = false
    open()
    expect(await screen.findByText('Google hiện chưa dùng được.')).toBeInTheDocument()
    expect(linkButton()).not.toBeInTheDocument()
  })
})
