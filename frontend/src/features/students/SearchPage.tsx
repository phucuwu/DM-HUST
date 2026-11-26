import { useState, type FormEvent } from 'react'
import { Link, useSearchParams } from 'react-router'
import type { Role } from '../../api/types'
import { accountStatusLabel, enrollmentLabel, fieldLabel, genderLabel, pages, profileStatusLabel, text } from '../../shared/messages'
import { ErrorState } from '../../shared/ui/ErrorState'
import { Pager, SelectField, StatusBadge } from '../../shared/ui/fields'
import { TextInput } from '../../shared/ui/form'
import { LoadingState } from '../../shared/ui/LoadingState'
import { paths } from '../auth/permissions'
import { useCurrentUser } from '../auth/useAuth'
import { useStudentSearch, type SearchParams } from './api'

// Finance and Maintenance may search only by Student ID, name and email (AC-S1-F08-001-02).
const fullAccess = (roles: Role[]) =>
  roles.some((r) => r === 'HOUSING_MANAGER' || r === 'ACCOMMODATION_STAFF' || r === 'SYSTEM_ADMINISTRATOR')
const seesProfileState = (roles: Role[]) => roles.some((r) => r === 'HOUSING_MANAGER' || r === 'SYSTEM_ADMINISTRATOR')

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
  const [term, setTerm] = useState(params.get(field) ?? '')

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
    update({ studentId: null, name: null, email: null, [field]: term.trim() || null })
  }

  const clear = () => {
    setTerm('')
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
      <h1 className="text-lg font-semibold">{pages.students.title}</h1>

      <form onSubmit={submit} className="mt-5 grid gap-3 rounded-xl border border-border-strong bg-surface p-4 sm:grid-cols-[10rem_1fr_auto] sm:items-end">
        <SelectField
          label={pages.students.searchBy}
          allowEmpty={false}
          options={{ name: pages.students.name, studentId: pages.students.studentId, email: pages.students.email }}
          value={field}
          onChange={(e) => setField(e.target.value as typeof field)}
        />
        <TextInput label={pages.students.query} value={term} onChange={(e) => setTerm(e.target.value)} maxLength={field === 'email' ? 254 : field === 'name' ? 200 : 20} />
        <button type="submit" className="h-11 rounded-xl bg-primary px-5 text-sm font-medium text-primary-foreground hover:bg-primary-hover">
          {pages.students.search}
        </button>

        {full && (
          <div className="grid gap-3 sm:col-span-3 sm:grid-cols-4">
            {FILTERS.filter((f) => f !== 'profileStatus' || showState).map((f) => (
              <SelectField
                key={f}
                label={fieldLabel[f]}
                options={filterOptions[f]}
                value={params.get(f) ?? ''}
                onChange={(e) => update({ [f]: e.target.value || null })}
              />
            ))}
          </div>
        )}
        <div className="flex flex-wrap items-end gap-3 sm:col-span-3">
          <SelectField
            label={pages.students.sort}
            allowEmpty={false}
            className="min-w-48"
            options={pages.students.sortOptions}
            value={params.get('sort') ?? 'studentId'}
            onChange={(e) => update({ sort: e.target.value })}
          />
          <button type="button" onClick={clear} className="h-11 rounded-xl border border-border-strong px-4 text-sm font-medium hover:bg-item-hover">
            {pages.students.clear}
          </button>
        </div>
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
            <p className="mb-2 text-sm text-muted">{pages.students.total(result.data.totalElements)}</p>
            <div className="overflow-x-auto rounded-xl border border-border-strong bg-surface">
              <table className="w-full min-w-[36rem] text-left text-sm">
                <thead className="border-b border-border-strong text-xs text-muted">
                  <tr>
                    <th className="px-4 py-3 font-medium">{pages.students.studentId}</th>
                    <th className="px-4 py-3 font-medium">{pages.students.name}</th>
                    <th className="px-4 py-3 font-medium">{pages.students.email}</th>
                    {showState && <th className="px-4 py-3 font-medium">{fieldLabel.profileStatus}</th>}
                    {full && <th className="px-4 py-3 font-medium">{fieldLabel.accountStatus}</th>}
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
                      <td className="break-all px-4 py-3 text-muted">{s.email}</td>
                      {showState && <td className="px-4 py-3">{s.profileStatus && profileStatusLabel[s.profileStatus]}</td>}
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
