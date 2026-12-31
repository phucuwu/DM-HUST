import { screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { http, HttpResponse } from 'msw'
import { afterEach, describe, expect, it } from 'vitest'
import { housingData, ROOM_B5_305, TYPE_4, TYPE_8, TYPE_OLD } from '../../mocks/housing'
import { server } from '../../mocks/server'
import { signInAs } from '../../mocks/state'
import { housing, housingErrorText, pages } from '../../shared/messages'
import { renderApp } from '../../test/renderApp'
import { capture, dialog } from './testUtils'

afterEach(() => server.events.removeAllListeners())

const text = housing.schedule

async function open(path: string, action: string, email = 'ha.pt@ktx.hust.edu.vn') {
  signInAs(email)
  renderApp(path)
  const user = userEvent.setup()
  await user.click(await screen.findByRole('button', { name: action }))
  return { user, panel: await screen.findByRole('region', { name: action }) }
}

const refuse = (path: string, code: string) =>
  server.use(
    http.post(path, () =>
      HttpResponse.json({ success: false, data: null, error: { code, message: 'x', details: [] } }, { status: 409 }),
    ),
  )

describe('AC-S1-F09-003-05 rent change of a room type', () => {
  it('AC-S1-F09-003-05 schedules the new rent on the date that was shown, after a confirmation', async () => {
    const box = capture('POST', /rent-changes$/)
    const { user, panel } = await open(`/loai-phong/${TYPE_8}`, text.rent)
    expect(within(panel).getByText('350.000 đ')).toBeInTheDocument()
    expect(within(panel).getByText(/Áp dụng từ 01\/01\/2027/)).toBeInTheDocument()
    expect(within(panel).getByText(text.final)).toBeInTheDocument()

    await user.type(within(panel).getByLabelText(text.newRent), '400000')
    await user.click(within(panel).getByRole('button', { name: text.submit }))
    expect(box.body).toBeUndefined()
    expect(within(dialog()).getByText(/350\.000 đ → 400\.000 đ, áp dụng từ 01\/01\/2027/)).toBeInTheDocument()
    await user.click(within(dialog()).getByRole('button', { name: text.submit }))

    expect(await screen.findByText(text.done)).toBeInTheDocument()
    expect(box.body).toEqual({ monthlyRent: 400000, effectiveFrom: '2027-01-01' })
  })

  it('AC-S1-F09-003-05 shows a pending change and offers no other', async () => {
    housingData.pendingRents[TYPE_8] = 400000
    const { panel } = await open(`/loai-phong/${TYPE_8}`, text.rent)
    expect(within(panel).getByText(text.status.PENDING)).toBeInTheDocument()
    expect(within(panel).getByText('400.000 đ')).toBeInTheDocument()
    expect(within(panel).getByText(text.pending)).toBeInTheDocument()
    expect(within(panel).queryByRole('button')).not.toBeInTheDocument()
  })

  it.each([
    ['0', housing.positiveWhole],
    ['1.5', housing.positiveWhole],
    ['350000', housing.noChange],
  ])('AC-S1-F09-003-05 refuses %s before asking for a confirmation', async (value, message) => {
    const { user, panel } = await open(`/loai-phong/${TYPE_8}`, text.rent)
    await user.type(within(panel).getByLabelText(text.newRent), value)
    await user.click(within(panel).getByRole('button', { name: text.submit }))
    expect(within(panel).getByText(message)).toBeInTheDocument()
    expect(dialog()).toBeUndefined()
  })

  it('AC-S1-F09-003-05 names the billed month that moved the date', async () => {
    server.use(
      http.get('/api/room-types/:id/rent-changes', () =>
        HttpResponse.json({
          success: true,
          message: null,
          data: { entries: [{ monthlyRent: 350000, effectiveFrom: '2026-09-01', status: 'CURRENT' }], nextEffectiveFrom: '2027-04-01', latestBilledMonth: '2027-03' },
        }),
      ),
    )
    const { panel } = await open(`/loai-phong/${TYPE_8}`, text.rent)
    expect(within(panel).getByText(/Áp dụng từ 01\/04\/2027.*tới tháng 03\/2027/)).toBeInTheDocument()
  })

  it('AC-S1-F09-003-05 reads the dates again when the server refuses the date', async () => {
    const { user, panel } = await open(`/loai-phong/${TYPE_8}`, text.rent)
    refuse('/api/room-types/:id/rent-changes', 'EFFECTIVE_DATE_CHANGED')
    const read = capture('GET', /rent-changes$/)
    await user.type(within(panel).getByLabelText(text.newRent), '400000')
    await user.click(within(panel).getByRole('button', { name: text.submit }))
    await user.click(within(dialog()).getByRole('button', { name: text.submit }))
    expect(await screen.findByText(housingErrorText.EFFECTIVE_DATE_CHANGED)).toBeInTheDocument()
    expect(read.url).toBeDefined()
    expect(screen.getByLabelText(text.newRent)).toHaveValue('400000')
  })

  it('AC-S1-F09-003-05 offers no form for an inactive type', async () => {
    const { panel } = await open(`/loai-phong/${TYPE_OLD}`, text.rent)
    expect(within(panel).getByText(housingErrorText.ROOM_TYPE_INACTIVE)).toBeInTheDocument()
    expect(within(panel).queryByLabelText(text.newRent)).not.toBeInTheDocument()
  })
})

describe('AC-S1-F09-004-05 type change of a room', () => {
  it('AC-S1-F09-004-05 schedules an active type on the date that was shown, after a confirmation', async () => {
    const box = capture('POST', /type-changes$/)
    const { user, panel } = await open(`/phong/${ROOM_B5_305}`, text.type)
    expect(within(panel).getByText(text.reserved(3))).toBeInTheDocument()
    await within(panel).findByRole('option', { name: /Phòng 4 người/ })
    const names = within(panel).getAllByRole('option').map((o) => o.textContent)
    expect(names.some((n) => n?.includes('Phòng 8 người') || n?.includes('cũ'))).toBe(false)

    await user.selectOptions(within(panel).getByLabelText(text.newType), TYPE_4)
    await user.click(within(panel).getByRole('button', { name: text.submit }))
    expect(within(dialog()).getByText(/Phòng 8 người.*→ Phòng 4 người.*01\/01\/2027/)).toBeInTheDocument()
    await user.click(within(dialog()).getByRole('button', { name: text.submit }))

    expect(await screen.findByText(text.done)).toBeInTheDocument()
    expect(box.body).toEqual({ roomTypeId: TYPE_4, effectiveFrom: '2027-01-01' })
  })

  it('AC-S1-F09-004-05 refuses an empty choice and a type with too few beds', async () => {
    housingData.roomTypes.find((t) => t.id === TYPE_4)!.bedCapacity = 2
    const { user, panel } = await open(`/phong/${ROOM_B5_305}`, text.type)
    await within(panel).findByRole('option', { name: /Phòng 4 người/ })
    await user.click(within(panel).getByRole('button', { name: text.submit }))
    expect(within(panel).getByText(pages.common.required)).toBeInTheDocument()
    await user.selectOptions(within(panel).getByLabelText(text.newType), TYPE_4)
    await user.click(within(panel).getByRole('button', { name: text.submit }))
    expect(within(panel).getByText(text.tooFewBeds)).toBeInTheDocument()
    expect(dialog()).toBeUndefined()
  })

  it('AC-S1-F09-004-05 shows a pending change and offers no other', async () => {
    housingData.pendingTypes[ROOM_B5_305] = TYPE_4
    const { panel } = await open(`/phong/${ROOM_B5_305}`, text.type)
    expect(within(panel).getByText(text.status.PENDING)).toBeInTheDocument()
    expect(within(panel).getByText(text.pending)).toBeInTheDocument()
    expect(within(panel).queryByRole('button')).not.toBeInTheDocument()
  })

  it.each([
    ['ROOM_TYPE_CHANGE_PENDING', housingErrorText.ROOM_TYPE_CHANGE_PENDING],
    ['ROOM_CAPACITY_EXCEEDED', text.tooFewBeds],
    ['ROOM_TYPE_INACTIVE', housingErrorText.ROOM_TYPE_INACTIVE],
  ])(
    'AC-S1-F09-004-05 explains a %s refusal',
    async (code, message) => {
      refuse('/api/rooms/:id/type-changes', code)
      const { user, panel } = await open(`/phong/${ROOM_B5_305}`, text.type)
      await within(panel).findByRole('option', { name: /Phòng 4 người/ })
      await user.selectOptions(within(panel).getByLabelText(text.newType), TYPE_4)
      await user.click(within(panel).getByRole('button', { name: text.submit }))
      await user.click(within(dialog()).getByRole('button', { name: text.submit }))
      expect(await screen.findByText(message)).toBeInTheDocument()
    },
  )

  it('AC-S1-F09-004-05 offers no action to other roles', async () => {
    signInAs('duc.nm@ktx.hust.edu.vn')
    renderApp(`/phong/${ROOM_B5_305}`)
    await screen.findByRole('heading', { level: 1 })
    expect(screen.queryByRole('button', { name: text.type })).not.toBeInTheDocument()
  })
})
