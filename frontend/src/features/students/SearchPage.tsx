import { Search, Users } from 'lucide-react'
import { useRef, useState, type FormEvent } from 'react'
import { Link, useSearchParams } from 'react-router'
import type { ProfileStatus, Role } from '../../api/types'
import { accountStatusLabel, enrollmentLabel, fieldLabel, genderLabel, pages, profileStatusLabel, text } from '../../shared/messages'
import { ErrorState } from '../../shared/ui/ErrorState'
import { Pager, SelectField, StatusBadge } from '../../shared/ui/fields'
import { LoadingState } from '../../shared/ui/LoadingState'
import { paths } from '../auth/permissions'
import { useCurrentUser } from '../auth/useAuth'
import { useStudentSearch, type SearchParams } from './api'
import { PageTitle } from '../../shared/ui/PageTitle'

// Finance and Maintenance may search only by Student ID, name and email (AC-S1-F08-001-02).
const fullAccess = (roles: Role[]) =>
  roles.some((r) => r === 'HOUSING_MANAGER' || r === 'ACCOMMODATION_STAFF' || r === 'SYSTEM_ADMINISTRATOR')
const seesProfileState = (roles: Role[]) => roles.some((r) => r === 'HOUSING_MANAGER' || r === 'SYSTEM_ADMINISTRATOR')

const profileTone: Record<ProfileStatus, 'muted' | 'warning' | 'success' | 'danger'> = {
  NOT_SUBMITTED: 'muted',
  PENDING: 'warning',
  APPROVED: 'success',
  REJECTED: 'danger',
}

const FILTERS = ['enrollmentStatus', 'gender', 'profileStatus', 'accountStatus'] as const
const reviewStates = () => ({ PENDING: profileStatusLabel.PENDING, APPROVED: profileStatusLabel.APPROVED, REJECTED: profileStatusLabel.REJECTED })

