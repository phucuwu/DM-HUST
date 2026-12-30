import { useState } from 'react'
import type { ExceptionKind } from '../../../api/types'
import { formatDateTime } from '../../../shared/format'
import { pages, payments } from '../../../shared/messages'
import { SelectField } from '../../../shared/ui/fields'
import { TextArea, TextInput } from '../../../shared/ui/form'
import { FileField } from '../FileField'
import { FinanceDialog } from '../FinanceDialog'
import { todayVietnam } from '../helpers'
import type { useRequestId } from '../useRequestId'
import { paymentKeys, registerException, useAccountChoices, useReload } from './api'
import { fileKey, pdfProblem, receivedProblems, typed, UUID, vietnamInstant } from './helpers'

// REVERSED is opened by a correction only.
const KINDS: ExceptionKind[] = ['UNCLAIMED', 'AMBIGUOUS', 'SPLIT', 'UNVERIFIED_ID', 'UNVERIFIED_AMOUNT']
const DECIMAL = /^\d+(\.\d+)?$/

interface Props {
  run: ReturnType<typeof useRequestId>
  onSaved: () => void
  onClose: () => void
}

export function ExceptionForm({ run, onSaved, onClose }: Props) {
  const t = payments.exceptions
  const accounts = useAccountChoices()
  const { reload, onConflict } = useReload()
  const [values, setValues] = useState({ kind: '', reason: '', claimId: '', versionId: '', receivedDate: '', time: '', canonicalBankId: '', creditedCurrency: '', creditedAmount: '' })
  const [file, setFile] = useState<File | null>(null)
  const [local, setLocal] = useState<Record<string, string>>({})
  const set = (name: keyof typeof values) => (e: { target: { value: string } }) => setValues((v) => ({ ...v, [name]: e.target.value }))

  const check = () => {
    const found: Record<string, string> = {}
    if (!values.kind) found.kind = pages.common.required
    if (!values.reason.trim()) found.reason = pages.common.required
    if (values.claimId.trim() && !UUID.test(values.claimId.trim())) found.claimId = payments.problem.code
    if (values.creditedAmount.trim() && !DECIMAL.test(values.creditedAmount.trim())) found.creditedAmount = payments.problem.decimal
    Object.assign(found, receivedProblems(values.receivedDate, values.time))
    const problem = pdfProblem(file)
    if (problem) found.bankExtract = problem
    setLocal(found)
    return Object.keys(found).length === 0
  }

  // Only what is filled is sent.
  const send = () => {
    const account = accounts.data?.items.find((a) => a.id === values.versionId)
    const all = {
      kind: values.kind,
      reason: values.reason.trim(),
      claimId: values.claimId.trim(),
      receivingAccountId: account?.accountId ?? '',
      receivedDate: values.receivedDate,
      receivedAt: values.time && vietnamInstant(values.receivedDate, values.time),
      canonicalBankId: values.canonicalBankId.trim(),
      creditedCurrency: values.creditedCurrency.trim().toUpperCase(),
      creditedAmount: values.creditedAmount.trim(),
    }
    const fields = Object.entries(all).filter(([, value]) => value !== '')
    return run([fields, fileKey(file!)], ({ requestId }) => {
      const body = new FormData()
      body.append('requestId', requestId)
      for (const [name, value] of fields) body.append(name, value)
      body.append('bankExtract', typed(file!), file!.name)
      return onConflict(registerException(body), paymentKeys.exceptions)
    })
  }

  return (
    <FinanceDialog
      title={t.register}
      confirmLabel={t.save}
      check={check}
      send={send}
      onDone={() => {
        reload(paymentKeys.exceptions)
        onSaved()
      }}
      onClose={onClose}
    >
      {(refused) => {
        const errors = { ...refused, ...local }
        return (
          <>
            <SelectField label={t.kind} options={Object.fromEntries(KINDS.map((k) => [k, payments.exceptionKind[k]]))} value={values.kind} error={errors.kind} onChange={set('kind')} />
            <TextArea label={t.reason} value={values.reason} error={errors.reason} onChange={set('reason')} />
            <FileField label={payments.confirm.extract} accept="application/pdf" file={file} onFile={setFile} error={errors.bankExtract} />
            <TextInput label={t.claimId} value={values.claimId} error={errors.claimId} onChange={set('claimId')} />
            <SelectField
              label={t.account}
              options={Object.fromEntries((accounts.data?.items ?? []).map((a) => [a.id, `${a.bank} · ${a.accountNumber} · ${formatDateTime(a.effectiveFrom)}`]))}
              value={values.versionId}
              error={errors.receivingAccountId}
              onChange={set('versionId')}
            />
            <TextInput label={t.bankId} value={values.canonicalBankId} error={errors.canonicalBankId} onChange={set('canonicalBankId')} />
            <TextInput type="date" max={todayVietnam()} label={t.receivedDate} value={values.receivedDate} error={errors.receivedDate} onChange={set('receivedDate')} />
            <TextInput type="time" step={1} label={t.receivedTime} value={values.time} error={errors.receivedAt} onChange={set('time')} />
            <TextInput label={t.currency} value={values.creditedCurrency} error={errors.creditedCurrency} onChange={set('creditedCurrency')} />
            <TextInput inputMode="decimal" label={t.amount} value={values.creditedAmount} error={errors.creditedAmount} onChange={set('creditedAmount')} />
          </>
        )
      }}
    </FinanceDialog>
  )
}
