import { screen, waitFor } from '@testing-library/react'
import { afterAll, afterEach, beforeAll, describe, expect, it, vi } from 'vitest'
import { ASSIGNMENT_E, ASSIGNMENT_E_REVISION, financeData, METER_E, METER_SPARE } from '../../mocks/finance'
import { server } from '../../mocks/server'
import { countOptionBuilds, failWith } from '../../test/helpers'
import { inDialog, json, noDialog, open, posts, record, stubNativeFiles } from './testUtils'

beforeAll(stubNativeFiles)
afterAll(() => vi.unstubAllGlobals())
afterEach(() => server.events.removeAllListeners())

async function replace() {
  const app = open(`/tai-chinh/cong-to/${METER_E}`)
  await app.user.click(await screen.findByRole('button', { name: 'Thay công tơ' }))
  await inDialog().findByRole('option', { name: 'DIEN-DU-PHONG' })
  await app.user.selectOptions(inDialog().getByLabelText('Công tơ mới'), METER_SPARE)
  await app.user.type(inDialog().getByLabelText('Thời điểm thay (giờ Việt Nam)'), '2026-12-05T09:00')
  await app.user.type(inDialog().getByLabelText('Số cuối của công tơ cũ (kWh)'), '980.5')
  await app.user.type(inDialog().getByLabelText('Số đầu của công tơ mới (kWh)'), '0')
  await app.user.type(inDialog().getByLabelText('Lý do'), 'Công tơ hỏng')
  await app.user.click(inDialog().getByRole('button', { name: 'Thay công tơ' }))
  return app
}

describe('US-S2-F27-011 replace a meter', () => {
  it('AC-S2-F27-011-01 uploads the built proof, replaces and reads the meters again', async () => {
    const sent = record()
    await replace()
    await noDialog()
    const [upload, command] = posts(sent)
    expect([upload.query.get('kind'), upload.type]).toEqual(['REPLACEMENT', 'application/json'])
    const at = '2026-12-05T02:00:00.000Z'
    expect(JSON.parse(upload.body)).toEqual({
      version: 'v1',
      oldMeterId: METER_E,
      newMeterId: METER_SPARE,
      effectiveBoundary: at,
      observations: [
        { meterId: METER_E, observedAt: at, registerValue: '980.5', unit: 'kWh' },
        { meterId: METER_SPARE, observedAt: at, registerValue: '0', unit: 'kWh' },
      ],
      reason: 'Công tơ hỏng',
    })
    expect(json(command)).toEqual({
      requestId: expect.any(String),
      assignmentId: ASSIGNMENT_E,
      expectedRevision: ASSIGNMENT_E_REVISION,
      newMeterId: METER_SPARE,
      boundary: at,
      evidenceReference: financeData.evidence[0].id,
      reason: 'Công tơ hỏng',
    })
    await waitFor(() => expect(screen.queryByRole('button', { name: 'Thay công tơ' })).not.toBeInTheDocument())
    expect(screen.getByText('09:00 05/12/2026')).toBeInTheDocument()
  })

  it.each([
    ['METER_SOURCE_CONFLICT', /Số liệu công tơ không khớp/],
    ['METER_ASSIGNMENT_CONFLICT', /đã được gán trong khoảng thời gian đó/],
    ['PROTECTED_CHARGE_BASIS', /Cần đính chính/],
  ])('AC-S2-F27-011-02 shows %s and retries nothing', async (code, message) => {
    failWith('post', '/api/finance/meter-replacements', 409, code)
    const sent = record()
    await replace()
    expect(await inDialog().findByText(message)).toBeInTheDocument()
    await waitFor(() => expect(sent.filter((s) => s.method === 'GET' && s.path === `/meters/${METER_E}/assignments`)).toHaveLength(2))
    expect(posts(sent).filter((s) => s.path === '/meter-replacements')).toHaveLength(1)
  })

  it('AC-S2-F27-011-01 offers the other meters of the same utility and builds that list once', async () => {
    const { user } = open(`/tai-chinh/cong-to/${METER_E}`)
    await user.click(await screen.findByRole('button', { name: 'Thay công tơ' }))
    await inDialog().findByRole('option', { name: 'DIEN-DU-PHONG' })
    expect(inDialog().queryByRole('option', { name: /^NUOC/ })).not.toBeInTheDocument()
    expect(inDialog().queryByRole('option', { name: 'DIEN-B5-305' })).not.toBeInTheDocument()
    const builds = countOptionBuilds(METER_SPARE)
    await user.type(inDialog().getByLabelText('Lý do'), 'hỏng')
    expect(builds()).toBe(0)
    vi.restoreAllMocks()
  })
})
