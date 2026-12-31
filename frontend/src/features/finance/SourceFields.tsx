import { useState } from 'react'
import { finance as t } from '../../shared/messages'
import { TextArea, TextInput } from '../../shared/ui/form'
import type { FieldErrors } from './useSubmit'

const UUID = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i
const REASON_MAX = 1000

// The source correction and the reason that a reopen and an adjustment both name.
export function useSource() {
  const [source, setSource] = useState('')
  const [reason, setReason] = useState('')
  const [tried, setTried] = useState(false)
  const sourceProblem = UUID.test(source.trim()) ? null : t.result.badSource
  const reasonProblem = !reason.trim() ? t.required : [...reason.trim()].length > REASON_MAX ? t.tooLong(REASON_MAX) : null
  return {
    tried,
    body: { sourceCorrectionReference: source.trim(), reason: reason.trim() },
    check: () => {
      setTried(true)
      return !sourceProblem && !reasonProblem
    },
    fields: (errors: FieldErrors) => (
      <>
        <TextInput
          label={t.result.source}
          hint={t.result.sourceHint}
          value={source}
          error={errors.sourceCorrectionReference ?? (tried ? sourceProblem : null)}
          onChange={(e) => setSource(e.target.value)}
        />
        <TextArea label={t.correct.reason} value={reason} error={errors.reason ?? (tried ? reasonProblem : null)} onChange={(e) => setReason(e.target.value)} />
      </>
    ),
  }
}
