import { screen, within } from '@testing-library/react'
import { afterEach, beforeEach, describe, expect, it } from 'vitest'
import { addResidencyDemo, NO_SHOW, NOT_STUDYING, OVERSTAY, RESERVED_AN } from '../../../mocks/residency'
import { server } from '../../../mocks/server'
import { capture } from '../../housing/testUtils'
import { open } from '../testUtils'

beforeEach(addResidencyDemo)
afterEach(() => server.events.removeAllListeners())

const hrefs = () => screen.getAllByRole('table').flatMap((t) => within(t).getAllByRole('link').map((l) => l.getAttribute('href')))

describe('US-S2-F24-009 work lists', () => {
  it('AC-S2-F24-009-01 lists reservations that passed without a check-in', async () => {
    const box = capture('GET', /^\/api\/no-show-review$/)
    const { user } = open('/can-xu-ly')
    await screen.findByRole('table')
    expect(hrefs()).toEqual([`/luu-tru/${NO_SHOW}`])
    expect(box.url!.searchParams.get('page')).toBe('0')
    await user.click(within(screen.getByRole('table')).getByRole('link'))
    expect(await screen.findByRole('button', { name: 'Hủy chỗ' })).toBeInTheDocument()
  })

  it('AC-S2-F24-009-02 shows per room who overstays and whom they block', async () => {
    const { user } = open('/can-xu-ly')
    await user.click(await screen.findByRole('button', { name: 'Ở quá hạn' }))
    expect(await screen.findByRole('heading', { name: 'B5 · Tầng 4 · Phòng 402' })).toBeInTheDocument()
    expect(screen.getByRole('heading', { name: 'Đang ở quá hạn' })).toBeInTheDocument()
    expect(hrefs()).toEqual([`/luu-tru/${OVERSTAY}`, `/luu-tru/${RESERVED_AN}`])
  })

  it('AC-S2-F24-009-03 lists allocated students who no longer study', async () => {
    const { user } = open('/can-xu-ly')
    await user.click(await screen.findByRole('button', { name: 'Không còn đang học' }))
    expect(await screen.findByText(/Vẫn được phép ghi nhận phòng/)).toBeInTheDocument()
    await screen.findByRole('table')
    expect(hrefs()).toEqual([`/luu-tru/${NOT_STUDYING}`])
  })

  it('AC-S2-F24-009-01 says when nothing needs attention', async () => {
    const { residencyData } = await import('../../../mocks/residency')
    residencyData.assignments = []
    open('/can-xu-ly')
    expect(await screen.findByText('Không có gì cần xử lý.')).toBeInTheDocument()
  })
})
