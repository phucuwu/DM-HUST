import { useState } from 'react'
import type { Reading } from '../../api/types'
import { fromLocalInput, toLocalInput } from '../../shared/format'
import { finance as t } from '../../shared/messages'
import { TextArea, TextInput } from '../../shared/ui/form'
import { post } from './api'
import { evidenceProblem, useEvidence } from './evidence'
import { FileField } from './FileField'
import { FinanceDialog } from './FinanceDialog'
import { DECIMAL } from './helpers'
import { useRequestId } from './useRequestId'

const REASON_MAX = 1000

export function CorrectionDialog({ current, onDone, onClose }: { current: Reading; onDone: () => void; onClose: () => void }) {
  const run = useRequestId()
  const upload = useEvidence()
  const [value, setValue] = useState('')
  const [time, setTime] = useState(toLocalInput(current.observedAt))
  const [reason, setReason] = useState('')
  const [file, setFile] = useState<File | null>(null)
  const [rollover, setRollover] = useState<File | null>(null)
  const [tried, setTried] = useState(false)

  const reasonProblem = !reason.trim() ? t.required : [...reason.trim()].length > REASON_MAX ? t.tooLong(REASON_MAX) : null

  const check = () => {
    setTried(true)
    return DECIMAL.test(value.trim()) && !!time && !reasonProblem && !evidenceProblem(file) && (!rollover || !evidenceProblem(rollover))
  }

  const send = async () => {
    const evidence = await upload('CORRECTION', file!)
    const basis = rollover ? await upload('ROLLOVER', rollover) : null
    const body = {
      expectedRevision: current.revision,
      registerValue: value.trim(),
      // An untouched time keeps its seconds.
      observedAt: time === toLocalInput(current.observedAt) ? current.observedAt : fromLocalInput(time),
      unit: current.unit,
      evidenceReference: evidence.id,
      reason: reason.trim(),
      rolloverEvidenceReference: basis?.id ?? null,
    }
    return run(body, ({ requestId, correctionId }) => post<Reading>(`/readings/${current.readingId}/corrections`, { requestId, sourceCorrectionId: correctionId, ...body }))
  }

  return (
    <FinanceDialog title={t.correct.title} detail={<p>{t.correct.warning}</p>} confirmLabel={t.correct.action} check={check} send={send} onDone={onDone} onClose={onClose}>
      {(errors) => (
        <>
          <TextInput label={`${t.correct.value} (${current.unit})`} inputMode="decimal" value={value} error={errors.registerValue ?? (tried && !DECIMAL.test(value.trim()) ? t.decimal : null)} onChange={(e) => setValue(e.target.value)} />
          <TextInput label={t.reading.observedAt} type="datetime-local" value={time} error={errors.observedAt ?? (tried && !time ? t.required : null)} onChange={(e) => setTime(e.target.value)} />
          <TextArea label={t.correct.reason} value={reason} error={errors.reason ?? (tried ? reasonProblem : null)} onChange={(e) => setReason(e.target.value)} />
          <FileField label={t.evidence} file={file} onFile={setFile} error={tried ? evidenceProblem(file) : null} />
          <FileField label={t.correct.rollover} file={rollover} onFile={setRollover} error={tried && rollover ? evidenceProblem(rollover) : null} />
        </>
      )}
    </FinanceDialog>
  )
}
