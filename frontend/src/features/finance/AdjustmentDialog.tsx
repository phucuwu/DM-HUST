import { useState } from 'react'
import { ErrorCode } from '../../api/errors'
import type { Invoice, InvoiceAdjustment } from '../../api/types'
import { finance as t } from '../../shared/messages'
import { TextInput } from '../../shared/ui/form'
import { post } from './api'
import { FinanceDialog } from './FinanceDialog'
import { useSource } from './SourceFields'
import { useRequestId } from './useRequestId'

// The backend's pattern for a difference, zero left out.
const DELTA = /^-?[1-9]\d{0,27}$/

export function AdjustmentDialog({ invoice, onDone, onClose }: { invoice: Invoice; onDone: () => void; onClose: () => void }) {
  const run = useRequestId()
  const source = useSource()
  const [delta, setDelta] = useState('')
  const deltaProblem = DELTA.test(delta.trim()) ? null : t.result.badDelta

  const send = () => {
    const body = { expectedRevision: invoice.revision, serviceMonth: invoice.billingMonth, deltaVnd: delta.trim(), ...source.body }
    return run(body, ({ requestId }) => post<InvoiceAdjustment>(`/invoices/${invoice.id}/adjustments`, { requestId, ...body }))
  }

  return (
    <FinanceDialog
      title={t.result.adjustTitle}
      detail={<p>{t.result.adjustWarning}</p>}
      confirmLabel={t.result.adjust}
      check={() => source.check() && !deltaProblem}
      send={send}
      refusals={{ [ErrorCode.CORRECTION_CONFLICT]: t.result.mismatch }}
      onDone={onDone}
      onClose={onClose}
    >
      {(errors) => (
        <>
          <TextInput label={t.result.delta} hint={t.result.deltaHint} value={delta} error={errors.deltaVnd ?? (source.tried ? deltaProblem : null)} onChange={(e) => setDelta(e.target.value)} />
          {source.fields(errors)}
        </>
      )}
    </FinanceDialog>
  )
}
