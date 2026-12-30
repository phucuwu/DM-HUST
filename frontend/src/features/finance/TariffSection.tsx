import { useQuery, useQueryClient } from '@tanstack/react-query'
import { useState } from 'react'
import type { Meter, MeterAssignment, Page, Tariff } from '../../api/types'
import { finance as t } from '../../shared/messages'
import { EmptyState } from '../../shared/ui/EmptyState'
import { TextInput } from '../../shared/ui/form'
import { button, cell, primary, rowClass } from '../housing/helpers'
import { DetailState, Table } from '../housing/shared'
import { finance, financeKeys, post } from './api'
import { FinanceDialog } from './FinanceDialog'
import { DECIMAL, monthText, todayVietnam } from './helpers'
import { AmendDialog, TariffHistoryDialog } from './TariffDialogs'
import { useRequestId } from './useRequestId'

export function TariffSection({ meter, assignment }: { meter: Meter; assignment: MeterAssignment }) {
  const [adding, setAdding] = useState(false)
  const [historyOf, setHistoryOf] = useState<string | null>(null)
  const [amending, setAmending] = useState<{ id: string; action: 'SUPERSEDE_FUTURE' | 'CANCEL_FUTURE' } | null>(null)
  const thisMonth = `${todayVietnam().slice(0, 7)}-01`
  const tariffs = useQuery({
    queryKey: [...financeKeys.all, 'tariffs', assignment.id],
    queryFn: () => finance<Page<Tariff>>('/utility-tariffs', { query: { meterAssignmentId: assignment.id, page: 0, size: 100 } }),
  })

  // Looked up again after a refusal, so the dialog has the revision just read.
  const byId = (id: string | undefined) => tariffs.data?.items.find((x) => x.id === id)
  const history = byId(historyOf ?? undefined)
  const amended = byId(amending?.id)

  return (
    <>
      <div className="flex flex-wrap items-center justify-between gap-3">
        <h2 className="text-base font-semibold">{t.tariff.title}</h2>
        <button type="button" className={primary} onClick={() => setAdding(true)}>
          {t.tariff.add}
        </button>
      </div>
      <DetailState query={tariffs}>
        {() =>
          tariffs.data!.items.length === 0 ? (
            <EmptyState>{t.tariff.empty}</EmptyState>
          ) : (
            <div className="min-w-0">
              <Table head={[t.tariff.month, t.tariff.price, t.tariff.state, t.actions]}>
                {tariffs.data!.items.map((tariff) => (
                  <tr key={tariff.id} className={rowClass}>
                    <td className={cell}>{monthText(tariff.effectiveMonth)}</td>
                    <td className={`${cell} tabular-nums`}>{tariff.unitPrice ?? '—'}</td>
                    <td className={cell}>{tariff.cancelled ? t.tariff.cancelled : t.tariff.active}</td>
                    <td className={cell}>
                      <div className="flex flex-wrap gap-2">
                        <button type="button" className={button} aria-label={t.tariff.historyTitle(monthText(tariff.effectiveMonth))} onClick={() => setHistoryOf(tariff.id)}>
                          {t.tariff.history}
                        </button>
                        {!tariff.cancelled && tariff.effectiveMonth > thisMonth && (
                          <>
                            <button type="button" className={button} aria-label={t.tariff.changeTitle(monthText(tariff.effectiveMonth))} onClick={() => setAmending({ id: tariff.id, action: 'SUPERSEDE_FUTURE' })}>
                              {t.tariff.change}
                            </button>
                            <button type="button" className={button} aria-label={t.tariff.cancelTitle(monthText(tariff.effectiveMonth))} onClick={() => setAmending({ id: tariff.id, action: 'CANCEL_FUTURE' })}>
                              {t.tariff.cancel}
                            </button>
                          </>
                        )}
                      </div>
                    </td>
                  </tr>
                ))}
              </Table>
            </div>
          )
        }
      </DetailState>
      {adding && <AddTariff meter={meter} assignment={assignment} onClose={() => setAdding(false)} />}
      {history && <TariffHistoryDialog tariff={history} onClose={() => setHistoryOf(null)} />}
      {amended && <AmendDialog tariff={amended} action={amending!.action} onClose={() => setAmending(null)} />}
    </>
  )
}

function AddTariff({ meter, assignment, onClose }: { meter: Meter; assignment: MeterAssignment; onClose: () => void }) {
  const client = useQueryClient()
  const run = useRequestId()
  const [month, setMonth] = useState('')
  const [price, setPrice] = useState('')
  const [tried, setTried] = useState(false)
  const priceProblem = DECIMAL.test(price.trim()) ? null : t.decimal

  const send = () => {
    const body = {
      meterAssignmentId: assignment.id,
      expectedRevision: assignment.revision,
      utility: meter.utility,
      effectiveMonth: `${month}-01`,
      unitPrice: price.trim(),
    }
    return run(body, ({ requestId }) => post<Tariff>('/utility-tariffs', { requestId, ...body }))
  }

  return (
    <FinanceDialog
      title={t.tariff.add}
      confirmLabel={t.save}
      check={() => {
        setTried(true)
        return !!month && !priceProblem
      }}
      send={send}
      onDone={() => {
        void client.invalidateQueries({ queryKey: financeKeys.all })
        onClose()
      }}
      onClose={onClose}
    >
      {(errors) => (
        <>
          <TextInput label={t.tariff.month} type="month" value={month} error={errors.effectiveMonth ?? (tried && !month ? t.required : null)} onChange={(e) => setMonth(e.target.value)} />
          <TextInput label={t.tariff.price} inputMode="decimal" value={price} error={errors.unitPrice ?? (tried ? priceProblem : null)} onChange={(e) => setPrice(e.target.value)} />
        </>
      )}
    </FinanceDialog>
  )
}
