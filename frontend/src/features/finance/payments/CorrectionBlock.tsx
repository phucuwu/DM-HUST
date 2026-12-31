import { useCallback, useMemo, useState } from 'react'
import { useLocation } from 'react-router'
import type { PostingCorrection } from '../../../api/types'
import { formatDate, formatVndText } from '../../../shared/format'
import { useLanguage } from '../../../shared/language'
import { pages, payments } from '../../../shared/messages'
import { Field } from '../../../shared/ui/Field'
import { SelectField } from '../../../shared/ui/fields'
import { Notice, TextArea, TextInput } from '../../../shared/ui/form'
import { card } from '../../applications/helpers'
import { primary } from '../../housing/helpers'
import { FinanceDialog } from '../FinanceDialog'
import { StudentName } from '../names'
import { useRequestId } from '../useRequestId'
import { correctPosting, paymentKeys, useClaimChoices, useClaimInvoice, useClaimStudent, useReload } from './api'
import { UUID } from './helpers'

type Result = { tone: 'success' | 'warning'; text: string }

export function CorrectionBlock() {
  const t = payments.correction
  const language = useLanguage()
  // Set by the link of a confirm result; the code never goes into the address.
  const from = useLocation().state as { postingId?: string; invoiceId?: string } | null
  const claims = useClaimChoices()
  const run = useRequestId()
  const { reload, onConflict } = useReload()
  const [postingId, setPostingId] = useState(from?.postingId ?? '')
  const [reason, setReason] = useState('')
  const [target, setTarget] = useState('')
  const [errors, setErrors] = useState<Record<string, string>>({})
  const [asking, setAsking] = useState(false)
  const [result, setResult] = useState<Result | null>(null)
  const close = useCallback(() => setAsking(false), [])
  // The invoice of the posting is known only when it came from a confirm result.
  const excluded = from?.invoiceId && postingId === from.postingId ? from.invoiceId : null
  const targets = useMemo(() => (claims.data?.items ?? []).filter((c) => c.invoiceId !== excluded), [claims.data, excluded])
  const options = useMemo(
    () => ({ '': t.noTarget, ...Object.fromEntries(targets.map((c) => [c.id, `${c.reportedReference} · ${formatVndText(c.reportedAmountVnd)} · ${formatDate(c.reportedDate)}`])) }),
    // eslint-disable-next-line react-hooks/exhaustive-deps -- amounts and dates follow the language
    [targets, t, language],
  )

  // Two claims may report the same reference, amount and date, so the invoice and the student are shown.
  const chosen = targets.find((c) => c.id === target)
  const invoice = useClaimInvoice(chosen?.invoiceId ?? '')
  const student = useClaimStudent(chosen?.studentAccountId ?? '')
  const destination = chosen && (
    <dl className="grid grid-cols-2 gap-3">
      <Field label={payments.claims.student} value={<StudentName id={chosen.studentAccountId} student={student.data} />} />
      <Field label={payments.claims.invoice} value={<span className="break-all">{invoice.data?.reference ?? chosen.invoiceId}</span>} />
    </dl>
  )

  const ask = () => {
    const found: Record<string, string> = {}
    if (!postingId.trim()) found.postingId = pages.common.required
    else if (!UUID.test(postingId.trim())) found.postingId = payments.problem.code
    if (!reason.trim()) found.reason = pages.common.required
    if (target && !(invoice.data && student.data)) found.target = invoice.isError || student.isError ? t.targetFailed : t.targetLoading
    setErrors(found)
    setResult(null)
    if (Object.keys(found).length === 0) setAsking(true)
  }

  const send = () => {
    const body = { reason: reason.trim(), ...(target && { targetClaimId: target }) }
    return run([postingId.trim(), body], ({ requestId }) =>
      onConflict(correctPosting(postingId.trim(), { requestId, ...body }), paymentKeys.exceptions, paymentKeys.claims, paymentKeys.invoice),
    )
  }

  const done = (correction: PostingCorrection) => {
    reload(paymentKeys.exceptions, paymentKeys.claims, paymentKeys.invoice)
    // A target that could not be used is left out by the server without an error.
    setResult(
      correction.correctedPostingId
        ? { tone: 'success', text: t.moved }
        : target
          ? { tone: 'warning', text: t.notMoved }
          : { tone: 'success', text: t.reversed },
    )
    setAsking(false)
    setPostingId('')
    setReason('')
    setTarget('')
  }

  return (
    <section aria-labelledby="correction-title" className={`${card} grid min-w-0 grid-cols-1 gap-4`}>
      <div>
        <h2 id="correction-title" className="text-base font-semibold">
          {t.title}
        </h2>
        <p className="mt-1 text-xs text-muted">{t.hint}</p>
      </div>
      {result && <Notice tone={result.tone}>{result.text}</Notice>}
      <TextInput label={t.postingId} value={postingId} error={errors.postingId} onChange={(e) => setPostingId(e.target.value)} />
      <TextArea label={t.reason} value={reason} error={errors.reason} onChange={(e) => setReason(e.target.value)} />
      <SelectField
        label={t.target}
        allowEmpty={false}
        options={options}
        value={target}
        error={errors.target}
        onChange={(e) => setTarget(e.target.value)}
      />
      {destination}
      <div>
        <button type="button" className={primary} onClick={ask}>
          {t.submit}
        </button>
      </div>
      {asking && <FinanceDialog title={t.title} detail={
            <div className="grid gap-3">
              <p>{t.detail}</p>
              {destination}
            </div>
          } confirmLabel={t.submit} danger send={send} onDone={done} onClose={close} />}
    </section>
  )
}
