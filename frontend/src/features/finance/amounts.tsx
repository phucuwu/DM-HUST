import type { Invoice } from '../../api/types'
import { formatVndText } from '../../shared/format'
import { finance as t } from '../../shared/messages'
import { reasonText } from './helpers'

// A figure the server cannot give is never shown as zero (AC-S2-F27-008-03).
export function Amount({ value }: { value: string | null }) {
  return value === null ? <span className="text-muted">{t.incomplete}</span> : <span className="whitespace-nowrap tabular-nums">{formatVndText(value)}</span>
}

const KNOWN = ['netAdjustmentsVnd', 'netReceiptsVnd', 'outstandingVnd', 'creditVnd'] as const

export function Incomplete({ invoice }: { invoice: Invoice }) {
  if (invoice.complete) return null
  const known = KNOWN.filter((k) => invoice.knownAmounts[k] !== null)
  return (
    <div className="text-xs text-warning">
      {invoice.completenessReasons.map((r) => (
        <p key={r}>{reasonText(r)}</p>
      ))}
      {known.length > 0 && (
        <p>
          <span className="font-medium">{t.invoice.partial}</span>: {known.map((k) => `${t.invoice[k]} ${formatVndText(invoice.knownAmounts[k]!)}`).join('; ')}
        </p>
      )}
    </div>
  )
}
