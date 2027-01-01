import { useQueryClient } from '@tanstack/react-query'
import { useMemo, useState } from 'react'
import type { Meter, MeterAssignment } from '../../api/types'
import { fromLocalInput } from '../../shared/format'
import { finance as t } from '../../shared/messages'
import { SelectField } from '../../shared/ui/fields'
import { TextArea, TextInput } from '../../shared/ui/form'
import { financeKeys, post } from './api'
import { useEvidence } from './evidence'
import { FinanceDialog } from './FinanceDialog'
import { DECIMAL } from './helpers'
import { useAllMeters } from './queries'
import { useRequestId } from './useRequestId'

export function ReplaceDialog({ meter, assignment, onClose }: { meter: Meter; assignment: MeterAssignment; onClose: () => void }) {
  const client = useQueryClient()
  const run = useRequestId()
  const upload = useEvidence()
  const meters = useAllMeters()
  const [newMeterId, setNewMeterId] = useState('')
  const [time, setTime] = useState('')
  const [oldValue, setOldValue] = useState('')
  const [newValue, setNewValue] = useState('')
  const [reason, setReason] = useState('')
  const [tried, setTried] = useState(false)
  const options = useMemo(
    () => Object.fromEntries((meters.data ?? []).filter((m) => m.utility === meter.utility && m.id !== meter.id).map((m) => [m.id, m.identifier])),
    [meters.data, meter.utility, meter.id],
  )
  const value = (v: string) => (tried && !DECIMAL.test(v.trim()) ? t.decimal : null)

  const check = () => {
    setTried(true)
    return !!newMeterId && !!time && DECIMAL.test(oldValue.trim()) && DECIMAL.test(newValue.trim()) && !!reason.trim() && [...reason.trim()].length <= 1000
  }

  const send = async () => {
    const boundary = fromLocalInput(time)
    const observation = (meterId: string, registerValue: string) => ({ meterId, observedAt: boundary, registerValue: registerValue.trim(), unit: meter.unit })
    // The retained proof the backend reads both values from (contract difference D-01).
    const proof = {
      version: 'v1',
      oldMeterId: meter.id,
      newMeterId,
      effectiveBoundary: boundary,
      observations: [observation(meter.id, oldValue), observation(newMeterId, newValue)],
      reason: reason.trim(),
    }
    const evidence = await upload('REPLACEMENT', JSON.stringify(proof))
    const body = { assignmentId: assignment.id, expectedRevision: assignment.revision, newMeterId, boundary, evidenceReference: evidence.id, reason: reason.trim() }
    return run(body, ({ requestId }) => post<unknown>('/meter-replacements', { requestId, ...body }))
  }

  return (
    <FinanceDialog
      title={t.replace.action}
      confirmLabel={t.replace.action}
      check={check}
      send={send}
      onDone={() => {
        void client.invalidateQueries({ queryKey: financeKeys.all })
        onClose()
      }}
      onClose={onClose}
    >
      {(errors) => (
        <>
          <SelectField
            label={t.replace.newMeter}
            options={options}
            value={newMeterId}
            error={errors.newMeterId ?? (tried && !newMeterId ? t.required : null)}
            onChange={(e) => setNewMeterId(e.target.value)}
          />
          <TextInput label={t.replace.boundary} type="datetime-local" value={time} error={errors.boundary ?? (tried && !time ? t.required : null)} onChange={(e) => setTime(e.target.value)} />
          <TextInput label={`${t.replace.oldValue} (${meter.unit})`} inputMode="decimal" value={oldValue} error={value(oldValue)} onChange={(e) => setOldValue(e.target.value)} />
          <TextInput label={`${t.replace.newValue} (${meter.unit})`} inputMode="decimal" value={newValue} error={value(newValue)} onChange={(e) => setNewValue(e.target.value)} />
          <TextArea label={t.correct.reason} maxLength={1000} value={reason} error={errors.reason ?? (tried && !reason.trim() ? t.required : null)} onChange={(e) => setReason(e.target.value)} />
        </>
      )}
    </FinanceDialog>
  )
}
