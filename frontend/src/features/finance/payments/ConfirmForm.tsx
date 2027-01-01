import { useMemo, useState, type FormEvent } from 'react'
import { Link } from 'react-router'
import type { ClaimDecision, QueueClaim } from '../../../api/types'
import { formatDateTime } from '../../../shared/format'
import { useLanguage } from '../../../shared/language'
import { payments } from '../../../shared/messages'
import { Field } from '../../../shared/ui/Field'
import { SelectField } from '../../../shared/ui/fields'
import { Notice, TextInput } from '../../../shared/ui/form'
import { paths } from '../../auth/permissions'
import { button, primary } from '../../housing/helpers'
import { FileField } from '../FileField'
import { todayVietnam } from '../helpers'
import type { useRequestId } from '../useRequestId'
import { useSubmit } from '../useSubmit'
import { confirmClaim, paymentKeys, useAccountChoices, useExceptionChoices, useReload } from './api'
import { AMOUNT, fileKey, pdfProblem, receivedProblems, typed, vietnamInstant } from './helpers'

interface Props {
  claim: QueueClaim
  run: ReturnType<typeof useRequestId>
  onConfirmed: () => void
}

// Everything is typed from the bank record: nothing is taken from what the student reported.
export function ConfirmForm({ claim, run, onConfirmed }: Props) {
  const t = payments.confirm
  const language = useLanguage()
  const accounts = useAccountChoices()
  const exceptions = useExceptionChoices()
  const { reload, onConflict } = useReload()
  const { busy, errors: refused, message, retry, submit } = useSubmit()
  const [exceptionId, setExceptionId] = useState('')
  const [versionId, setVersionId] = useState('')
  const [bankId, setBankId] = useState('')
  const [date, setDate] = useState('')
  const [time, setTime] = useState('')
  const [amount, setAmount] = useState('')
  const [file, setFile] = useState<File | null>(null)
  const [local, setLocal] = useState<Record<string, string>>({})
  const [done, setDone] = useState<ClaimDecision | null>(null)

  const usable = useMemo(() => (exceptions.data?.items ?? []).filter((e) => e.kind !== 'SPLIT' && (!e.claimId || e.claimId === claim.id)), [exceptions.data, claim.id])
  const options = useMemo(
    () => ({ '': t.none, ...Object.fromEntries(usable.map((e) => [e.id, `${payments.exceptionKind[e.kind]} · ${formatDateTime(e.openedAt)} · ${e.reason}`])) }),
    // eslint-disable-next-line react-hooks/exhaustive-deps -- kinds and dates follow the language
    [usable, t, language],
  )
  const chosen = usable.find((e) => e.id === exceptionId)
  // Its extract and facts are already kept, so only the exception is named.
  const stored = !!chosen?.receiptId && (chosen.kind === 'UNCLAIMED' || chosen.kind === 'REVERSED')
  const errors = { ...refused, ...local }

  const send = (event: FormEvent) => {
    event.preventDefault()
    const found: Record<string, string> = {}
    const account = accounts.data?.items.find((a) => a.id === versionId)
    if (!stored) {
      const required = payments.problem.required
      if (!account) found.receivingAccountId = required
      if (!bankId.trim()) found.canonicalBankId = required
      if (!date) found.receivedDate = required
      Object.assign(found, receivedProblems(date, time))
      if (!AMOUNT.test(amount.trim())) found.creditedAmountVnd = payments.problem.amount
      const problem = pdfProblem(file)
      if (problem) found.bankExtract = problem
    }
    setLocal(found)
    if (Object.keys(found).length > 0) return

    void submit(async () => {
      const fields: Record<string, string> = chosen ? { exceptionId: chosen.id } : {}
      if (!stored) {
        Object.assign(fields, {
          receivingAccountId: account!.accountId,
          canonicalBankId: bankId.trim(),
          receivedDate: date,
          ...(time && { receivedAt: vietnamInstant(date, time) }),
          creditedCurrency: 'VND',
          creditedAmountVnd: amount.trim(),
        })
      }
      const extract = stored ? null : file!
      const result = await run([claim.id, fields, extract && fileKey(extract)], ({ requestId }) => {
        let body: FormData | { requestId: string; exceptionId: string } = { requestId, exceptionId }
        if (extract) {
          body = new FormData()
          body.append('requestId', requestId)
          for (const [name, value] of Object.entries(fields)) body.append(name, value)
          body.append('bankExtract', typed(extract), extract.name)
        }
        return onConflict(confirmClaim(claim.id, body), paymentKeys.claims, paymentKeys.exceptions, paymentKeys.invoice)
      })
      setDone(result)
      onConfirmed()
      reload(paymentKeys.claims, paymentKeys.exceptions, paymentKeys.invoice)
    })
  }

  if (done)
    return (
      <div className="grid min-w-0 gap-3 border-t border-border-strong pt-4">
        <Notice tone="success">{t.done}</Notice>
        <dl className="grid gap-3">
          <Field label={t.receiptId} value={<span className="break-all">{done.receiptId}</span>} />
          <Field label={t.postingId} value={<span className="break-all">{done.activePostingId}</span>} />
        </dl>
        <Link to={paths.receiptExceptions} state={{ postingId: done.activePostingId, invoiceId: claim.invoiceId }} className="text-sm font-medium underline">
          {t.correct}
        </Link>
      </div>
    )

  return (
    <form noValidate onSubmit={send} aria-labelledby="confirm-title" className="grid min-w-0 grid-cols-1 gap-4 border-t border-border-strong pt-4">
      <div>
        <h3 id="confirm-title" className="text-sm font-semibold">
          {t.title}
        </h3>
        <p className="mt-1 text-xs text-muted">{t.hint}</p>
      </div>
      {message && <Notice tone="danger">{message}</Notice>}
      {usable.length > 0 && (
        <SelectField
          label={t.exception}
          allowEmpty={false}
          options={options}
          value={exceptionId}
          onChange={(e) => {
            setExceptionId(e.target.value)
            setLocal({})
          }}
        />
      )}
      {stored ? (
        <Notice tone="info">{t.stored}</Notice>
      ) : (
        <>
          <SelectField
            label={t.account}
            options={Object.fromEntries((accounts.data?.items ?? []).map((a) => [a.id, `${a.bank} · ${a.accountNumber} · ${formatDateTime(a.effectiveFrom)}`]))}
            value={versionId}
            error={errors.receivingAccountId}
            onChange={(e) => setVersionId(e.target.value)}
          />
          <TextInput label={t.bankId} value={bankId} error={errors.canonicalBankId} onChange={(e) => setBankId(e.target.value)} />
          <TextInput type="date" max={todayVietnam()} label={t.receivedDate} value={date} error={errors.receivedDate} onChange={(e) => setDate(e.target.value)} />
          <TextInput type="time" step={1} label={t.receivedTime} value={time} error={errors.receivedAt} onChange={(e) => setTime(e.target.value)} />
          <TextInput inputMode="numeric" label={t.amount} value={amount} error={errors.creditedAmountVnd} onChange={(e) => setAmount(e.target.value)} />
          <FileField label={t.extract} accept="application/pdf" file={file} onFile={setFile} error={errors.bankExtract} />
        </>
      )}
      <button type="submit" disabled={busy} aria-busy={busy} className={retry ? button : primary}>
        {busy ? t.sending : retry ? payments.retry : t.submit}
      </button>
    </form>
  )
}
