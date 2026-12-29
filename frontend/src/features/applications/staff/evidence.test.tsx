import { screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { http, HttpResponse } from 'msw'
import { afterEach, describe, expect, it, vi } from 'vitest'
import type { EvidenceFile } from '../../../api/types'
import { APP_APPEALED, APP_SUBMITTED, applicationData, evidence } from '../../../mocks/applications'
import { server } from '../../../mocks/server'
import { signInAs } from '../../../mocks/state'
import { renderApp } from '../../../test/renderApp'
import { capture, dialog } from '../../housing/testUtils'

afterEach(() => {
  server.events.removeAllListeners()
  vi.restoreAllMocks()
})

const HARDSHIP = 'Điểm: Hoàn cảnh khó khăn'
const DISABILITY = 'Điểm: Khuyết tật'
const find = (id: string) => applicationData.applications.find((a) => a.id === id)!
const setFiles = (files: EvidenceFile[], id = APP_SUBMITTED) => (applicationData.files[find(id).studentAccountId] = files)
const ref = ({ fileId, version }: EvidenceFile) => ({ fileId, version })

async function openApproval() {
  signInAs('huy.dq@ktx.hust.edu.vn')
  renderApp(`/xet-duyet/${APP_SUBMITTED}`)
  const user = userEvent.setup()
  await user.click(await screen.findByRole('button', { name: 'Duyệt' }))
  const box = within(dialog())
  const group = async (name: string) => within(await box.findByRole('group', { name }))
  return { user, box, group, confirm: () => user.click(box.getByRole('button', { name: 'Duyệt' })) }
}

describe('US-S2-F18-006 files behind a point', () => {
  it('AC-S2-F18-006-04 lists the files of each claimed category and sends the chosen ones', async () => {
    find(APP_SUBMITTED).claimsDisability = true
    const [disability, first, second] = setFiles([evidence('disability'), evidence('hardship', 1), evidence('hardship_extra', 3)])
    const sent = capture('POST', /\/approve$/)
    const { user, group, confirm } = await openApproval()
    const hardship = await group(HARDSHIP)
    const other = await group(DISABILITY)
    expect(hardship.getAllByRole('checkbox')).toHaveLength(2)
    expect(other.getAllByRole('checkbox')).toHaveLength(1)

    await user.click(hardship.getByRole('checkbox', { name: /bản 3/ }))
    expect(hardship.getByLabelText(/^1 điểm/)).toBeChecked()
    await user.click(other.getByRole('checkbox'))
    await user.click(other.getByLabelText('0 điểm'))
    expect(other.getByRole('checkbox')).not.toBeChecked()
    await confirm()

    expect(await screen.findByText('Đã duyệt hồ sơ.')).toBeInTheDocument()
    expect(sent.body).toEqual({ revision: 1, disabilityPoint: 0, hardshipPoint: 1, evidenceRefs: [ref(second)] })
    expect(find(APP_SUBMITTED).reviews[0].evidenceRefs).not.toContainEqual(ref(first))
    expect(find(APP_SUBMITTED).reviews[0].evidenceRefs).not.toContainEqual(ref(disability))
  })

  it('AC-S2-F18-006-04 downloads a file, and says when that fails', async () => {
    const [file] = setFiles([evidence('hardship', 2)])
    const names: string[] = []
    URL.createObjectURL = vi.fn(() => 'blob:mock')
    URL.revokeObjectURL = vi.fn()
    vi.spyOn(HTMLAnchorElement.prototype, 'click').mockImplementation(function (this: HTMLAnchorElement) {
      names.push(this.download)
    })
    const read = capture('GET', /\/evidence\/.+/)
    const { user, box } = await openApproval()
    const button = await box.findByRole('button', { name: 'Tải về tệp PDF, bản 2' })
    await user.click(button)
    await waitFor(() => expect(names).toEqual([`${find(APP_SUBMITTED).reference}-hardship-v2.pdf`]))
    expect(read.url!.pathname).toBe(`/api/applications/${APP_SUBMITTED}/evidence/${file.fileId}`)

    server.use(http.get('/api/applications/:id/evidence/:fileId', () => HttpResponse.error()))
    await user.click(button)
    expect(await box.findByText('Không kết nối được tới hệ thống. Hãy thử lại.')).toBeInTheDocument()
  })

  it('AC-S2-F18-006-04 uses the same choice for an upheld appeal', async () => {
    const [file] = setFiles([evidence('disability', 2)], APP_APPEALED)
    const sent = capture('POST', /\/uphold$/)
    signInAs('huy.dq@ktx.hust.edu.vn')
    renderApp('/khieu-nai')
    const user = userEvent.setup()
    await user.click(await screen.findByRole('button', { name: 'Chấp nhận' }))
    await user.click(await screen.findByLabelText(/^1 điểm/))
    await user.click(screen.getByRole('checkbox'))
    await user.click(within(dialog()).getByRole('button', { name: 'Chấp nhận' }))
    expect(await screen.findByText('Đã chấp nhận khiếu nại.')).toBeInTheDocument()
    expect(sent.body).toEqual({ disabilityPoint: 1, hardshipPoint: 0, evidenceRefs: [ref(file)], decisionNote: null })
  })

  it('AC-S2-F18-006-05 offers only 0 points without a file of the category', async () => {
    setFiles([evidence('disability')])
    const sent = capture('POST', /\/approve$/)
    const { user, group, confirm } = await openApproval()
    const hardship = await group(HARDSHIP)
    expect(hardship.getByText(/chưa có giấy tờ cho diện này/)).toBeInTheDocument()
    expect(hardship.getByLabelText(/^1 điểm/)).toBeDisabled()
    await user.click(hardship.getByLabelText('0 điểm'))
    await confirm()
    expect(await screen.findByText('Đã duyệt hồ sơ.')).toBeInTheDocument()
    expect(sent.body).toEqual({ revision: 1, disabilityPoint: 0, hardshipPoint: 0, evidenceRefs: [] })
  })

  it('AC-S2-F18-006-05 sends nothing for a point without a chosen file', async () => {
    const sent = capture('POST', /\/approve$/)
    const { user, group, confirm } = await openApproval()
    const hardship = await group(HARDSHIP)
    await user.click(hardship.getByLabelText(/^1 điểm/))
    await confirm()
    expect(hardship.getByText('Hãy chọn ít nhất một giấy tờ.')).toBeInTheDocument()
    expect(sent.url).toBeUndefined()
  })

  it('AC-S2-F18-006-05 clears the point when its last file is unticked', async () => {
    setFiles([evidence('hardship', 1), evidence('hardship_extra', 3)])
    const sent = capture('POST', /\/approve$/)
    const { user, group, confirm } = await openApproval()
    const hardship = await group(HARDSHIP)
    const [one, two] = hardship.getAllByRole('checkbox')
    await user.click(one)
    await user.click(two)
    await user.click(one)
    expect(hardship.getByLabelText(/^1 điểm/)).toBeChecked()
    await user.click(two)
    expect(hardship.getByLabelText(/^1 điểm/)).not.toBeChecked()
    expect(hardship.getByLabelText('0 điểm')).not.toBeChecked()
    await confirm()
    expect(sent.url).toBeUndefined()
  })

  it('AC-S2-F18-006-05 reloads the files when a chosen one was replaced', async () => {
    const { user, box, group, confirm } = await openApproval()
    const hardship = await group(HARDSHIP)
    await user.click(hardship.getByLabelText(/^1 điểm/))
    await user.click(hardship.getByRole('checkbox', { name: /bản 2/ }))
    setFiles([evidence('hardship', 3)])
    await confirm()
    expect(await box.findByRole('alert')).toHaveTextContent('Giấy tờ của sinh viên vừa thay đổi')
    expect(await box.findByRole('checkbox', { name: /bản 3/ })).not.toBeChecked()
  })

  it('AC-S2-F18-006-04 shows an error state when the files cannot be listed', async () => {
    server.use(http.get('/api/applications/:id/evidence', () => HttpResponse.error()))
    const { box } = await openApproval()
    expect(await box.findByText('Không tải được dữ liệu')).toBeInTheDocument()
  })
})
