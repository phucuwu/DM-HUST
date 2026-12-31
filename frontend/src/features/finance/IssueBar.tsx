import { useQueryClient } from '@tanstack/react-query'
import { useState } from 'react'
import { Link } from 'react-router'
import { ErrorCode, isApiError } from '../../api/errors'
import type { BillingBatch, IssueResult } from '../../api/types'
import { formatDate } from '../../shared/format'
import { finance as t, messageFor } from '../../shared/messages'
import { Notice, TextInput } from '../../shared/ui/form'
import { paths } from '../auth/permissions'
import { primary } from '../housing/helpers'
import { financeKeys, post } from './api'
import { FinanceDialog } from './FinanceDialog'
import { monthText } from './helpers'
import { useRequestId } from './useRequestId'

const CHANGED: string[] = [ErrorCode.REVISION_CONFLICT, ErrorCode.BILLING_BATCH_NOT_READY]

export function IssueBar({ batch, onRefused }: { batch: BillingBatch; onRefused: () => void }) {
  const client = useQueryClient()
  // Kept here so that a retry after closing the dialog is still the same request.
  const run = useRequestId()
  const [dueDate, setDueDate] = useState('')
  const [asking, setAsking] = useState(false)
  const [refused, setRefused] = useState<string | null>(null)
  const [issued, setIssued] = useState<IssueResult | null>(null)
  const open = batch.cases.some((c) => c.state === 'PREVIEW')
  // A refusal finds source changes that the batch read cannot see, so only a new batch can be issued.
  const cause = batch.stale || refused === ErrorCode.REVISION_CONFLICT ? t.close.causeStale : !batch.ready || refused ? t.close.causeNotReady : null

  const reload = () => void client.invalidateQueries({ queryKey: financeKeys.all })

  const send = async () => {
    const body = { expectedRevision: batch.revision, dueDate }
    try {
      return await run(body, ({ requestId }) => post<IssueResult>(`/billing-batches/${batch.id}/issue`, { ...body, requestId }, 30_000))
    } catch (error) {
      // The batch is no longer what was confirmed: back to the page, which reads it again.
      if (!isApiError(error) || !CHANGED.includes(error.code)) throw error
      setRefused(error.code)
      onRefused()
      reload()
      setAsking(false)
      return null
    }
  }

  return (
    <div className="grid min-w-0 gap-3">
      {refused && <Notice tone="danger">{messageFor(refused)}</Notice>}
      {issued && <Issued result={issued} />}
      {open && !issued && (
        <div className="grid gap-3 rounded-xl border border-border-strong bg-surface p-4">
          <TextInput className="sm:max-w-xs" type="date" label={t.close.dueDate} value={dueDate} onChange={(e) => setDueDate(e.target.value)} />
          <button
            type="button"
            className={`justify-self-start ${primary}`}
            disabled={!!cause || !dueDate}
            onClick={() => {
              setRefused(null)
              setAsking(true)
            }}
          >
            {t.close.issue}
          </button>
          {cause && <p className="text-sm text-muted">{cause}</p>}
        </div>
      )}
      {asking && (
        <FinanceDialog
          title={t.close.issueTitle}
          detail={<p>{t.close.issueDetail(monthText(batch.billingMonth), batch.cases.length, formatDate(dueDate))}</p>}
          confirmLabel={t.close.issue}
          send={send}
          onDone={(result) => {
            if (!result) return
            setIssued(result)
            setAsking(false)
            reload()
          }}
          onClose={() => setAsking(false)}
        >
          {(errors) => errors.dueDate && <p className="text-sm text-danger">{t.close.pastDue}</p>}
        </FinanceDialog>
      )}
    </div>
  )
}

function Issued({ result }: { result: IssueResult }) {
  return (
    <Notice tone="success">
      <p>{t.close.issued(result.invoiceIds.length, result.noChargeResultIds.length)}</p>
      <ul className="mt-1 flex flex-wrap gap-x-4">
        {result.invoiceIds.map((id, i) => (
          <li key={id}>
            <Link to={paths.invoice(id)} className="inline-flex min-h-9 items-center font-medium underline">
              {t.close.invoiceLink(i + 1)}
            </Link>
          </li>
        ))}
      </ul>
      {result.noChargeResultIds.map((id) => (
        <p key={id}>
          <Link to={paths.result(id)} className="inline-flex min-h-9 items-center break-all font-medium underline">
            {t.close.noCharge(id)}
          </Link>
        </p>
      ))}
    </Notice>
  )
}
