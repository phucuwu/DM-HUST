import { ScrollText } from 'lucide-react'
import { Fragment, useState, type FormEvent } from 'react'
import { useSearchParams } from 'react-router'
import type { AuditHistoryItem } from '../../api/types'
import { formatDateTime, fromLocalInput, toLocalInput } from '../../shared/format'
import { notices, pages } from '../../shared/messages'
import { EmptyState } from '../../shared/ui/EmptyState'
import { ErrorState } from '../../shared/ui/ErrorState'
import { SelectField } from '../../shared/ui/fields'
import { Notice, TextInput } from '../../shared/ui/form'
import { LoadingState } from '../../shared/ui/LoadingState'
import { PageTitle } from '../../shared/ui/PageTitle'
import { FilterTabs } from '../applications/staff/FilterTabs'
import { useCurrentUser } from '../auth/useAuth'
import { cell, rowClass } from '../housing/helpers'
import { Table } from '../housing/shared'
import { kindText, loadProblem, recordTypeText, refusalText, teamsOf } from '../notices/helpers'
import { useAuditHistory, type AuditFilters } from './api'

const t = notices.audit
const TYPES = ['APPLICATION', 'APPEAL', 'INTAKE', 'ROOM_ASSIGNMENT', 'CANCELLATION_REQUEST', 'RESIDENCY_EVENT', 'CLEARANCE', 'INVOICE', 'ADJUSTMENT', 'PAYMENT_ACTION']
const FIELDS = ['recordType', 'recordRef', 'eventType', 'actorId', 'from', 'to'] as const

type Entered = Record<(typeof FIELDS)[number], string>

const local = (iso: string | null) => (iso && !Number.isNaN(Date.parse(iso)) ? toLocalInput(iso) : '')

function Filters({ params, onSearch }: { params: URLSearchParams; onSearch: (entered: Entered) => void }) {
  const [entered, setEntered] = useState<Entered>(() => ({
    recordType: params.get('recordType') ?? '',
    recordRef: params.get('recordRef') ?? '',
    eventType: params.get('eventType') ?? '',
    actorId: params.get('actorId') ?? '',
    from: local(params.get('from')),
    to: local(params.get('to')),
  }))
  const field = (name: keyof Entered) => ({
    label: t[name],
    value: entered[name],
    onChange: (e: { target: { value: string } }) => setEntered({ ...entered, [name]: e.target.value }),
  })
  const submit = (e: FormEvent) => {
    e.preventDefault()
    onSearch(entered)
  }

  return (
    <form onSubmit={submit} className="grid gap-4 rounded-xl border border-border-strong bg-surface p-4">
      <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
        <SelectField {...field('recordType')} allowEmpty={false} options={{ '': t.allTypes, ...Object.fromEntries(TYPES.map((type) => [type, recordTypeText(type)])) }} />
        <TextInput {...field('recordRef')} />
        <TextInput {...field('eventType')} />
        <TextInput {...field('actorId')} />
        <TextInput {...field('from')} type="datetime-local" />
        <TextInput {...field('to')} type="datetime-local" />
      </div>
      <button type="submit" className="h-11 justify-self-start rounded-xl bg-primary bg-brand px-5 text-sm font-medium text-primary-foreground transition-[filter] hover:brightness-110">
        {t.search}
      </button>
    </form>
  )
}

// Keys and values as recorded (OPEN-FE-4).
function Values({ title, values }: { title: string; values: Record<string, unknown> | null }) {
  const entries = Object.entries(values ?? {})
  return (
    <div className="min-w-0">
      <p className="text-xs font-medium text-muted">{title}</p>
      <ul className="break-all text-sm">
        {entries.length === 0 && <li className="text-muted">{t.noValues}</li>}
        {entries.map(([key, value]) => (
          <li key={key}>
            {key}: {typeof value === 'string' ? value : JSON.stringify(value)}
          </li>
        ))}
      </ul>
    </div>
  )
}

