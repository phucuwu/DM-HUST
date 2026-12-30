import { useQuery } from '@tanstack/react-query'
import { Gauge } from 'lucide-react'
import { useState } from 'react'
import { useParams } from 'react-router'
import type { Meter, MeterAssignment, Page } from '../../api/types'
import { formatDateTime } from '../../shared/format'
import { finance as t } from '../../shared/messages'
import { EmptyState } from '../../shared/ui/EmptyState'
import { Field } from '../../shared/ui/Field'
import { PageTitle } from '../../shared/ui/PageTitle'
import { paths } from '../auth/permissions'
import { button, cell, primary, rowClass } from '../housing/helpers'
import { BackLink, DetailState, Table } from '../housing/shared'
import { AssignDialog } from './AssignDialog'
import { finance, financeKeys } from './api'
import { RoomName } from './names'
import { ReplaceDialog } from './ReplaceDialog'
import { TariffSection } from './TariffSection'

export function MeterPage() {
  const { meterId = '' } = useParams()
  const meter = useQuery({ queryKey: [...financeKeys.all, 'meter', meterId], queryFn: () => finance<Meter>(`/meters/${meterId}`) })
  return (
    <section className="grid gap-4">
      <BackLink to={paths.meters} />
      <DetailState query={meter}>{() => <Details key={meterId} meter={meter.data!} />}</DetailState>
    </section>
  )
}

function Details({ meter }: { meter: Meter }) {
  const assignments = useQuery({
    queryKey: [...financeKeys.all, 'assignments', meter.id],
    queryFn: () => finance<Page<MeterAssignment>>(`/meters/${meter.id}/assignments`, { query: { page: 0, size: 100 } }),
  })
  const [assigning, setAssigning] = useState(false)
  const [chosen, setChosen] = useState<string | null>(null)
  const [replacing, setReplacing] = useState<string | null>(null)
  const items = assignments.data?.items ?? []
  // Tariffs belong to an assignment; the open one unless another is chosen.
  const shown = items.find((a) => a.id === chosen) ?? items.find((a) => a.effectiveTo === null) ?? items[items.length - 1]

  const replaced = items.find((a) => a.id === replacing)

  return (
    <>
      <PageTitle icon={Gauge} kind="rooms" className="break-all">
        {meter.identifier}
      </PageTitle>
      <dl className="grid grid-cols-2 gap-4 rounded-xl border border-border-strong bg-surface p-4 sm:grid-cols-4">
        <Field label={t.meter.utility} value={t.utility[meter.utility]} />
        <Field label={t.meter.unit} value={meter.unit} />
        <Field label={t.meter.limit} value={meter.registerLimit ?? t.meter.noLimit} />
        {/* The meterId column of a readings file; nothing else shows it. */}
        <div className="col-span-2 min-w-0 break-all sm:col-span-4">
          <Field label={t.meter.id} value={meter.id} />
        </div>
      </dl>

      <div className="flex flex-wrap items-center justify-between gap-3">
        <h2 className="text-base font-semibold">{t.assignment.title}</h2>
        <button type="button" className={primary} onClick={() => setAssigning(true)}>
          {t.assignment.assign}
        </button>
      </div>
      <DetailState query={assignments}>
        {() =>
          items.length === 0 ? (
            <EmptyState>{t.assignment.empty}</EmptyState>
          ) : (
            <div className="min-w-0">
              <Table head={[t.assignment.room, t.assignment.from, t.assignment.to, t.actions]}>
                {items.map((a) => (
                  <tr key={a.id} className={rowClass}>
                    <td className={cell}>
                      <RoomName id={a.roomId} />
                    </td>
                    <td className={cell}>{formatDateTime(a.effectiveFrom)}</td>
                    <td className={cell}>{a.effectiveTo ? formatDateTime(a.effectiveTo) : t.assignment.open}</td>
                    <td className={cell}>
                      <div className="flex flex-wrap gap-2">
                        <button type="button" aria-pressed={a.id === shown?.id} className={button} onClick={() => setChosen(a.id)}>
                          {t.tariff.title}
                        </button>
                        {a.effectiveTo === null && (
                          <button type="button" className={button} onClick={() => setReplacing(a.id)}>
                            {t.replace.action}
                          </button>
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

      {shown && <TariffSection key={shown.id} meter={meter} assignment={shown} />}
      {assigning && <AssignDialog meter={meter} onClose={() => setAssigning(false)} />}
      {replaced && <ReplaceDialog meter={meter} assignment={replaced} onClose={() => setReplacing(null)} />}
    </>
  )
}
