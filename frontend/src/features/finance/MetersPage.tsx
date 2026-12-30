import { useQuery } from '@tanstack/react-query'
import { Gauge } from 'lucide-react'
import { useState } from 'react'
import { Link, useNavigate, useSearchParams } from 'react-router'
import type { Meter, Page, Utility } from '../../api/types'
import { finance as t } from '../../shared/messages'
import { SelectField } from '../../shared/ui/fields'
import { TextInput } from '../../shared/ui/form'
import { PageTitle } from '../../shared/ui/PageTitle'
import { FilterTabs } from '../applications/staff/FilterTabs'
import { paths } from '../auth/permissions'
import { cell, primary, rowClass } from '../housing/helpers'
import { Table } from '../housing/shared'
import { usePageParam } from '../residency/helpers'
import { PagedList } from '../residency/PagedList'
import { finance, financeKeys, post } from './api'
import { FinanceDialog } from './FinanceDialog'
import { meterUnit } from './helpers'
import { useRequestId } from './useRequestId'

export function MetersPage() {
  const [params, setParams] = useSearchParams()
  const [page, setPage] = usePageParam()
  const asked = params.get('utility')
  const utility = asked === 'ELECTRICITY' || asked === 'WATER' ? asked : 'ALL'
  const [adding, setAdding] = useState(false)
  const list = useQuery({
    queryKey: [...financeKeys.all, 'meters', utility, page],
    queryFn: () => finance<Page<Meter>>('/meters', { query: { page, size: 20, sort: 'id,asc', utility: utility === 'ALL' ? undefined : utility } }),
  })

  return (
    <section>
      <div className="flex flex-wrap items-center justify-between gap-3">
        <PageTitle icon={Gauge} kind="rooms">
          {t.nav.meters}
        </PageTitle>
        <button type="button" className={primary} onClick={() => setAdding(true)}>
          {t.meter.add}
        </button>
      </div>
      <div className="mt-5 grid gap-4">
        <FilterTabs
          label={t.meter.utility}
          options={{ ALL: t.all, ...t.utility }}
          value={utility}
          onChange={(u) => setParams(u === 'ALL' ? {} : { utility: u })}
        />
        <PagedList query={list} page={page} onPage={setPage} empty={t.meter.empty}>
          {(items) => (
            <Table head={[t.meter.identifier, t.meter.utility, t.meter.unit, t.meter.limit]}>
              {items.map((m) => (
                <tr key={m.id} className={rowClass}>
                  <td className={cell}>
                    <Link to={paths.meter(m.id)} className="font-medium text-primary hover:underline">
                      {m.identifier}
                    </Link>
                  </td>
                  <td className={cell}>{t.utility[m.utility]}</td>
                  <td className={cell}>{m.unit}</td>
                  <td className={cell}>{m.registerLimit ?? t.meter.noLimit}</td>
                </tr>
              ))}
            </Table>
          )}
        </PagedList>
      </div>
      {adding && <AddMeter onClose={() => setAdding(false)} />}
    </section>
  )
}

function AddMeter({ onClose }: { onClose: () => void }) {
  const navigate = useNavigate()
  const run = useRequestId()
  const [utility, setUtility] = useState<Utility>('ELECTRICITY')
  const [identifier, setIdentifier] = useState('')
  const [limit, setLimit] = useState('')
  const [missing, setMissing] = useState(false)

  const send = () => {
    const body = { utility, identifier: identifier.trim(), registerLimit: limit.trim() || null, unit: meterUnit[utility] }
    return run(body, ({ requestId }) => post<Meter>('/meters', { requestId, ...body }))
  }

  return (
    <FinanceDialog
      title={t.meter.add}
      confirmLabel={t.save}
      check={() => {
        setMissing(!identifier.trim())
        return identifier.trim() !== ''
      }}
      send={send}
      onDone={(meter) => void navigate(paths.meter(meter.id))}
      onClose={onClose}
    >
      {(errors) => (
        <>
          <SelectField label={t.meter.utility} allowEmpty={false} options={t.utility} value={utility} error={errors.utility} onChange={(e) => setUtility(e.target.value as Utility)} />
          <TextInput label={t.meter.identifier} maxLength={128} value={identifier} error={errors.identifier ?? (missing ? t.required : null)} onChange={(e) => setIdentifier(e.target.value)} />
          <TextInput label={t.meter.limitOptional} inputMode="decimal" value={limit} error={errors.registerLimit} onChange={(e) => setLimit(e.target.value)} />
        </>
      )}
    </FinanceDialog>
  )
}
