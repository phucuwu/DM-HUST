import { useQuery } from '@tanstack/react-query'
import { useMemo } from 'react'
import { Link, useSearchParams } from 'react-router'
import type { Page, Reading } from '../../api/types'
import { formatDateTime, fromLocalInput } from '../../shared/format'
import { finance as t } from '../../shared/messages'
import { SelectField } from '../../shared/ui/fields'
import { TextInput } from '../../shared/ui/form'
import { paths } from '../auth/permissions'
import { cell, rowClass } from '../housing/helpers'
import { Table } from '../housing/shared'
import { usePageParam } from '../residency/helpers'
import { PagedList } from '../residency/PagedList'
import { finance, financeKeys } from './api'
import { useAllMeters } from './queries'

export function ReadingList() {
  const [params, setParams] = useSearchParams()
  const [page, setPage] = usePageParam()
  const meterId = params.get('meter') ?? ''
  const from = params.get('from') ?? ''
  const to = params.get('to') ?? ''
  const meters = useAllMeters()
  const all = t.all
  const options = useMemo(() => ({ '': all, ...Object.fromEntries((meters.data ?? []).map((m) => [m.id, m.identifier])) }), [meters.data, all])
  const identifier = (id: string) => meters.data?.find((m) => m.id === id)?.identifier ?? id
  const list = useQuery({
    queryKey: [...financeKeys.all, 'readings', meterId, from, to, page],
    queryFn: () =>
      finance<Page<Reading>>('/readings', {
        query: { page, size: 20, sort: 'observedAt,desc', meterId: meterId || undefined, from: from ? fromLocalInput(from) : undefined, to: to ? fromLocalInput(to) : undefined },
      }),
  })

  const filter = (name: string, value: string) => {
    const next = new URLSearchParams(params)
    if (value) next.set(name, value)
    else next.delete(name)
    next.delete('page')
    setParams(next)
  }

  return (
    <>
      <div className="grid gap-4 rounded-xl border border-border-strong bg-surface p-4 sm:grid-cols-3">
        <SelectField
          label={t.reading.meterFilter}
          allowEmpty={false}
          options={options}
          value={meterId}
          onChange={(e) => filter('meter', e.target.value)}
        />
        <TextInput type="datetime-local" label={t.reading.from} value={from} onChange={(e) => filter('from', e.target.value)} />
        <TextInput type="datetime-local" label={t.reading.to} value={to} onChange={(e) => filter('to', e.target.value)} />
      </div>
      <PagedList query={list} page={page} onPage={setPage} empty={t.reading.empty}>
        {(items) => (
          <Table head={[t.reading.time, t.reading.meter, t.reading.value, t.meter.unit]}>
            {items.map((r) => (
              <tr key={r.readingId} className={rowClass}>
                <td className={cell}>
                  <Link to={paths.reading(r.readingId)} className="whitespace-nowrap font-medium text-primary hover:underline">
                    {formatDateTime(r.observedAt)}
                  </Link>
                </td>
                <td className={cell}>{identifier(r.meterId)}</td>
                <td className={`${cell} tabular-nums`}>{r.registerValue}</td>
                <td className={cell}>{r.unit}</td>
              </tr>
            ))}
          </Table>
        )}
      </PagedList>
    </>
  )
}
