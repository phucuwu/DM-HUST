import { useQuery, useQueryClient } from '@tanstack/react-query'
import { Calculator } from 'lucide-react'
import { useState } from 'react'
import { useSearchParams } from 'react-router'
import type { BillingBatch } from '../../api/types'
import { finance as t } from '../../shared/messages'
import { Notice, TextInput } from '../../shared/ui/form'
import { PageTitle } from '../../shared/ui/PageTitle'
import { button, primary } from '../housing/helpers'
import { DetailState } from '../housing/shared'
import { finance, financeKeys, post } from './api'
import { BatchReview } from './BatchReview'
import { IssueBar } from './IssueBar'
import { StudentPicker } from './StudentPicker'
import { useRequestId } from './useRequestId'
import { useSubmit } from './useSubmit'

const MAX_STUDENTS = 250

interface Selection {
  billingMonth: string
  studentAccountIds: string[]
}

export function MonthClosePage() {
  const client = useQueryClient()
  const [params, setParams] = useSearchParams()
  const batchId = params.get('batch')
  const run = useRequestId()
  const preparing = useSubmit()
  const [month, setMonth] = useState('')
  const [chosen, setChosen] = useState<string[]>([])
  const [refusedBatch, setRefusedBatch] = useState<string | null>(null)
  const [tried, setTried] = useState(false)
  const batch = useQuery({
    queryKey: [...financeKeys.all, 'batch', batchId],
    queryFn: () => finance<BillingBatch>(`/billing-batches/${batchId}`),
    enabled: batchId !== null,
  })

  const prepare = (body: Selection) =>
    preparing.submit(async () => {
      const next = await run(body, ({ requestId }) => post<BillingBatch>('/billing-batches', { ...body, requestId }, 30_000))
      client.setQueryData([...financeKeys.all, 'batch', next.id], next)
      setParams({ batch: next.id })
    })

  const selectionProblem = chosen.length === 0 ? t.close.noStudent : chosen.length > MAX_STUDENTS ? t.close.tooMany : null
  const monthProblem = preparing.errors.billingMonth ? t.close.notEnded : tried && !month ? t.required : null
  const current = batch.data

  return (
    <section>
      <PageTitle icon={Calculator} kind="rooms">
        {t.nav.monthClose}
      </PageTitle>
      <div className="mt-5 grid gap-6">
        <div className="grid min-w-0 gap-4 rounded-xl border border-border-strong bg-surface p-4">
          <TextInput
            className="sm:max-w-xs"
            type="month"
            label={t.close.month}
            value={month}
            error={monthProblem}
            onChange={(e) => {
              setMonth(e.target.value)
              preparing.reset()
            }}
          />
          <StudentPicker
            chosen={chosen}
            onChange={(next) => {
              setChosen(next)
              preparing.reset()
            }}
          />
          {tried && selectionProblem && <Notice tone="danger">{selectionProblem}</Notice>}
          <button
            type="button"
            className={`justify-self-start ${primary}`}
            disabled={preparing.busy}
            onClick={() => {
              setTried(true)
              preparing.reset()
              if (month && !selectionProblem) void prepare({ billingMonth: `${month}-01`, studentAccountIds: chosen })
            }}
          >
            {preparing.retry ? t.retry : t.close.prepare}
          </button>
        </div>
        {preparing.message && <Notice tone="danger">{preparing.errors.billingMonth ? t.close.notEnded : preparing.message}</Notice>}

        {batchId !== null && (
          <DetailState query={batch}>
            {() => (
              <div className="grid min-w-0 gap-4">
                <BatchReview key={current!.id} batch={current!} refused={refusedBatch === current!.id} />
                {current!.cases.some((c) => c.state === 'PREVIEW') && (
                  <button
                    type="button"
                    className={`justify-self-start ${button}`}
                    disabled={preparing.busy}
                    onClick={() => void prepare({ billingMonth: current!.billingMonth, studentAccountIds: current!.cases.map((c) => c.studentAccountId) })}
                  >
                    {t.close.again}
                  </button>
                )}
                <IssueBar key={`issue-${current!.id}`} batch={current!} onRefused={() => setRefusedBatch(current!.id)} />
              </div>
            )}
          </DetailState>
        )}
      </div>
    </section>
  )
}
