import { useQueryClient } from '@tanstack/react-query'
import { UsersRound } from 'lucide-react'
import { useCallback, useState, type FormEvent } from 'react'
import { useSearchParams } from 'react-router'
import type { StaffAccount, TemporaryPassword } from '../../api/types'
import { accountArea } from '../../shared/messages'
import { SelectField, StatusBadge } from '../../shared/ui/fields'
import { TextInput } from '../../shared/ui/form'
import { PageTitle } from '../../shared/ui/PageTitle'
import { cell, primary, rowClass } from '../housing/helpers'
import { Table } from '../housing/shared'
import { PagedList } from '../residency/PagedList'
import { rolesText, staffKey, staffRoleOptions, useStaffAccounts, type StaffFilters } from './api'
import { CreateStaffDialog } from './CreateStaffDialog'
import { OneTimePasswordDialog } from './OneTimePasswordDialog'
import { StaffDetailDialog } from './StaffDetailDialog'

export function StaffAccountsPage() {
  const [params, setParams] = useSearchParams()
  const queryClient = useQueryClient()
  const filters: StaffFilters = {
    fullName: params.get('fullName') ?? '',
    email: params.get('email') ?? '',
    role: params.get('role') ?? '',
    status: params.get('status') ?? '',
  }
  const page = Number(params.get('page') ?? 0)
  const list = useStaffAccounts(filters, page)
  const [name, setName] = useState(filters.fullName)
  const [email, setEmail] = useState(filters.email)
  const [creating, setCreating] = useState(false)
  const [issued, setIssued] = useState<TemporaryPassword | null>(null)
  const [selected, setSelected] = useState<StaffAccount | null>(null)
  const t = accountArea.staff

  // Filters and page live in the address; a new filter starts at the first page.
  const show = (next: Partial<StaffFilters>, at = 0) => {
    const all = { ...filters, fullName: name.trim(), email: email.trim(), ...next }
    setParams(Object.fromEntries(Object.entries({ ...all, page: at ? String(at) : '' }).filter(([, value]) => value)))
  }
  const search = (event: FormEvent) => {
    event.preventDefault()
    show({})
  }

  const closeCreate = useCallback(() => setCreating(false), [])
  const closeDetail = useCallback(() => setSelected(null), [])
  const closePassword = useCallback(() => setIssued(null), [])
  const reread = () => queryClient.invalidateQueries({ queryKey: staffKey })
  // The row as last read; the chosen copy when the filters no longer list it.
  const shown = selected && (list.data?.items.find((a) => a.accountId === selected.accountId) ?? selected)

  return (
    <section>
      <div className="flex flex-wrap items-center justify-between gap-3">
        <PageTitle icon={UsersRound} kind="students">
          {accountArea.nav.staffAccounts}
        </PageTitle>
        <button type="button" className={primary} onClick={() => setCreating(true)}>
          {t.create}
        </button>
      </div>
      <div className="mt-5 grid gap-4">
        <form onSubmit={search} className="grid gap-4 rounded-xl border border-border-strong bg-surface p-4 sm:grid-cols-2 lg:grid-cols-4">
          <TextInput label={t.fullName} value={name} onChange={(e) => setName(e.target.value)} />
          <TextInput label={t.email} value={email} onChange={(e) => setEmail(e.target.value)} />
          <SelectField label={t.role} allowEmpty={false} options={{ '': t.all, ...staffRoleOptions() }} value={filters.role} onChange={(e) => show({ role: e.target.value })} />
          <SelectField label={t.status} allowEmpty={false} options={{ '': t.all, ...t.statuses }} value={filters.status} onChange={(e) => show({ status: e.target.value })} />
          <div>
            <button type="submit" className={primary}>
              {t.search}
            </button>
          </div>
        </form>
        <PagedList query={list} page={page} onPage={(p) => show({ fullName: filters.fullName, email: filters.email }, p)} empty={t.empty}>
          {(items, data) => (
            <>
              <p className="mb-2 text-sm text-muted">{t.total(data.totalElements)}</p>
              <Table head={[t.fullName, t.email, t.roles, t.status]}>
                {items.map((a) => (
                  <tr key={a.accountId} className={rowClass}>
                    <td className={cell}>
                      <button type="button" className="min-h-9 text-left font-medium text-primary hover:underline" onClick={() => setSelected(a)}>
                        {a.fullName}
                      </button>
                    </td>
                    <td className={cell}>{a.email}</td>
                    <td className={cell}>{rolesText(a.roles)}</td>
                    <td className={cell}>
                      <StatusBadge tone={a.status === 'ACTIVE' ? 'success' : 'muted'}>{t.statuses[a.status]}</StatusBadge>
                    </td>
                  </tr>
                ))}
              </Table>
            </>
          )}
        </PagedList>
      </div>

      {creating && (
        <CreateStaffDialog
          onClose={closeCreate}
          onRefused={() => void reread()}
          onCreated={({ temporaryPassword, expiresAt }) => {
            setCreating(false)
            setIssued({ temporaryPassword, expiresAt })
            void reread()
          }}
        />
      )}
      {issued && <OneTimePasswordDialog issued={issued} onClose={closePassword} />}
      {shown && (
        <StaffDetailDialog
          account={shown}
          onClose={closeDetail}
          onRefused={() => void reread()}
          onChanged={(patch) => {
            setSelected({ ...shown, ...patch })
            void reread()
          }}
        />
      )}
    </section>
  )
}
