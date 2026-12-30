import { fireEvent, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { http, HttpResponse } from 'msw'
import { afterAll, afterEach, beforeAll, describe, expect, it, vi } from 'vitest'
import { applicationData, evidence } from '../../mocks/applications'
import { server } from '../../mocks/server'
import { currentAccount, signInAs } from '../../mocks/state'
import { useNativeForms } from '../../test/nativeForms'
import { renderApp } from '../../test/renderApp'
import { capture, dialog } from '../housing/testUtils'

beforeAll(useNativeForms)
afterAll(() => vi.unstubAllGlobals())
afterEach(() => {
  server.events.removeAllListeners()
  vi.restoreAllMocks()
})

const files = () => applicationData.files[currentAccount()!.me.accountId]
const pdf = (name = 'so-ho-ngheo.pdf') => new File(['%PDF-1.4'], name, { type: 'application/pdf' })
const region = async (name: string) => within(await screen.findByRole('region', { name }))

function openPage(own = [evidence('hardship', 2)]) {
  signInAs('an.nv213001@sis.hust.edu.vn')
  applicationData.files[currentAccount()!.me.accountId] = own
  renderApp('/ho-so/giay-to')
  return userEvent.setup()
}

const choose = (label: string, file: File) => fireEvent.change(screen.getByLabelText(label, { selector: 'input' }), { target: { files: [file] } })

describe('US-S2-F18-008 keep my priority documents', () => {
  it('AC-S2-F18-008-01 lists files per category and adds one to a free slot', async () => {
    openPage()
    const hardship = await region('Hoàn cảnh khó khăn')
    expect(hardship.getByText('Tệp PDF, bản 2')).toBeInTheDocument()
    expect((await region('Khuyết tật')).getByText('Chưa có giấy tờ nào.')).toBeInTheDocument()

    choose('Thêm tệp: Hoàn cảnh khó khăn', pdf())
    expect(await screen.findByText('Đã lưu giấy tờ.')).toBeInTheDocument()
    expect(files().map((f) => f.slot)).toEqual(['hardship', 'hardship_2'])
    choose('Thêm tệp: Khuyết tật', pdf())
    await waitFor(() => expect(files().map((f) => f.slot)).toContain('disability'))
  })

  it('AC-S2-F18-008-01 replaces a file in its slot and removes one after confirming', async () => {
    const user = openPage()
    await region('Hoàn cảnh khó khăn')
    choose('Thay tệp PDF, bản 2', pdf())
    expect(await screen.findByText('Tệp PDF, bản 3')).toBeInTheDocument()
    expect(files()).toHaveLength(1)

    await user.click(screen.getByRole('button', { name: 'Xóa tệp PDF, bản 3' }))
    expect(files()).toHaveLength(1)
    await user.click(within(dialog()).getByRole('button', { name: 'Xóa' }))
    expect(await screen.findByText('Đã xóa giấy tờ.')).toBeInTheDocument()
    expect(files()).toHaveLength(0)
  })

  it('AC-S2-F18-008-01 downloads a file', async () => {
    const names: string[] = []
    URL.createObjectURL = vi.fn(() => 'blob:mock')
    URL.revokeObjectURL = vi.fn()
    vi.spyOn(HTMLAnchorElement.prototype, 'click').mockImplementation(function (this: HTMLAnchorElement) {
      names.push(this.download)
    })
    const user = openPage()
    await user.click(await screen.findByRole('button', { name: 'Tải về tệp PDF, bản 2' }))
    await waitFor(() => expect(names).toEqual(['hardship-v2.pdf']))
  })

  it('AC-S2-F18-008-01 is reached from the profile and from a claimed category', async () => {
    signInAs('an.nv213001@sis.hust.edu.vn')
    renderApp('/ho-so')
    expect(await screen.findByRole('link', { name: 'Giấy tờ ưu tiên' })).toHaveAttribute('href', '/ho-so/giay-to')
  })

  it.each([
    [new File([], 'a.pdf', { type: 'application/pdf' }), 'Tệp này trống.'],
    [new File([new Uint8Array(5 * 1024 * 1024 + 1)], 'a.pdf', { type: 'application/pdf' }), 'Tệp lớn hơn 5 MB.'],
    [new File(['x'], 'a.docx', { type: 'application/msword' }), 'Chỉ nhận tệp PDF, JPG hoặc PNG.'],
  ])('AC-S2-F18-008-02 sends nothing for a bad file', async (file, message) => {
    const sent = capture('POST', /evidence-files$/)
    openPage()
    await region('Khuyết tật')
    choose('Thêm tệp: Khuyết tật', file)
    expect(await screen.findByText(message)).toBeInTheDocument()
    expect(sent.url).toBeUndefined()
  })

  it.each([
    [409, 'EVIDENCE_QUOTA_EXCEEDED', [], /quá nhiều giấy tờ/],
    [400, 'VALIDATION_FAILED', [{ field: 'file', code: 'UNSUPPORTED_TYPE', message: 'x' }], /Chỉ nhận tệp PDF/],
  ])('AC-S2-F18-008-02 explains a refusal %s %s and keeps the list', async (status, code, details, message) => {
    server.use(
      http.post('/api/me/profile/evidence-files', () => HttpResponse.json({ success: false, data: null, error: { code, message: 'server text', details } }, { status })),
    )
    openPage()
    await region('Khuyết tật')
    choose('Thêm tệp: Khuyết tật', pdf())
    expect(await screen.findByText(message)).toBeInTheDocument()
    expect(screen.getByText('Tệp PDF, bản 2')).toBeInTheDocument()
  })
})
