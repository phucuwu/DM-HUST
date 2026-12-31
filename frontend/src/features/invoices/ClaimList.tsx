import { useState } from 'react'
import { ErrorCode, isApiError } from '../../api/errors'
import type { MyInvoice, PaymentClaim } from '../../api/types'
import { formatDate, formatDateTime, formatVndText } from '../../shared/format'
import { invoices, messageFor } from '../../shared/messages'
import { ConfirmDialog } from '../../shared/ui/Dialog'
import { Field } from '../../shared/ui/Field'
import { StatusBadge } from '../../shared/ui/fields'
import { Notice } from '../../shared/ui/form'
import { card } from '../applications/helpers'
import { saveAs } from '../applications/files'
import { isRetryable } from '../finance/errors'
import { useRequestId } from '../finance/useRequestId'
import { button, primary } from '../housing/helpers'
import { claimEvidence, useReloadInvoice, withdrawClaim } from './api'
import { ClaimForm } from './ClaimForm'
import { claimTone } from './helpers'

type Message = { tone: 'success' | 'danger'; text: string }

const EXTENSION: Record<string, string> = { 'application/pdf': 'pdf', 'image/jpeg': 'jpg', 'image/png': 'png' }
const codeOf = (cause: unknown) => (isApiError(cause) ? cause.code : ErrorCode.UNKNOWN)

export function ClaimList({ invoice }: { invoice: MyInvoice }) {
  const t = invoices.claim
  const reload = useReloadInvoice(invoice.id)
  const run = useRequestId()
  // Its own, so a withdrawal does not drop the id of a claim whose answer was lost.
  const runWithdraw = useRequestId()
  // null: closed. `prior`: the claim that is sent again.
  const [form, setForm] = useState<{ prior: string | null } | null>(null)
  const [withdrawing, setWithdrawing] = useState<string | null>(null)
  const [busy, setBusy] = useState(false)
  const [message, setMessage] = useState<Message | null>(null)
  const [dialogError, setDialogError] = useState<string | null>(null)

  const done = (next: Message) => {
    setForm(null)
    setWithdrawing(null)
    setMessage(next)
    reload()
  }

  const withdraw = async (claimId: string) => {
    setBusy(true)
    setDialogError(null)
    try {
      await runWithdraw(['withdraw', claimId], ({ requestId }) => withdrawClaim(claimId, requestId))
      done({ tone: 'success', text: t.withdrawn })
    } catch (cause) {
      const code = codeOf(cause)
      if (code === ErrorCode.PAYMENT_CLAIM_STATE_CONFLICT) done({ tone: 'danger', text: messageFor(code) })
      else setDialogError(isRetryable(cause) ? t.lost : messageFor(code))
    } finally {
      setBusy(false)
    }
  }

  const download = async (claimId: string) => {
    setMessage(null)
    try {
      const file = await claimEvidence(claimId)
      saveAs(file, `payment-claim.${EXTENSION[file.type] ?? 'bin'}`)
    } catch (cause) {
      setMessage({ tone: 'danger', text: messageFor(codeOf(cause)) })
    }
  }

  return (
    <section aria-labelledby="claims-title" className="grid min-w-0 grid-cols-1 gap-3">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <h2 id="claims-title" className="text-base font-semibold">
          {invoices.claims}
        </h2>
        <button type="button" className={primary} onClick={() => setForm({ prior: null })}>
          {t.report}
        </button>
      </div>
      {message && <Notice tone={message.tone}>{message.text}</Notice>}
      {invoice.claims.length === 0 ? (
        <p className="text-sm text-muted">{invoices.noClaims}</p>
      ) : (
        <ul className="grid grid-cols-1 gap-3">
          {invoice.claims.map((claim) => (
            <Claim
              key={claim.id}
              claim={claim}
              onDownload={() => void download(claim.id)}
              onWithdraw={() => {
                setDialogError(null)
                setWithdrawing(claim.id)
              }}
              onAgain={() => setForm({ prior: claim.id })}
            />
          ))}
        </ul>
      )}
      {form && (
        <ClaimForm
          invoiceId={invoice.id}
          priorClaimId={form.prior}
          run={run}
          onSent={() => done({ tone: 'success', text: t.sent })}
          onConflict={(code) => done({ tone: 'danger', text: messageFor(code) })}
          onClose={() => setForm(null)}
        />
      )}
      {withdrawing && (
        <ConfirmDialog
          title={t.withdraw}
          confirmLabel={t.withdraw}
          busy={busy}
          onConfirm={() => void withdraw(withdrawing)}
          onClose={() => setWithdrawing(null)}
          detail={
            <div className="grid gap-3">
              {dialogError && <Notice tone="danger">{dialogError}</Notice>}
              <p>{t.withdrawDetail}</p>
            </div>
          }
        />
      )}
    </section>
  )
}

function Claim({ claim, onDownload, onWithdraw, onAgain }: { claim: PaymentClaim; onDownload: () => void; onWithdraw: () => void; onAgain: () => void }) {
  const t = invoices.claim
  return (
    <li className={`${card} min-w-0`}>
      <StatusBadge tone={claimTone[claim.status]}>{invoices.claimStatus[claim.status]}</StatusBadge>
      <dl className="mt-3 grid grid-cols-2 gap-3 sm:grid-cols-3">
        <Field label={t.reportedDate} value={formatDate(claim.reportedDate)} />
        <Field label={invoices.amount} value={formatVndText(claim.reportedAmountVnd)} />
        <Field label={t.reportedReference} value={<span className="break-all">{claim.reportedReference}</span>} />
        <Field label={t.reportedAt} value={formatDateTime(claim.submittedAt)} />
        {claim.decisionAt && <Field label={t.decidedAt} value={formatDateTime(claim.decisionAt)} />}
        {claim.permittedReason && <Field label={invoices.reason} value={claim.permittedReason} />}
      </dl>
      <div className="mt-3 flex flex-wrap gap-2">
        <button type="button" className={button} onClick={onDownload}>
          {t.download}
        </button>
        {claim.status === 'PENDING' && (
          <button type="button" className={button} onClick={onWithdraw}>
            {t.withdraw}
          </button>
        )}
        {(claim.status === 'REJECTED' || claim.status === 'WITHDRAWN') && (
          <button type="button" className={button} onClick={onAgain}>
            {t.again}
          </button>
        )}
      </div>
    </li>
  )
}