// AC-S1-F08-001-01 to 001-05. Filters live in the URL so Back keeps them (FR-003).
export function SearchPage() {
  const user = useCurrentUser()
  const [params, setParams] = useSearchParams()
  const full = fullAccess(user.roles)
  const showState = seesProfileState(user.roles)

  const [field, setField] = useState<'name' | 'studentId' | 'email'>(() =>
    params.get('studentId') ? 'studentId' : params.get('email') ? 'email' : 'name',
  )
  // Keep the draft in the input so typing doesn't rerender the results.
  const [initialTerm] = useState(() => params.get(field) ?? '')
  const input = useRef<HTMLInputElement>(null)

  const search: SearchParams = {
    studentId: params.get('studentId') ?? undefined,
    name: params.get('name') ?? undefined,
    email: params.get('email') ?? undefined,
    sort: params.get('sort') ?? undefined,
    page: Number(params.get('page') ?? 0),
    ...(full
      ? Object.fromEntries(FILTERS.filter((f) => f !== 'profileStatus' || showState).map((f) => [f, params.get(f) ?? undefined]))
      : {}),
  }
  const result = useStudentSearch(search)

  const update = (changes: Record<string, string | null>) => {
    const next = new URLSearchParams(params)
    for (const [key, value] of Object.entries(changes)) {
      if (value) next.set(key, value)
      else next.delete(key)
    }
    if (!('page' in changes)) next.delete('page')
    setParams(next)
  }

  const submit = (event: FormEvent) => {
    event.preventDefault()
    update({ studentId: null, name: null, email: null, [field]: input.current?.value.trim() || null })
  }

  const clear = () => {
    if (input.current) input.current.value = ''
    setParams(new URLSearchParams())
  }

  const filterOptions: Record<(typeof FILTERS)[number], Record<string, string>> = {
    enrollmentStatus: enrollmentLabel,
    gender: genderLabel,
    profileStatus: reviewStates(),
    accountStatus: accountStatusLabel,
  }

  return (
    <section>
      <PageTitle icon={Users} kind="students">{pages.students.title}</PageTitle>

      <form onSubmit={submit} className="mt-5 rounded-xl border border-border-strong bg-surface p-4">
        <div className="flex flex-col gap-3 sm:flex-row">
          <SelectField
            label={pages.students.searchBy}
            hideLabel
            allowEmpty={false}
            className="sm:w-36"
            options={{ name: pages.students.name, studentId: pages.students.studentId, email: pages.students.email }}
            value={field}
            onChange={(e) => setField(e.target.value as typeof field)}
          />
          <label className="relative block min-w-0 flex-1">
            <span className="sr-only">{pages.students.query}</span>
            <Search className="pointer-events-none absolute left-3 top-1/2 size-4 -translate-y-1/2 text-muted" aria-hidden />
            <input
              ref={input}
              defaultValue={initialTerm}
              maxLength={field === 'email' ? 254 : field === 'name' ? 200 : 20}
              placeholder={pages.students.placeholder}
              className="h-11 w-full rounded-xl border border-border-strong bg-surface pl-9 pr-3 text-sm outline-none focus:border-border-focus focus:ring-3 focus:ring-ring-focus"
            />
          </label>
          <button type="submit" className="h-11 rounded-xl bg-primary bg-brand px-5 text-sm font-medium text-primary-foreground transition-[filter] hover:brightness-110">
            {pages.students.search}
          </button>
        </div>

        {full && (
          <div className="mt-3 grid grid-cols-1 gap-3 border-t border-border-strong pt-3 sm:grid-cols-2 lg:grid-cols-[repeat(4,minmax(0,1fr))_auto] lg:items-end">
            {FILTERS.filter((f) => f !== 'profileStatus' || showState).map((f) => (
              <SelectField
                key={f}
                label={fieldLabel[f]}
                options={filterOptions[f]}
                value={params.get(f) ?? ''}
                onChange={(e) => update({ [f]: e.target.value || null })}
              />
            ))}
            <button type="button" onClick={clear} className="h-11 justify-self-start rounded-xl px-3 text-sm font-medium text-primary hover:bg-item-hover sm:col-span-2 lg:col-span-1">
              {pages.students.clear}
            </button>
          </div>
        )}
      </form>

      <div className="mt-5">
        {result.isPending ? (
          <LoadingState />
        ) : result.isError ? (
          <ErrorState title={pages.common.loadFailed} detail={text.checkNetwork} onRetry={() => void result.refetch()} />
        ) : result.data.items.length === 0 ? (
          <div className="rounded-xl border border-border-strong bg-surface p-6 text-center">
            <p className="text-sm text-muted">{pages.students.empty}</p>
            <button type="button" onClick={clear} className="mt-3 text-sm font-medium text-primary hover:underline">
              {pages.students.clear}
            </button>
          </div>
        ) : (
          <>
            <div className="mb-3 flex flex-wrap items-center justify-between gap-2">
              <p className="text-sm text-muted tabular-nums">{pages.students.total(result.data.totalElements)}</p>
              <SelectField
                label={pages.students.sort}
                hideLabel
                allowEmpty={false}
                className="w-48"
                options={pages.students.sortOptions}
                value={params.get('sort') ?? 'studentId'}
                onChange={(e) => update({ sort: e.target.value })}
              />
            </div>
            <div className="overflow-x-auto rounded-xl border border-border-strong bg-surface">
              <table className="w-full min-w-[40rem] text-left text-sm">
                <thead className="border-b border-border-strong text-xs text-muted">
                  <tr>
                    <th className="whitespace-nowrap px-4 py-3 font-medium">{pages.students.studentId}</th>
                    <th className="whitespace-nowrap px-4 py-3 font-medium">{pages.students.name}</th>
                    <th className="whitespace-nowrap px-4 py-3 font-medium">{pages.students.email}</th>
                    {showState && <th className="whitespace-nowrap px-4 py-3 font-medium">{fieldLabel.profileStatus}</th>}
                    {full && <th className="whitespace-nowrap px-4 py-3 font-medium">{fieldLabel.accountStatus}</th>}
                  </tr>
                </thead>
                <tbody>
                  {result.data.items.map((s) => (
                    <tr key={s.accountId} className="border-b border-border-strong last:border-0 hover:bg-item-hover">
                      <td className="px-4 py-3 tabular-nums">
                        <Link to={paths.student(s.accountId)} className="font-medium text-primary hover:underline">
                          {s.studentId}
                        </Link>
                      </td>
                      <td className="px-4 py-3">{s.fullName}</td>
                      <td className="max-w-64 break-all px-4 py-3 text-muted">{s.email}</td>
                      {showState && (
                        <td className="px-4 py-3">
                          {s.profileStatus && <StatusBadge tone={profileTone[s.profileStatus]}>{profileStatusLabel[s.profileStatus]}</StatusBadge>}
                        </td>
                      )}
                      {full && (
                        <td className="px-4 py-3">
                          {s.accountStatus && (
                            <StatusBadge tone={s.accountStatus === 'ACTIVE' ? 'success' : 'muted'}>{accountStatusLabel[s.accountStatus]}</StatusBadge>
                          )}
                        </td>
                      )}
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
            <Pager page={search.page} totalPages={result.data.totalPages} onPage={(p) => update({ page: String(p) })} />
          </>
        )}
      </div>
    </section>
  )
}
