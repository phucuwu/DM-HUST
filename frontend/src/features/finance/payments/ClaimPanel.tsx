import { useCallback, useState } from 'react'
import { ErrorCode, isApiError } from '../../../api/errors'
import type { QueueClaim } from '../../../api/types'
import { formatDate, formatDateTime, formatVndText } from '../../../shared/format'
import { messageFor, pages, payments } from '../../../shared/messages'
import { Field } from '../../../shared/ui/Field'
import { Notice, TextArea } from '../../../shared/ui/form'
import { card } from '../../applications/helpers'
import { saveAs } from '../../applications/files'
import { button } from '../../housing/helpers'
import { Amount } from '../amounts'
import { FinanceDialog } from '../FinanceDialog'
import { StudentName } from '../names'
import type { useRequestId } from '../useRequestId'
import { claimEvidence, paymentKeys, rejectClaim, useClaimInvoice, useClaimStudent, useReload } from './api'
import { ConfirmForm } from './ConfirmForm'

type Run = ReturnType<typeof useRequestId>

interface Props {
  claim: QueueClaim
  confirmRun: Run
  rejectRun: Run
  onClose: () => void
  onDecided: (message: { tone: 'success' | 'danger'; text: string }) => void
}

const EXTENSION: Record<string, string> = { 'application/pdf': 'pdf', 'image/jpeg': 'jpg', 'image/png': 'png' }
const codeOf = (cause: unknown) => (isApiError(cause) ? cause.code : ErrorCode.UNKNOWN)

export function ClaimPanel({ claim, confirmRun, rejectRun, onClose, onDecided }: Props) {
  const t = payments.claims
  const invoice = useClaimInvoice(claim.invoiceId)
  const student = useClaimStudent(claim.studentAccountId)
  const { reload, onConflict } = useReload()
  const [confirmed, setConfirmed] = useState(false)
  const [rejecting, setRejecting] = useState(false)
  const [reason, setReason] = useState('')
  const [problem, setProblem] = useState<string | null>(null)
  const [failure, setFailure] = useState<string | null>(null)
  // Stable, or the dialog takes the focus back on every key.
  const closeReject = useCallback(() => setRejecting(false), [])

  const download = async () => {
    setFailure(null)
    try {
      const file = await claimEvidence(claim.id)
      saveAs(file, `payment-claim.${EXTENSION[file.type] ?? 'bin'}`)
    } catch (cause) {
      setFailure(messageFor(codeOf(cause)))
    }
  }

  // A claim that someone else decided or the student withdrew closes the panel with that message.
  const reject = async () => {
    try {
      await onConflict(rejectRun([claim.id, reason.trim()], ({ requestId }) => rejectClaim(claim.id, requestId, reason.trim())), paymentKeys.claims)
      return null
    } catch (cause) {
      if (codeOf(cause) === ErrorCode.PAYMENT_CLAIM_STATE_CONFLICT) return messageFor(ErrorCode.PAYMENT_CLAIM_STATE_CONFLICT)
      throw cause
    }
  }

  return (
    <section aria-labelledby="claim-title" className={`${card} grid min-w-0 grid-cols-1 gap-4`}>
      <div className="flex flex-wrap items-center justify-between gap-3">
        <h2 id="claim-title" className="text-base font-semibold">
          {t.panel}
        </h2>
        <button type="button" className={button} onClick={onClose}>
          {t.close}
        </button>
      </div>
      <dl className="grid grid-cols-2 gap-3">
        <Field label={t.student} value={<StudentName id={claim.studentAccountId} student={student.data} />} />
        <Field label={t.invoice} value={<span className="break-all">{invoice.data?.reference ?? claim.invoiceId}</span>} />
        <Field label={t.outstanding} value={invoice.data ? <Amount value={invoice.data.outstandingVnd} /> : '—'} />
        <Field label={t.submittedAt} value={formatDateTime(claim.submittedAt)} />
        <Field label={t.reportedDate} value={formatDate(claim.reportedDate)} />
        <Field label={t.reportedAmount} value={formatVndText(claim.reportedAmountVnd)} />
        <Field label={t.reportedReference} value={<span className="break-all">{claim.reportedReference}</span>} />
      </dl>
      {invoice.isError && <Notice tone="warning">{t.invoiceFailed}</Notice>}
      {failure && <Notice tone="danger">{failure}</Notice>}
      <div className="flex flex-wrap gap-2">
        <button type="button" className={button} onClick={() => void download()}>
          {t.download}
        </button>
        {!confirmed && (
          <button type="button" className={button} onClick={() => setRejecting(true)}>
            {t.reject}
          </button>
        )}
      </div>
      <ConfirmForm claim={claim} run={confirmRun} onConfirmed={() => setConfirmed(true)} />
      {rejecting && (
        <FinanceDialog
          title={t.reject}
          detail={<p>{t.rejectDetail}</p>}
          confirmLabel={t.reject}
          danger
          check={() => {
            setProblem(reason.trim() ? null : pages.common.reasonRequired)
            return reason.trim() !== ''
          }}
          send={reject}
          onDone={(conflict) => {
            reload(paymentKeys.claims)
            onDecided(conflict ? { tone: 'danger', text: conflict } : { tone: 'success', text: t.rejected })
          }}
          onClose={closeReject}
        >
          {(errors) => <TextArea label={t.rejectReason} value={reason} error={problem ?? errors.reason} onChange={(e) => setReason(e.target.value)} />}
        </FinanceDialog>
      )}
    </section>
  )
}