function Entry({ item }: { item: AuditHistoryItem }) {
  const [shown, setShown] = useState(false)
  return (
    <Fragment>
      <tr className={rowClass}>
        <td className={`${cell} whitespace-nowrap`}>
          <span className="block">{t.recordedAt(formatDateTime(item.recordedAt))}</span>
          {item.effectiveAt && <span className="block text-xs text-muted">{t.effectiveAt(formatDateTime(item.effectiveAt))}</span>}
        </td>
        <td className={cell}>
          {item.eventType}
          {item.correctsId && <span className="block text-xs text-warning">{t.corrects}</span>}
          {item.correctedBy.length > 0 && <span className="block text-xs text-warning">{t.corrected}</span>}
          <button type="button" aria-expanded={shown} onClick={() => setShown(!shown)} className="block min-h-9 text-xs font-medium text-primary hover:underline">
            {t.details}
          </button>
        </td>
        <td className={cell}>
          {recordTypeText(item.recordType)}
          <span className="block break-all text-xs tabular-nums text-muted">{item.recordRef}</span>
        </td>
        <td className={cell}>
          {item.actorRole ?? '—'}
          {item.actorId && <span className="block text-xs tabular-nums text-muted">{item.actorId}</span>}
        </td>
        <td className={cell}>{item.reason ?? '—'}</td>
      </tr>
      {shown && (
        <tr className="border-b border-border-strong bg-background last:border-0">
          <td colSpan={5} className={cell}>
            <div className="grid max-w-xl grid-cols-2 gap-4">
              <Values title={t.before} values={item.changes.before} />
              <Values title={t.after} values={item.changes.after} />
            </div>
          </td>
        </tr>
      )}
    </Fragment>
  )
}

// The trail of sensitive changes of the caller's area (AC-S2-F26-008).
export function AuditHistoryPage() {
  const domains = teamsOf(useCurrentUser().roles)
  const [params, setParams] = useSearchParams()
  const [run, setRun] = useState(0)
  const domain = domains.find((d) => d === params.get('domain')) ?? domains[0]
  const filters: AuditFilters = { domain }
  for (const name of FIELDS) filters[name] = params.get(name) || undefined
  const history = useAuditHistory(filters, run)

  const search = (entered: Entered) => {
    const next = new URLSearchParams({ domain })
    for (const name of FIELDS) {
      const value = entered[name].trim()
      if (value) next.set(name, name === 'from' || name === 'to' ? fromLocalInput(value) : value)
    }
    setRun(run + 1)
    setParams(next)
  }
  // A failed "Xem thêm" keeps what was read; a failed search shows nothing else.
  const failed = history.isError && !history.isFetchNextPageError
  const items = history.data?.pages.flatMap((p) => p.items) ?? []
  const gaps = history.data?.pages[0]?.gaps ?? []

  return (
    <section>
      <PageTitle icon={ScrollText} kind="students">
        {notices.nav.audit}
      </PageTitle>
      <div className="mt-5 grid gap-4">
        {domains.length > 1 && (
          <FilterTabs
            label={t.domain}
            options={{ ACCOMMODATION: t.domains.ACCOMMODATION, FINANCE: t.domains.FINANCE }}
            value={domain}
            onChange={(next) => setParams({ domain: next })}
          />
        )}
        <Filters key={params.toString()} params={params} onSearch={search} />
        {history.isPending ? (
          <LoadingState />
        ) : failed ? (
          <ErrorState title={pages.common.loadFailed} detail={loadProblem(history.error)} onRetry={() => void history.refetch()} />
        ) : (
          <>
            {gaps.length > 0 && (
              <Notice tone="warning">
                <p className="font-medium">{t.gapsTitle}</p>
                <ul className="mt-1 list-disc pl-4">
                  {gaps.map((gap) => (
                    <li key={`${gap.domain}-${gap.outcomeKind}`}>{t.gap(kindText(gap.outcomeKind), formatDateTime(gap.outcomeRecordedAt))}</li>
                  ))}
                </ul>
              </Notice>
            )}
            {items.length === 0 && !history.hasNextPage && <EmptyState>{t.empty}</EmptyState>}
            {items.length > 0 && (
              <Table head={[t.time, t.event, t.record, t.actor, t.reason]}>
                {items.map((item) => (
                  <Entry key={item.id} item={item} />
                ))}
              </Table>
            )}
            {history.isFetchNextPageError && <Notice tone="danger">{refusalText(history.error)}</Notice>}
            {history.hasNextPage && (
              <button
                type="button"
                disabled={history.isFetchingNextPage}
                onClick={() => void history.fetchNextPage()}
                className="h-10 max-md:h-11 justify-self-center rounded-xl border border-border-strong bg-surface px-4 text-sm font-medium hover:bg-item-hover disabled:opacity-60"
              >
                {t.more}
              </button>
            )}
          </>
        )}
      </div>
    </section>
  )
}
