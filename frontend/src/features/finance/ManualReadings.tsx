import { memo, useCallback, useMemo, useState } from 'react'
import { useNavigate } from 'react-router'
import type { MeterImport } from '../../api/types'
import { fromLocalInput } from '../../shared/format'
import { useLanguage } from '../../shared/language'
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
  const options = useMemo(() => Object.fromEntries((meters.data ?? []).map((m) => [m.id, m.identifier])), [meters.data])
  const units = useMemo(() => new Map((meters.data ?? []).map((m) => [m.id, m.unit])), [meters.data])
  const unitOf = (meterId: string) => units.get(meterId) ?? ''
  const change = useCallback((key: number, patch: Partial<Row>) => setRows((all) => all.map((r) => (r.key === key ? { ...r, ...patch } : r))), [])
  const remove = useCallback((key: number) => setRows((all) => all.filter((r) => r.key !== key)), [])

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
        <ReadingRow key={r.key} row={r} number={i + 1} options={options} unit={unitOf(r.meterId)} tried={tried} removable={rows.length > 1} onChange={change} onRemove={remove} />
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

interface RowProps {
  row: Row
  number: number
  options: Record<string, string>
  unit: string
  tried: boolean
  removable: boolean
  onChange: (key: number, patch: Partial<Row>) => void
  onRemove: (key: number) => void
}

// Typing in one row draws only that row again.
const ReadingRow = memo(function ReadingRow({ row, number, options, unit, tried, removable, onChange, onRemove }: RowProps) {
  useLanguage() // no prop changes with the language, but the texts do
  return (
    <fieldset className="grid min-w-0 gap-3 rounded-xl border border-border-strong p-3 sm:grid-cols-3">
      <legend className="px-1 text-sm font-medium">{t.reading.row(number)}</legend>
      <SelectField label={t.reading.meter} options={options} value={row.meterId} error={tried && !row.meterId ? t.required : null} onChange={(e) => onChange(row.key, { meterId: e.target.value })} />
      <TextInput label={t.reading.observedAt} type="datetime-local" value={row.observedAt} error={tried && !row.observedAt ? t.required : null} onChange={(e) => onChange(row.key, { observedAt: e.target.value })} />
      <TextInput
        label={unit ? `${t.reading.value} (${unit})` : t.reading.value}
        inputMode="decimal"
        value={row.value}
        error={tried && !DECIMAL.test(row.value.trim()) ? t.decimal : null}
        onChange={(e) => onChange(row.key, { value: e.target.value })}
      />
      {removable && (
        <button type="button" className={`justify-self-start ${button}`} aria-label={t.reading.removeRow(number)} onClick={() => onRemove(row.key)}>
          {t.reading.remove}
        </button>
      )}
    </fieldset>
  )
})
