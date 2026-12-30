import { useState } from 'react'
import { useNavigate } from 'react-router'
import type { MeterImport } from '../../api/types'
import { fromLocalInput } from '../../shared/format'
import { finance as t } from '../../shared/messages'
import { SelectField } from '../../shared/ui/fields'
import { Notice, TextInput } from '../../shared/ui/form'
import { paths } from '../auth/permissions'
import { button, primary } from '../housing/helpers'
import { post } from './api'
import { evidenceProblem, useEvidence } from './evidence'
import { FileField } from './FileField'
import { DECIMAL } from './helpers'
import { useAllMeters } from './queries'
import { useRequestId } from './useRequestId'
import { useSubmit } from './useSubmit'

const MAX_ROWS = 500

interface Row {
  key: number
  meterId: string
  observedAt: string
  value: string
}

const emptyRow = (key: number): Row => ({ key, meterId: '', observedAt: '', value: '' })

export function ManualReadings() {
  const navigate = useNavigate()
  const meters = useAllMeters()
  const upload = useEvidence()
  const run = useRequestId()
  const sending = useSubmit()
  const [rows, setRows] = useState([emptyRow(0)])
  const [file, setFile] = useState<File | null>(null)
  const [tried, setTried] = useState(false)
  const options = Object.fromEntries((meters.data ?? []).map((m) => [m.id, m.identifier]))
  const unitOf = (meterId: string) => meters.data?.find((m) => m.id === meterId)?.unit ?? ''
  const change = (key: number, patch: Partial<Row>) => setRows((all) => all.map((r) => (r.key === key ? { ...r, ...patch } : r)))

  const send = () => {
    setTried(true)
    sending.reset()
    if (rows.some((r) => !r.meterId || !r.observedAt || !DECIMAL.test(r.value.trim())) || evidenceProblem(file)) return
    void sending.submit(async () => {
      const { id } = await upload('READING_SOURCE', file!)
      const values = rows.map((r) => ({
        meterId: r.meterId,
        observedAt: fromLocalInput(r.observedAt),
        registerValue: r.value.trim(),
        unit: unitOf(r.meterId),
        evidenceReference: id,
      }))
      const source = await upload('READING_SOURCE', JSON.stringify(values))
      const body = { sourceReference: source.id, rows: values }
      const report = await run(body, ({ requestId }) => post<MeterImport>('/meter-imports', { requestId, ...body }))
      void navigate(paths.meterImport(report.id))
    })
  }

  return (
    <div className="grid min-w-0 gap-4">
      {sending.message && <Notice tone="danger">{sending.message}</Notice>}
      {rows.map((r, i) => (
        <fieldset key={r.key} className="grid min-w-0 gap-3 rounded-xl border border-border-strong p-3 sm:grid-cols-3">
          <legend className="px-1 text-sm font-medium">{t.reading.row(i + 1)}</legend>
          <SelectField label={t.reading.meter} options={options} value={r.meterId} error={tried && !r.meterId ? t.required : null} onChange={(e) => change(r.key, { meterId: e.target.value })} />
          <TextInput label={t.reading.observedAt} type="datetime-local" value={r.observedAt} error={tried && !r.observedAt ? t.required : null} onChange={(e) => change(r.key, { observedAt: e.target.value })} />
          <TextInput
            label={unitOf(r.meterId) ? `${t.reading.value} (${unitOf(r.meterId)})` : t.reading.value}
            inputMode="decimal"
            value={r.value}
            error={tried && !DECIMAL.test(r.value.trim()) ? t.decimal : null}
            onChange={(e) => change(r.key, { value: e.target.value })}
          />
          {rows.length > 1 && (
            <button type="button" className={`justify-self-start ${button}`} aria-label={t.reading.removeRow(i + 1)} onClick={() => setRows((all) => all.filter((x) => x.key !== r.key))}>
              {t.reading.remove}
            </button>
          )}
        </fieldset>
      ))}
      <button type="button" className={`justify-self-start ${button}`} disabled={rows.length >= MAX_ROWS} onClick={() => setRows((all) => [...all, emptyRow(all[all.length - 1].key + 1)])}>
        {t.reading.addRow}
      </button>
      <FileField label={t.evidence} file={file} onFile={setFile} error={tried ? evidenceProblem(file) : null} />
      <button type="button" className={`justify-self-start ${primary}`} disabled={sending.busy} onClick={send}>
        {sending.retry ? t.retry : t.reading.check}
      </button>
    </div>
  )
}
