import { useId, useRef, useState, type FormEvent } from 'react'
import { ErrorCode, isApiError } from '../../api/errors'
import { fieldMessage, invoices, localize, messageFor, pages } from '../../shared/messages'
import { Dialog } from '../../shared/ui/Dialog'
import { Notice, TextInput } from '../../shared/ui/form'
import { button, primary } from '../housing/helpers'
import type { useRequestId } from '../finance/useRequestId'
import { isRetryable } from '../finance/errors'
import { submitClaim } from './api'

const MAX_BYTES = 5_242_880
const TYPES: Record<string, string> = { pdf: 'application/pdf', jpg: 'image/jpeg', jpeg: 'image/jpeg', png: 'image/png' }

const typeOf = (file: File) => file.type || TYPES[file.name.split('.').pop()!.toLowerCase()] || ''

function fileProblem(file: File | null) {
  const t = invoices.claim
  if (!file) return t.fileRequired
  if (file.size === 0) return t.fileEmpty
  if (file.size > MAX_BYTES) return t.fileTooLarge
  return Object.values(TYPES).includes(typeOf(file)) ? null : t.fileType
}

interface Props {
  invoiceId: string
  priorClaimId: string | null
  // Held by the caller, so that a send with a lost answer keeps its id after the form is closed.
  run: ReturnType<typeof useRequestId>
  onSent: () => void
  onConflict: (code: string) => void
  onClose: () => void
}

export function ClaimForm({ invoiceId, priorClaimId, run, onSent, onConflict, onClose }: Props) {
  const t = invoices.claim
  const [date, setDate] = useState('')
  const [amount, setAmount] = useState('')
  const [reference, setReference] = useState('')
  const [file, setFile] = useState<File | null>(null)
  const [errors, setErrors] = useState<Record<string, string>>({})
  const [notice, setNotice] = useState<string | null>(null)
  const [busy, setBusy] = useState(false)
  const input = useRef<HTMLInputElement>(null)
  const fileId = useId()

  const send = async (event: FormEvent) => {
    event.preventDefault()
    if (busy) return
    const found: Record<string, string> = {}
    if (!date) found.reportedDate = pages.common.required
    if (!amount.trim()) found.reportedAmountVnd = pages.common.required
    else if (!/^[1-9]\d{0,27}$/.test(amount.trim())) found.reportedAmountVnd = t.amountInvalid
    if (!reference.trim()) found.reportedReference = pages.common.required
    const problem = fileProblem(file)
    if (problem) found.evidence = problem
    setErrors(found)
    setNotice(null)
    if (Object.keys(found).length > 0 || !file) return

    const fields = { reportedDate: date, reportedAmountVnd: amount.trim(), reportedReference: reference.trim(), ...(priorClaimId && { priorClaimId }) }
    setBusy(true)
    try {
      await run(['claim', invoiceId, fields, file.name, file.size, file.lastModified], ({ requestId }) => {
        const body = new FormData()
        body.append('requestId', requestId)
        for (const [name, value] of Object.entries(fields)) body.append(name, value)
        body.append('evidence', file.type ? file : file.slice(0, file.size, typeOf(file)), file.name)
        return submitClaim(invoiceId, body)
      })
      onSent()
    } catch (cause) {
      setBusy(false)
      const code = isApiError(cause) ? cause.code : ErrorCode.UNKNOWN
      if (code === ErrorCode.PAYMENT_CLAIM_STATE_CONFLICT) return onConflict(code)
      if (isApiError(cause) && code === ErrorCode.VALIDATION_FAILED) {
        setErrors(Object.fromEntries(cause.details.map((d) => [d.field, fieldMessage(d.code)])))
        return setNotice(pages.common.checkInput)
      }
      setNotice(isRetryable(cause) ? t.lost : messageFor(code))
    }
  }

  return (
    <Dialog title={priorClaimId ? t.again : t.report} onClose={onClose}>
      <form noValidate onSubmit={(e) => void send(e)} className="grid grid-cols-1 gap-4 text-foreground">
        {notice && <Notice tone="danger">{notice}</Notice>}
        <TextInput type="date" label={t.date} value={date} error={errors.reportedDate} onChange={(e) => setDate(e.target.value)} />
        <TextInput inputMode="numeric" label={t.amount} value={amount} error={errors.reportedAmountVnd} onChange={(e) => setAmount(e.target.value)} />
        <TextInput label={t.bankReference} value={reference} error={errors.reportedReference} onChange={(e) => setReference(e.target.value)} />
        <div className="min-w-0">
          <label htmlFor={fileId} className="text-sm font-medium">
            {t.file}
          </label>
          <div className="mt-1.5 flex flex-wrap items-center gap-3">
            <button type="button" onClick={() => input.current?.click()} className={button}>
              {t.choose}
            </button>
            <span className="min-w-0 break-all text-sm text-muted">{file?.name ?? t.none}</span>
          </div>
          <input
            id={fileId}
            ref={input}
            type="file"
            accept="application/pdf,image/jpeg,image/png"
            tabIndex={-1}
            className="hidden"
            onChange={(e) => {
              const chosen = e.target.files?.[0]
              e.target.value = ''
              if (chosen) setFile(chosen)
            }}
          />
          {errors.evidence && <p className="mt-1.5 text-xs text-danger">{localize(errors.evidence)}</p>}
        </div>
        <div className="flex flex-wrap justify-end gap-2">
          <button type="button" onClick={onClose} className={button}>
            {pages.common.cancel}
          </button>
          <button type="submit" disabled={busy} aria-busy={busy} className={primary}>
            {busy ? t.sending : t.send}
          </button>
        </div>
      </form>
    </Dialog>
  )
}
