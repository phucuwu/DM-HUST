import { fireEvent, screen, waitFor } from '@testing-library/react'
import { afterAll, afterEach, beforeAll, describe, expect, it, vi } from 'vitest'
import { financeData, METER_E } from '../../mocks/finance'
import { server } from '../../mocks/server'
import * as files from '../applications/files'
import { failWith } from '../../test/helpers'
import { inDialog, json, noDialog, open, posts, record, rows, stubNativeFiles } from './testUtils'

beforeAll(stubNativeFiles)
afterAll(() => vi.unstubAllGlobals())
afterEach(() => {
  server.events.removeAllListeners()
  vi.restoreAllMocks()
})

const HEADER = 'meterId,observedAt,registerValue,unit,evidenceReference'
const SUPPORT = 'e0e0e0e0-0000-4000-8000-000000000001'
const csv = (content: string, name = 'chi-so.csv') => new File([content], name, { type: 'text/csv' })
const good = (value = '120') => csv(`${HEADER}\n${METER_E},2026-11-30T03:00:00Z,${value},kWh,${SUPPORT}\n`)

function seed() {
  financeData.evidence.push({ id: SUPPORT, kind: 'READING_SOURCE', mediaType: 'text/plain', content: 'anh cong to', createdAt: '2026-11-30T03:00:00Z' })
}

async function start(file: File) {
  const app = open('/tai-chinh/chi-so')
  await app.user.click(await screen.findByRole('button', { name: 'Nhập chỉ số' }))
  await app.user.upload(screen.getByLabelText('Tệp chỉ số (CSV)'), file)
  await app.user.click(screen.getByRole('button', { name: 'Gửi tệp' }))
  return app
}

