import { Copy } from 'lucide-react'
import { useState } from 'react'
import { ErrorCode, isApiError } from '../../api/errors'
import type { TransferInstructions } from '../../api/types'
import { formatVndText } from '../../shared/format'
import { invoices, messageFor } from '../../shared/messages'
import { ErrorState } from '../../shared/ui/ErrorState'
import { LoadingState } from '../../shared/ui/LoadingState'
import { card } from '../applications/helpers'
import { button } from '../housing/helpers'
import { useInstructions } from './api'

// Everything shown here is the server's answer; without one there is no account to show.
export function TransferBlock({ invoiceId }: { invoiceId: string }) {
  const t = invoices.transfer
  const query = useInstructions(invoiceId)
  const unavailable = isApiError(query.error) && query.error.code === ErrorCode.PAYMENT_BALANCE_UNAVAILABLE
  return (
    <section aria-labelledby="transfer-title" className={`${card} min-w-0`}>
      <h2 id="transfer-title" className="text-base font-semibold">
        {t.title}
      </h2>
      <div className="mt-3 min-w-0">
        {query.isPending ? (
          <LoadingState />
        ) : query.isError ? (
          <ErrorState title={unavailable ? messageFor(ErrorCode.PAYMENT_BALANCE_UNAVAILABLE) : t.failed} onRetry={() => void query.refetch()} />
        ) : (
          <Instructions data={query.data} />
        )}
      </div>
    </section>
  )
}

function Instructions({ data }: { data: TransferInstructions }) {
  const t = invoices.transfer
  const [copied, setCopied] = useState<string | null>(null)
  if (!('fields' in data)) return <p className="text-sm">{data.state === 'SETTLED' ? t.settled : t.unavailable}</p>

  const { fields } = data
  // [label, what is shown, what is copied]
  const rows: [string, string, string][] = [
    [t.bank, fields.bank, fields.bank],
    [t.beneficiary, fields.beneficiary, fields.beneficiary],
    [t.accountNumber, fields.accountNumber, fields.accountNumber],
    [t.content, fields.invoiceReference, fields.invoiceReference],
    [t.suggested, formatVndText(fields.suggestedVnd), fields.suggestedVnd],
  ]
  const copy = async (label: string, value: string) => {
    await navigator.clipboard.writeText(value)
    setCopied(label)
  }
  return (
    <div className="grid grid-cols-1 gap-4">
      <dl className="grid grid-cols-1 gap-3">
        {rows.map(([label, shown, value]) => (
          <div key={label} className="grid grid-cols-[minmax(0,1fr)_auto] items-center gap-x-3">
            <dt className="text-xs text-muted">{label}</dt>
            <dd className="col-start-1 row-start-2 mt-0.5 break-all text-sm font-medium">{shown}</dd>
            <dd className="col-start-2 row-span-2 row-start-1">
              <button type="button" aria-label={t.copy(label)} onClick={() => void copy(label, value)} className={`${button} inline-flex items-center`}>
                <Copy className="size-4" aria-hidden />
              </button>
            </dd>
          </div>
        ))}
      </dl>
      <p role="status" className="sr-only">
        {copied && `${t.copied}: ${copied}`}
      </p>
      {data.state === 'AVAILABLE' && (
        <>
          <img src={`data:image/png;base64,${data.qrPngBase64}`} alt={t.qrAlt} className="h-auto w-full max-w-60 justify-self-center" />
          <p className="text-sm text-muted">{t.qrNote}</p>
        </>
      )}
      <p className="text-sm text-muted">{t.oneNote}</p>
    </div>
  )
}