describe('US-S2-F27-004 import readings', () => {
  it('AC-S2-F27-004-01 uploads the CSV, stages it without rows and opens the report', async () => {
    seed()
    const sent = record()
    const { app } = await start(good())
    expect(await screen.findByRole('heading', { level: 1, name: 'Kết quả kiểm tra chỉ số' })).toBeInTheDocument()
    expect(app.location()).toBe(`/tai-chinh/chi-so/nhap/${financeData.imports[0].id}`)
    const [upload, stage] = posts(sent)
    expect([upload.path, upload.query.get('kind'), upload.query.get('requestId'), upload.type]).toEqual(['/evidence', 'READING_SOURCE', expect.any(String), 'text/csv'])
    expect(json(stage)).toEqual({ requestId: expect.any(String), sourceReference: financeData.evidence[1].id })
  })

  it('AC-S2-F27-004-02 shows the counts and every row with its reason', async () => {
    seed()
    const sent = record()
    await start(csv(`${HEADER}\n${METER_E},2026-11-30T03:00:00Z,120,kWh,${SUPPORT}\n${METER_E},2026-11-30T04:00:00Z,x,kWh,${SUPPORT}\n`))
    expect(await screen.findByText('Số đo không đúng định dạng.')).toBeInTheDocument()
    expect(rows().map((r) => r.textContent)).toEqual(['1Hợp lệ—', '2LỗiSố đo không đúng định dạng.'])
    const id = financeData.imports[0].id
    expect(sent.map((s) => s.path)).toEqual(expect.arrayContaining([`/meter-imports/${id}`, `/meter-imports/${id}/rows`]))
    expect(screen.getByText('Tổng số dòng').nextElementSibling).toHaveTextContent('2')
  })

  it('AC-S2-F27-004-03 accepts a clean report with its revision', async () => {
    seed()
    const sent = record()
    const { user } = await start(good())
    await user.click(await screen.findByRole('button', { name: 'Chấp nhận' }))
    await user.click(inDialog().getByRole('button', { name: 'Chấp nhận' }))
    await noDialog()
    expect(await screen.findByText('Đã chấp nhận các chỉ số.')).toBeInTheDocument()
    const accept = posts(sent)[2]
    expect(accept.path).toBe(`/meter-imports/${financeData.imports[0].id}/accept`)
    expect(json(accept)).toEqual({ requestId: expect.any(String), expectedRevision: '1' })
    expect(screen.queryByRole('button', { name: 'Chấp nhận' })).not.toBeInTheDocument()
  })

  it('AC-S2-F27-004-04 offers a corrected file instead of accepting a report with errors', async () => {
    seed()
    const sent = record()
    const { user } = await start(good('x'))
    const fixed = await screen.findByRole('button', { name: 'Gửi tệp đã sửa' })
    expect(screen.queryByRole('button', { name: 'Chấp nhận' })).not.toBeInTheDocument()
    const first = financeData.imports[0].id
    await user.upload(screen.getByLabelText('Tệp chỉ số (CSV)'), good('121'))
    await user.click(fixed)
    expect(await screen.findByRole('button', { name: 'Chấp nhận' })).toBeInTheDocument()
    const again = posts(sent)[3]
    expect(again.path).toBe(`/meter-imports/${first}/resubmissions`)
    expect(json(again)).toEqual({ requestId: expect.any(String), sourceReference: expect.any(String), parentImportId: first })
  })

  it.each([
    ['empty', csv(''), 'Tệp rỗng.'],
    ['too large', csv('a'.repeat(5 * 1024 * 1024 + 1)), 'Tệp quá lớn (tối đa 5 MB).'],
    ['not CSV', new File(['x'], 'anh.png', { type: 'image/png' }), 'Chỉ nhận tệp CSV.'],
  ])('AC-S2-F27-004-05 refuses a %s file before any request', async (_, file, message) => {
    const sent = record()
    open('/tai-chinh/chi-so')
    fireEvent.click(await screen.findByRole('button', { name: 'Nhập chỉ số' }))
    fireEvent.change(screen.getByLabelText('Tệp chỉ số (CSV)'), { target: { files: [file] } })
    fireEvent.click(screen.getByRole('button', { name: 'Gửi tệp' }))
    expect(screen.getByText(message)).toBeInTheDocument()
    expect(posts(sent)).toEqual([])
  })

  it('AC-S2-F27-004-05 keeps the file when the server refuses it', async () => {
    failWith('post', '/api/finance/meter-imports', 400, 'VALIDATION_FAILED')
    await start(good())
    expect(await screen.findByText('Thông tin chưa hợp lệ. Hãy kiểm tra lại.')).toBeInTheDocument()
    expect(screen.getByText('chi-so.csv')).toBeInTheDocument()
  })

  it('AC-S2-F27-004-05 reloads the report when accept meets a newer revision', async () => {
    seed()
    const sent = record()
    const { user } = await start(good())
    await user.click(await screen.findByRole('button', { name: 'Chấp nhận' }))
    financeData.imports[0].revision = 5
    const reads = () => sent.filter((s) => s.method === 'GET' && s.path === `/meter-imports/${financeData.imports[0].id}`).length
    const before = reads()
    await user.click(inDialog().getByRole('button', { name: 'Chấp nhận' }))
    expect(await inDialog().findByText(/Dữ liệu vừa thay đổi/)).toBeInTheDocument()
    await waitFor(() => expect(reads()).toBeGreaterThan(before))
  })

  it('AC-S2-F27-004-06 uploads a supporting file and shows its id with a copy button', async () => {
    const sent = record()
    const { user } = open('/tai-chinh/chi-so')
    await user.click(await screen.findByRole('button', { name: 'Nhập chỉ số' }))
    await user.upload(screen.getByLabelText('Tệp chứng từ (CSV, TXT, JSON)'), new File(['so doc'], 'so-doc.txt', { type: 'text/plain' }))
    await user.click(screen.getByRole('button', { name: 'Tải tệp chứng từ' }))
    const copied = vi.spyOn(navigator.clipboard, 'writeText').mockResolvedValue()
    await user.click(await screen.findByRole('button', { name: 'Sao chép mã so-doc.txt' }))
    const id = financeData.evidence[0].id
    expect(screen.getByText(id)).toBeInTheDocument()
    expect(copied).toHaveBeenCalledWith(id)
    expect([posts(sent)[0].query.get('kind'), posts(sent)[0].type]).toEqual(['READING_SOURCE', 'text/plain'])
  })

  it('AC-S2-F27-004-07 saves an uploaded file and says when it is gone', async () => {
    const save = vi.spyOn(files, 'saveAs').mockImplementation(() => {})
    const { user } = open('/tai-chinh/chi-so')
    await user.click(await screen.findByRole('button', { name: 'Nhập chỉ số' }))
    await user.upload(screen.getByLabelText('Tệp chứng từ (CSV, TXT, JSON)'), new File(['so doc'], 'so-doc.txt', { type: 'text/plain' }))
    await user.click(screen.getByRole('button', { name: 'Tải tệp chứng từ' }))
    const download = await screen.findByRole('button', { name: 'Tải về so-doc.txt' })
    await user.click(download)
    await waitFor(() => expect(save).toHaveBeenCalledWith(expect.anything(), 'so-doc.txt'))
    financeData.evidence = []
    await user.click(download)
    expect(await screen.findByText('Không còn tệp này.')).toBeInTheDocument()
    expect(screen.queryByText('so doc')).not.toBeInTheDocument()
  })
})
